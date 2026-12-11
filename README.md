# iOS Notes

An Android notes app styled after Apple Notes. Version 1.2. Works offline.

<p>
  <img src="screenshot-list.png" width="200" alt="Notes list with a pinned note">
  <img src="screenshot-editor-voice.png" width="200" alt="Editor with a voice note attached">
  <img src="screenshot-dark.png" width="200" alt="Notes list in dark mode">
</p>

## Features

- Notes list with bold title, date/preview line, real-time search, and note counter
- Editor with large title field, body, and autosave
- Pin notes to the top; trash with restore and confirmed permanent delete
- Voice notes: record one voice memo per note (timer, playback with seek bar), waveform + duration indicator in the list
- Light/dark themes following the system by default, with a persisted manual toggle

## Permissions

`RECORD_AUDIO` only, requested at runtime solely when recording a voice
note. No `INTERNET`, no storage permission.

## Tech

Native Java (framework APIs only, `ListView`, no AndroidX). Notes persist
in internal storage (`notes.json`); voice memos are MPEG-4/AAC files in
the app's private `files/voice/` folder.

## Build

Requires JDK 17 and the Android SDK (platform 35, build-tools 35.0.0).

```sh
cd android && ./build-apk.sh
```

No Gradle and no AndroidX: Java is compiled against the Android framework
APIs only, then packaged with `aapt2` / `d8` / `apksigner`. If no local
debug keystore exists, the script generates one automatically.

Personal sideload build (debug-signed for your own devices) — not a
Play Store release.
