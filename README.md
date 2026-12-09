# UB Downloader (Android app shell)

Package: `com.antigem.ubdownloader` — v1.0.0

Installed app for the UB Downloader backend in
`~/projects/ubdownloader/` (yt-dlp + ffmpeg, `127.0.0.1:8898`). This APK is
a full-screen WebView shell: on open it health-checks the backend, starts
it via `su` if needed (first launch: allow UB Downloader in KernelSU Next),
polls until the dashboard is up, then loads it. If root is not granted, the
AntiGem automation "UB Downloader watchdog"
(`aut_2552bb350001PuR3b35NeF6w90`, every 1 minute) restarts the backend
automatically and the app picks it up within its wait window.

Finished files are served by the backend from
`/sdcard/Download/UBDownloader/`; tapping Save in the WebView just shows a
toast because the file is already saved there.

## Build

```sh
cd ~/projects/ubdownloader-app
./gradlew --no-daemon --max-workers=1 \
  -Pandroid.aapt2FromMavenOverride="$PREFIX/bin/aapt2" assembleDebug
cp app/build/outputs/apk/debug/app-debug.apk ~/projects/ubdownloader.apk
su -c 'pm install -r /data/user/0/ai.antigem/files/home/projects/ubdownloader.apk'
```

Verified 2026-12-08: with the backend stopped, installing and opening the
app auto-started the backend (via the watchdog, since KernelSU had not yet
granted this new package root) and the dashboard loaded directly.
