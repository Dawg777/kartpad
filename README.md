# KartPad for Android (Kotlin + Jetpack Compose)

**KartPad** is a pure Kotlin & Jetpack Compose Android application engineered for smooth, frame-paced 60 FPS and 120 FPS gameplay on high-refresh Android tablets and phones (including MediaTek Dimensity / Honor Pad V9 hardware running Android 16 / MagicOS 10).

## Key Features & Optimizations

- **True Frame-Paced 60 / 120 FPS Pipeline**:
  - Uses Android Dynamic Performance Framework (**ADPF** `PerformanceHintManager.Session`) reporting per-frame render work duration to stabilize big-core clocks and eliminate 1% low stutter.
  - Locks `Surface.setFrameRate` & `Window.preferredDisplayModeId` to exact 60Hz or 120Hz cadence to prevent VRR/LTPO refresh mismatch and touch-idle downclocking.
  - Engages `GameManager.setGameState(MODE_GAMEPLAY_UNINTERRUPTIBLE)`, `Window.setSustainedPerformanceMode`, and `PowerManager.OnThermalStatusChangedListener` thermal auto-scaling.
- **Decoupled Internal Render Resolution**:
  - Scales the hardware GLES viewport independently via `SurfaceHolder.setFixedSize` (`1×` Wii 480p, `1.5×` 720p Optimal default, up to `3×` 1440p) rather than rasterizing at full 2800×1752 native tablet pixels.
- **Near-0ms Unbuffered Input & Controls**:
  - `requestUnbufferedDispatch` on gameplay touch & motion events, multi-pointer touch layout with live drag-to-reposition editor, 1s Auto-Accelerate latch, 0.67s Item-Hold latch, `SensorManager` tilt steering & shake-to-trick, hardware gamepad slot detection, and `Vibrator` haptic rumble.
- **Retro Rewind Live Auto-Updater**:
  - Live HTTPS check against `https://update.rwfc.net/RetroRewind/RetroRewindVersion.txt` plus `WorkManager` periodic (6h) and foreground `dataSync` auto-update worker so Retro WFC online rooms stay current.
- **SAF Game Data, Saves, Ghosts & Miis**:
  - Storage Access Framework import for extracted `RMCP01` folders, `.zip` archives, 16-byte `common-key.bin`, `rksys.dat` save export, `.rkg` Time Trial ghosts, and Mii slot management.

## Build

Requires Android SDK 36, JDK 21, and Gradle 9.3.1:

```sh
./gradlew :app:assembleDebug
```
