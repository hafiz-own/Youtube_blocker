# YouTube Limiter

An Android accessibility-based application designed to monitor and limit YouTube usage proactively without requiring root permissions. The application operates entirely in the background, utilizing Android's Accessibility APIs to accurately track screen time and enforce user-defined usage constraints.

## Architecture & Core Mechanics

The system architecture relies on passive event-driven monitoring rather than active polling loops, resulting in zero noticeable battery impact.

### Screen Time Monitoring
The application subscribes to `AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED`. The `YTMonitorService` tracks when the `com.google.android.youtube` package enters the foreground. Usage time is aggregated mathematically by computing the delta between the time YouTube was entered and exited, or when the overlay interrupts the session.

### Persistent Data Layer
All usage statistics are managed through a proprietary stateless data engine backed by Android's `SharedPreferences`. The system serializes cumulative usage into a date-keyed JSON calendar. If the JSON payload ever becomes corrupted, a global exception handler parses out the unreadable strings and dynamically regenerates a valid schema while preserving the active session time, ensuring zero data loss during unexpected terminations.

### Picture-in-Picture (PiP) State Recovery
When YouTube enters Picture-in-Picture mode, it temporarily relinquishes standard foreground focus. The tracking service resolves this by querying the native window list via `AccessibilityService.getWindows()`. If the YouTube application exists as an active root window, the session timer continues reliably.

### Shorts Detection Algorithm
YouTube Shorts bypass standard intent broadcasts. To detect them, the application employs an asynchronous View-Hierarchy scanner. By recursively traversing the active UI nodes (`AccessibilityNodeInfo`), it identifies the explicit content descriptions associated with Shorts. String operations are performed using memory-safe `CharSequence.contains` matching, eliminating Garbage Collection (GC) overhead and UI thread stuttering.

### Automated Blocking
When the active session exceeds the configured daily limit, the application triggers a two-phase interruption protocol:
1. **Global Interruption:** `performGlobalAction(GLOBAL_ACTION_HOME)` immediately forces YouTube to the background.
2. **Persistent Overlay:** A `SYSTEM_ALERT_WINDOW` constructed with Jetpack Compose captures the display context using `TYPE_APPLICATION_OVERLAY`. The overlay captures touch focus and explicitly handles system navigation gestures, enforcing timeout acknowledgment.

## Samsung Architecture Challenges

Samsung's One UI utilizes aggressive battery management that routinely kills background services. This application is specifically engineered to survive and self-heal from these OS-level terminations. For a detailed breakdown of the technical workarounds implemented to bypass Samsung's restrictions (including zero-allocation garbage collection and stateless persistence), please read [SAMSUNG_ARCHITECTURE_CHALLENGES.md](SAMSUNG_ARCHITECTURE_CHALLENGES.md).

## Technologies Used

* **Kotlin:** Primary language for Android framework interaction.
* **Jetpack Compose:** Declarative UI toolkit utilized for the main configurations, tracking dashboards, and fullscreen blocking overlays.
* **AccessibilityService API:** Background event observation and global action invocation.
* **Coroutines:** Non-blocking asynchronous job execution for background UI notifications.
* **WorkManager:** Scheduled background delegation for deferred tasks (e.g., idle limit reversion).
* **Robolectric:** JVM-based Unit Testing framework simulating native Android components.

## Building from Source

1. Clone the repository to your local environment.
2. Import the `App` directory into Android Studio.
3. Sync the Gradle dependencies.
4. Execute the build process using `./gradlew assembleDebug` or by clicking "Run".

## Testing Strategy

The project utilizes an automated JVM test suite to enforce data-layer and algorithmic integrity. 
* To execute the suite from the command line, run: `./gradlew testDebugUnitTest`
* The test coverage guarantees predictable behavior across date-boundary mathematical rollovers, JSON corruption scenarios, and preference purges.

## License

Copyright (c) 2026. All Rights Reserved.
