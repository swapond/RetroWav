# RETRO.WAVE — Native Android Studio Project (`native-android/`)

A genuine **Kotlin + Jetpack Compose + Android Media3** music player built to eliminate WebView background distortion, duplicate audio instances, stuttering, and killed playback on Android.

> **Environment Note:** Java (JDK), Gradle, and the Android SDK are not installed inside the web sandbox where this project was generated, so **no APK was compiled in that container**. Open `native-android/` in Android Studio or run the included GitHub Actions workflow (`.github/workflows/build-native-apk.yml`) to compile and test the APK.

---

## Architecture Summary

- **Single Playback Engine:** `RetroPlaybackService : MediaSessionService` owns the **only** `ExoPlayer` instance in the entire process.
- **Centralized Controller:** `PlaybackController` (application singleton) connects via a single `MediaController` `ListenableFuture` and exposes reactive `StateFlow` state to all 6 Compose screens (`Deck`, `Library`, `Lists`, `Studio`, `Meters`, `Setup`).
- **Real-Time Native DSP:** `RetroAudioProcessor` extends Media3 `BaseAudioProcessor` and runs directly on ExoPlayer's background audio thread (zero heap allocations per audio frame, lock-free `AtomicReference` parameter snapshots, 18ms click-free A/B crossfade, PCM 16-bit & Float support, safe bypass for unsupported encodings).
- **Audio Focus & Hardware Disconnects:** Configured via `AudioAttributes` (`USAGE_MEDIA`, `AUDIO_CONTENT_TYPE_MUSIC`, `handleAudioFocus = true`), `setHandleAudioBecomingNoisy(true)`, and `WAKE_MODE_LOCAL`.
- **Scoped Storage Library:** Starts empty per your selection; scans device music with `MediaStore` (`READ_MEDIA_AUDIO` on API 33+, `READ_EXTERNAL_STORAGE` maxSdk 32 on API 26–32) and supports Android's Storage Access Framework (`OpenMultipleDocuments`) with persistable URI permissions.
- **Local Persistence:** Room (`tracks`, `playlists`, `playlist_tracks`, `custom_presets`) + DataStore (theme, active preset, intensity, A/B mode, DSP params, playback speed, last track & resume position).
- **Minimum SDK:** Android 8.0 (**API 26**), Compile/Target SDK **35**.

### Honest DSP Notes
The native `RetroAudioProcessor` transforms decoded PCM audio in real time using cascaded biquad HPF/LPF filters, 4-band parametric EQ, asymmetric `tanh` saturation, envelope compression, optional bit-depth/sample-rate crushing, fractional-delay ring-buffer Wow & Flutter, M/S stereo/mono matrix, warm damped stereo ambience, procedural vinyl crackle & pink-ish tape hiss, auto perceived-loudness makeup gain, and a soft safety limiter. It targets convincing vintage coloration on mobile CPUs rather than heavy offline analog circuit emulation. Any exotic passthrough stream that does not decode to 16-bit or Float PCM bypasses DSP safely rather than crashing.

---

## Building in Android Studio

1. Open **Android Studio** (Meerkat / Narwhal or newer with JDK 17).
2. Choose **File → Open** and select the `native-android/` folder (not the parent web root).
3. Wait for Gradle sync to download Gradle 8.11.1 and dependencies (if your environment wants a local `gradlew`, run `gradle wrapper --gradle-version 8.11.1` once inside `native-android/`).
4. Run unit tests:
   - Click the Gradle panel → `app → Tasks → verification → testDebugUnitTest` (or `./gradlew testDebugUnitTest`).
5. Build a Debug APK:
   - **Build → Build Bundle(s) / APK(s) → Build APK(s)**
   - Output: `native-android/app/build/outputs/apk/debug/app-debug.apk`
6. Build a Signed Release APK or Play Store AAB:
   - **Build → Generate Signed Bundle / APK…**
   - Create/select your `.jks` keystore (keep it out of Git!), select **release**, and build `.aab` (for Google Play) or `.apk` (for direct install).

### Building Automatically on GitHub Actions
Push this repository to GitHub and trigger **Actions → Build Native Android APK**. The workflow `.github/workflows/build-native-apk.yml` runs `testDebugUnitTest` and `assembleDebug` inside `native-android/` and uploads the compiled APK artifact.

---

## 18-Scenario Android Verification Checklist

Run these tests on a physical Android device (API 26–35) after installing the debug build:

1. **Background Playback (Minimized):** Start a track, press Home, wait 2 minutes — audio remains continuous with zero stutter.
2. **Screen Off / Lock Screen:** Lock the phone for 5+ minutes — audio continues smoothly without DSP distortion or dropped buffers.
3. **App Switching:** Open browser/camera/social apps while music plays — no restarts or pitch glitches.
4. **Notification Controls:** Pull down shade — verify track title, artist, artwork, Play/Pause, Next, Previous, and Seek all work.
5. **Lock-Screen Controls:** Toggle pause/resume/skip from the lock screen without unlocking.
6. **Bluetooth Headset Controls:** Test single/double/triple tap media buttons on Bluetooth earbuds/car stereo.
7. **Incoming Call / Audio Focus Loss:** Receive a call or play a video in another app — music pauses/ducks cleanly and resumes appropriately.
8. **Headphone / Bluetooth Disconnect:** Unplug wired headphones or turn off Bluetooth — playback pauses immediately (`ACTION_AUDIO_BECOMING_NOISY`).
9. **Zero Duplicate Playback:** Rapidly tap different songs, rotate screen, background and reopen — confirm only ONE audio stream ever plays.
10. **Rapid Track Switching:** Tap Next/Prev 10× quickly — no overlap, crash, or stuck loading indicator.
11. **Seek Accuracy:** Scrub near start, middle, and end — LCD counter and audio stay synced, no clicks or stale delay tails.
12. **Real-Time DSP Presets:** Switch across all 7 presets (`A`–`G`) while playing — hear unmistakable frequency/saturation/noise changes with zero clicks.
13. **Retro Intensity Sweep:** Drag from `0%` → `50%` → `100%` — smooth scaling from clean to heavy vintage character without distortion overs.
14. **A/B Instant Switching:** Toggle `A · ORIG` ↔ `B · RETRO` repeatedly — instant click-free switch without restarting playback, matched perceived loudness.
15. **Restore After Process Death / Relaunch:** Pause mid-song, swipe app away, reopen — last track and position restore cleanly.
16. **Scoped Storage Permissions:** Test both *Scan Device Music* (grant and deny cases) and *Import Files* via SAF picker (MP3, FLAC, WAV, M4A, OGG).
17. **Rotation & Display Cutouts:** Rotate portrait ↔ landscape on phones with notches/gesture bars — no clipped buttons or overlapping bottom bar.
18. **Visualizer Lifecycle Pause:** Confirm VU/Spectrum/Waveform meters animate while playing in foreground and stop polling when backgrounded (check battery/CPU in Android Studio Profiler).
