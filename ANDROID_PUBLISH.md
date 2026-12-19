# Publishing RETRO.WAVE to Google Play (Android)

RETRO.WAVE is fully configured as an offline-capable Progressive Web App (PWA) with Android launcher icons (`192×192`, `512×512`, and safe-zone `maskable` icon), standalone display mode, launcher shortcuts, and ready-to-use packaging configs.

Because signed `.aab` / `.apk` compilation requires Android Studio / Gradle locally, choose either publishing path below:

## Option 1 — Native Android Shell with Capacitor (Recommended for Offline Play Store Release)

1. Export/clone this project locally and build the web bundle:
   ```bash
   npm install
   npm run build
   ```
2. Install Capacitor Android tooling (uses the included `capacitor.config.ts`):
   ```bash
   npm install @capacitor/core @capacitor/cli @capacitor/android
   npx cap add android
   npx cap sync android
   ```
3. Open the generated native project in Android Studio:
   ```bash
   npx cap open android
   ```
4. In Android Studio:
   - Confirm package ID (`app.retrowave.player`), version code, and app name (`RETRO.WAVE`).
   - Use **Build → Generate Signed Bundle / APK → Android App Bundle (`.aab`)**.
   - Upload the signed `.aab` to the **Google Play Console** (Internal Testing → Production).

## Option 2 — Trusted Web Activity (TWA) via Bubblewrap (Fastest Web-Backed Release)

1. Deploy/publish this web app over HTTPS (e.g., via AI Studio Publish or Cloud Run).
2. Install Bubblewrap CLI and initialize from your live manifest URL:
   ```bash
   npm install -g @bubblewrap/cli
   bubblewrap init --manifest https://YOUR_LIVE_DOMAIN/manifest.webmanifest
   bubblewrap build
   ```
3. Copy your SHA-256 signing fingerprint into `public/.well-known/assetlinks.json`, redeploy so `/.well-known/assetlinks.json` is served publicly, and upload the generated `.aab` to Google Play Console.

## Before Play Store Submission Checklist
- Upload the generated `512×512` icon (`/public/pwa-512x512.png`) and feature graphic (`1024×500`).
- Provide a public Privacy Policy URL noting that all music files remain strictly on-device in IndexedDB with zero server uploads.
- Test audio import, background/lock-screen Media Session controls, and all 7 retro presets on a physical Android device.
