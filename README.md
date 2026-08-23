# BlueStacks TV Mode (LSPosed Module)

An advanced LSPosed framework module that tricks specific apps into running their native Android TV (Leanback) layouts on phone or tablet emulators. It works perfectly on BlueStacks instances running Android 9 (Pie) or Android 11+ managed with Magisk Kitsune.

## Description
This module targets apps individually using LSPosed's built-in application scope selection. When an app is selected, the module dynamically intercepts its memory queries to fake an Android TV environment (`ro.build.characteristics=tv`, `android.software.leanback`, etc.). 

It also strips away touchscreen definitions in-memory, forcing the app to load its widescreen television user interface. A floating banner stating `"TV Mode Activated"` will briefly appear at the bottom of the screen when the target app opens to confirm the hook is working.

---

## How to Use the APK

### 1. Install the Module
Drag and drop `app-release` file directly into your running BlueStacks instance to install it.

### 2. Verify Your Root Environment
Open your **Magisk Kitsune** app, tap the gear icon (Settings), and ensure that **Zygisk** is toggled **ON**. If you had to turn it on, restart BlueStacks completely.

### 3. Activate and Set App Scope
1. Open the **LSPosed Manager** app on your emulator.
2. Tap the **Modules** tab (the puzzle piece icon at the bottom).
3. Tap **BlueStacks TV Mode** and toggle the **Enable module** switch to ON.
4. From the list below the toggle, check the boxes **only** next to the specific apps you want to force into TV mode. Do not enable it for system components.

### 4. Restart and Run
1. Go to BlueStacks **Settings ➔ Apps ➔ See all apps**.
2. Select your targeted app and click **Force Stop**.
3. Launch the app. You will see the `"TV Mode Activated"` pop up, and the app will load its official Android TV layout.
