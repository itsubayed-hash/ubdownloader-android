# UB Downloader (Android app)

Package: `com.ub.downloader` — v1.0.0 (versionCode 3)

Native Android app (framework-only Java, no external dependencies) for the
UB Downloader backend in `~/projects/ubdownloader/` (yt-dlp + ffmpeg,
`127.0.0.1:8898`). Features:

- **Home:** paste a link (or paste button), quality chips
  (Best / 1080p / 720p / 480p / 360p / Audio MP3), quick-access cards,
  recent downloads
- **Share sheet:** sharing from YouTube/Facebook/Instagram opens a
  confirmation sheet directly — video thumbnail, title, channel, duration,
  and per-quality estimated sizes; pick a quality and tap Download once
- **Downloads:** live progress with percentage, speed, downloaded/total
  size and ETA, plus Retry/Cancel
- **History:** finished files from `Download/UBDownloader/`
  (plus legacy `Download/UB Downloader/` imports), tap to play/save/delete
- **Settings:** backend status (yt-dlp version, ffmpeg, output folder),
  **Update yt-dlp** button (pip-upgrades the backend engine and restarts
  the server via root), default quality, optional cookies.txt for
  login-walled Facebook/Instagram videos

The app talks only to the local backend on `127.0.0.1:8898`
(health-checks it on open and can auto-start it via `su`; an AntiGem
watchdog automation also restarts the backend every minute if it goes down).

## Build

```sh
cd ~/projects/ubdownloader-app
./gradlew --no-daemon --max-workers=1 \
  -Pandroid.aapt2FromMavenOverride="$PREFIX/bin/aapt2" assembleDebug
# On a normal Linux/macOS machine the aapt2 override is not needed.
cp app/build/outputs/apk/debug/app-debug.apk ~/projects/ubdownloader-native.apk
su -c 'pm install -r /data/user/0/ai.antigem/files/home/projects/ubdownloader-native.apk'
```

The companion backend lives in the `ubdownloader-server` repository.
Only download content you own or have permission to download.
