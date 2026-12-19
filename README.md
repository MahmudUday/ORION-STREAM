# ORION STREAM

A simple, lightweight, personal streaming player for Android.

- **Developer:** MAHMUD UDAY
- **Stack:** Kotlin, Jetpack Compose, Android Media3 (ExoPlayer)
- **Storage:** Local only. No login, no database, no backend, no analytics.

## Download

[Download the latest Debug APK](https://github.com/MahmudUday/ORION-STREAM/releases/download/latest/ORION-STREAM.apk)

Every push to `main` builds a Debug APK with GitHub Actions. The APK is attached to the workflow run and published to the `latest` GitHub Release.

## Features

- AMOLED-first dashboard with Home, My Library, Search, Favorites, and Settings.
- Add streaming links manually with a title and thumbnail (URL or local image).
- Edit, delete, favorite, search, and play saved videos.
- Continue watching with saved positions and a recently played list.
- Media3 ExoPlayer for MP4, HLS (M3U8), DASH (MPD), and other links that ExoPlayer supports.
- Custom player: play/pause, ±10 seconds, seek bar, fullscreen, landscape, playback speed, volume and brightness gestures, subtitles, quality tracks, resume, and Picture-in-Picture.
- YouTube embedded playback with the official YouTube IFrame Player API, plus an Open in YouTube fallback.
- Settings: theme, accent color, playback defaults, subtitle preferences, library backup/restore, cache and history controls, and update checks through the GitHub Releases API.

## Build locally

Requirements: JDK 17, Android SDK platform 35, Gradle 8.9+.

```bash
gradle assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

The GitHub Actions workflow uses a normal Debug build. It does not use a release keystore, signing secrets, or a signed Release APK.

## Project layout

```
app/src/main/java/com/orion/stream/
  MainActivity.kt          App entry point and splash handoff
  OrionApp.kt              Application and local repository
  data/                    Models, local storage, backup, update manager
  ui/                      Theme, shared components, dashboard screens
  player/                  ExoPlayer activity and YouTube player
.github/workflows/         Automatic Debug APK build and latest release
```

## Notes

- Stream links must be HTTP or HTTPS and must be publicly reachable by the device.
- YouTube embedded playback depends on the video owner allowing embeds. When embedding is blocked, ORION STREAM offers "Open in YouTube".
- Updates are installed with the Android package installer. Android asks you to allow "Install unknown apps" for ORION STREAM the first time.
- Debug APKs from different GitHub runners can have different debug signatures. If Android refuses an in-place update, uninstall the old copy and install the new APK.
- For personal use only. Only stream content you have the right to access.
