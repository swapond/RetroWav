# Publishing RETRO.WAVE to Android / Google Play

The complete native Capacitor Android project is already generated inside `/android` with:
- Package ID: `app.retrowave.player`
- App Name: `RETRO.WAVE`
- Pre-branded Walkman cassette adaptive launcher icons (`mdpi` through `xxxhdpi`)
- Dark charcoal `#171817` status bar, navigation bar, and launch splash theme
- Pre-synced production web bundle inside `android/app/src/main/assets/public/`
- Automated cloud APK builder at `.github/workflows/build-apk.yml`

## Fast Option 1 — Build APK Automatically on GitHub (No Android Studio Needed)
1. Push or sync this project to a GitHub repository.
2. Open the repository's **Actions** tab and run **Build Android APK**.
3. Download the `RETRO.WAVE-debug-apk` artifact (`app-debug.apk`) and install it on any Android phone.

## Option 2 — Build Signed Release `.apk` / `.aab` in Android Studio
1. Open this folder locally, install dependencies, and rebuild/sync if you changed code:
   ```bash
   npm install
   npm run build:android
   ```
2. Open the native project in Android Studio:
   ```bash
   npx cap open android
   ```
3. In Android Studio choose **Build → Generate Signed Bundle / APK** to export your signed `.aab` (for Google Play Console) or `.apk` (for direct sideloading).

## Option 3 — Trusted Web Activity (Bubblewrap)
If you prefer a Play Store wrapper pointing to your hosted HTTPS deployment:
```bash
npm install -g @bubblewrap/cli
bubblewrap init --manifest https://YOUR_LIVE_DOMAIN/manifest.webmanifest
bubblewrap build
```
Then replace the SHA-256 fingerprint in `public/.well-known/assetlinks.json` and redeploy.
