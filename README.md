# Hydrogen Loader

- Shizuku-powered installer spoof: sets a target app's installer to `com.android.vending`
- Draggable floating gradient button: tap = `KEYCODE_F1` (via `input keyevent 131` through Shizuku)

## Build
Push to GitHub — Actions builds a debug APK (artifact `HydrogenLoader-debug`).
Locally: open in Android Studio (JDK 17) or run `gradle assembleDebug` (Gradle 8.9).

## Use
1. Install + start Shizuku, grant Hydrogen Loader permission
2. Allow overlay
3. Pick app → Patch
4. Toggle floating button

Notes: the installer record resets when the target app updates/reinstalls (use "Re-apply all").
Apps that check Play Integrity / signatures server-side won't be fooled by this.
