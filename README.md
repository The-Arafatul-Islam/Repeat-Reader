<p align="center"><img src="banner.png" width="100%" alt="Repeat Reader banner"></p>

<h1 align="center">Repeat Reader</h1>

<p align="center">Turn text into audio and listen to it on a loop until you remember it.</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-11%2B-00796B" alt="Android 11+">
  <img src="https://img.shields.io/badge/Kotlin-2.0-4DB6AC" alt="Kotlin">
  <img src="https://img.shields.io/badge/License-MIT-blue" alt="MIT License">
</p>

<p align="center"><a href="https://github.com/The-Arafatul-Islam/Repeat-Reader/releases/latest"><b>⬇ Download the latest APK</b></a></p>

## Screenshots

<p align="center">
  <img src="screenshots/1.png" width="250" alt="Text tab">
  <img src="screenshots/2.png" width="250" alt="Playback settings">
  <img src="screenshots/3.png" width="250" alt="Voice settings">
</p>
<p align="center">
  <img src="screenshots/4.png" width="250" alt="Spelling tool">
  <img src="screenshots/5.png" width="250" alt="Notification controls">
  <img src="screenshots/6.png" width="250" alt="Dark theme">
</p>

## Why Repeat Reader?

Neural TTS engines can be slow to start. Repeat Reader generates the audio **once** and replays that file, so every repeat starts without synthesizing again and the pause between repeats stays under your control.

## Features

- **Any TTS engine**: choose the engine and voice installed on your phone
- **Loop control**: set a repeat count, or 0 for infinite, with live progress
- **Precise interval**: 0 to 60 seconds in 0.1 s steps, measured after playback ends
- **Voice speed and pitch**, with one-tap reset
- **Playback speed**: 0.5× to 2× without regenerating the audio
- **Spelling helper**: `Hello World` becomes `,H, e, l, l, o, Hello.  W, o, r, l, d, World.` (best with Latin script)
- **Background playback** with notification controls, even with the screen off
- **Material 3 style** interface with Auto, Light and Dark themes

## Requirements

- **Android 11 (API 30) or newer**
- A text-to-speech engine that supports your language

## Installation

1. Download the APK from [Releases](https://github.com/The-Arafatul-Islam/Repeat-Reader/releases/latest).
2. Open it and allow installation from your browser if Android asks.
3. Allow notifications so the playback controls can appear.

## How to Use

1. **Text**: type or paste your material.
2. **Voice**: choose an engine and voice.
3. **Playback**: set the loop count and interval.
4. Tap **Play**.

After changing text or voice settings, tap **Play** again.

## Troubleshooting

| Problem | Solution |
|---|---|
| Playback stops with the screen off | Set battery usage to **No restrictions** for Repeat Reader and your TTS engine |
| Language is not spoken correctly | Choose an engine or voice that supports it |
| Pitch has no effect | Some neural engines ignore pitch |
| "Text is too long" | Keep it under about 4,000 characters |

## Privacy

Repeat Reader does not request internet permission, has no ads and no tracking. Your last text and settings stay on your device. Audio is one temporary file in the app cache. Your chosen TTS engine follows its own privacy policy.

## Build From Source

Fork the repository, then open **Actions → Build APK → Run workflow**. The APK appears under **Releases**.

Before the first build, add two repository secrets under **Settings → Secrets and variables → Actions**: `KEYSTORE_BASE64` (your PKCS12 keystore with alias `app`, Base64 encoded) and `KEY_PASSWORD`. The keystore is never stored in the repository.

## Credits

- **[Arafatul Islam](https://github.com/The-Arafatul-Islam)**: Vibe Coder · App Idea · Bug Hunter
- **Claude (Anthropic)**: Code Writer

Inspired by Repeat TTS.

## License

Released under the [MIT License](LICENSE).
