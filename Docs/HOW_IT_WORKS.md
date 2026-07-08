# How It Works

This file maintains technical and non-technical explanations of features within the YouTube Limiter app for future understanding.

---

## 1. How does the YouTube Shorts Blocker work?

### Non-Technical Explanation (No Code)
Our app relies on a powerful Android feature called an "Accessibility Service." Originally designed to help visually impaired users by reading what's on the screen out loud, our app uses this exact same capability to become an invisible pair of eyes.

Whenever you open the YouTube app, our service rapidly scans all the text, tabs, and buttons on the screen in real-time. It's specifically hunting for distinct signatures of the Shorts feed—for example, it checks if the "Shorts" tab at the bottom of the screen is highlighted, or if a button is specifically labeled "Like this short". 

The moment our "invisible eyes" spot these specific labels, the app knows you've fallen into the Shorts feed. It then instantly acts like an invisible hand pressing your phone's "Home" button, forcing YouTube to close immediately before you can even start scrolling!

### Technical Explanation (Code)
The app implements an Android `AccessibilityService` class named `YTMonitorService.kt`. Once the user grants Accessibility permissions, Android feeds our service a continuous stream of `AccessibilityEvent` updates whenever the screen changes.

When the service detects that the current active package is `com.google.android.youtube`, it grabs the entire view hierarchy tree of the screen using the `rootInActiveWindow` property.

We then execute a recursive Depth-First Search (DFS) function called `isViewingShorts()`. This function parses through every single `AccessibilityNodeInfo` element on the screen and inspects its `contentDescription`.

The detection relies on two highly specific heuristics:
1. **`desc.contains("shorts") && node.isSelected`**: This catches users who click the "Shorts" icon in the bottom navigation bar.
2. **`desc.contains("this short")`**: The standard YouTube player labels its like button "Like this video". However, the Shorts player uses the label "Like this short". By scanning for the string "this short", we catch users who bypass the navigation bar and launch a Short directly from their home feed recommendations.

If the DFS function returns `true`, the service executes:
```kotlin
performGlobalAction(GLOBAL_ACTION_HOME)
```
This instantly fires a hardware-level intent that throws the user out of the app. Finally, the service carefully calls `.recycle()` on every traversed `AccessibilityNodeInfo` node to return the objects to the OS pool and prevent memory leaks.
