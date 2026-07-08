# Samsung Architecture Challenges & Solutions

Samsung's One UI is notorious among Android developers for employing one of the most aggressive background process killers in the ecosystem (often referred to as "Sleeping Apps" or "Adaptive Battery"). Because this application relies on a continuous background `AccessibilityService`, it is a prime target for OS-level termination. 

This document details the specific challenges caused by Samsung's architecture and the engineering solutions implemented to guarantee the app's reliability.

## 1. The "Process Death" State Wipe

### The Problem
Traditional time-tracking apps increment a counter variable in memory every second. If Samsung's OS forcefully kills the application's background process to reclaim RAM, all active memory is wiped. When the service restarts, the active session time is permanently lost, allowing the user to bypass their time limit simply by swiping the blocker app from their recents menu.

### The Solution: Stateless Delta-Time Tracking
We abandoned memory-bound counters entirely. Instead, when YouTube opens, we log a single `foregroundEnteredAt` UNIX timestamp to persistent `SharedPreferences`. 
If Samsung kills the app mid-session, it does not matter. The moment the user interacts with YouTube again, the Accessibility Service instantly revives, reads the `foregroundEnteredAt` anchor from the hard drive, and mathematically calculates the delta. The time is never lost, and the system self-heals perfectly upon revival.

## 2. Garbage Collection (GC) Stuttering

### The Problem
To detect YouTube Shorts, the app must recursively scan the active View Hierarchy (millions of pixels and dozens of nodes) multiple times a second. Originally, extracting strings from nodes generated thousands of throw-away `String` objects. This rapid memory allocation triggered Android's Garbage Collector (GC), causing the CPU to spike. Samsung's OS detects CPU-heavy background services and terminates them silently.

### The Solution: Zero-Allocation Scanning
We refactored the Shorts detector to use `CharSequence.contains(..., ignoreCase = true)`. This allows the algorithm to perform string-matching directly on the raw memory buffers provided by the Android framework without instantiating any new `String` objects. Object churn dropped to zero, CPU usage flatlined, and Samsung's OS now ignores the service completely.

## 3. False Idle via Picture-in-Picture (PiP)

### The Problem
When a user puts YouTube into Picture-in-Picture mode on a Samsung device, the OS fires an `AccessibilityEvent` claiming YouTube has left the foreground. Originally, this tricked the app into starting the "10-minute idle" timer, which would prematurely reset the user's limit to 0 and block them out.

### The Solution: Native Window List Queries
We bypassed standard foreground events for PiP state validation. The app now queries `AccessibilityService.getWindows()` directly. Even if YouTube is relegated to a tiny floating PiP window, it remains in the active root window list. The app checks this list, verifies YouTube is still rendering, and successfully suspends the idle timer until the PiP window is truly dismissed.

## 4. The "Dual-Truth" Synchronization Drift

### The Problem
In earlier iterations, the app attempted to store a `cumulativeActiveMs` variable for the current session, while simultaneously storing daily totals in a JSON calendar. Samsung's unpredictable process pausing caused these two variables to drift out of sync, leading to the notification displaying 3+ hours of usage while the actual database only had 5 minutes.

### The Solution: Single Source of Truth
We aggressively pruned the architecture to remove all redundant state variables. The app now writes exclusively to a single, serialized JSON database (`dailyUsageJson`). If the JSON payload is corrupted during an unexpected OS shutdown, the app catches the parsing exception, purges the corrupted text, and gracefully regenerates a new, valid JSON schema in memory without crashing.
