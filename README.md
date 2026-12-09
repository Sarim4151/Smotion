# Smotion — Offline Vox-Style AI Motion Graphics Generator for Android

An on-device Android (Kotlin + Jetpack Compose) motion-graphics video generator inspired by Vox paper-collage explainers — **100% free, offline, and with zero cloud API keys**.

## Features
- **Local AI Script Brain (`LiteRT-LM`)**: Import any `.litertlm` model (e.g. `Qwen3.5-0.8B_int8.litertlm` or `Gemma-3-1B`) to break your script into scenes, headlines, animations, and required image prompts — with a built-in offline heuristic fallback if no model is loaded yet.
- **Voiceover Import & Automatic Line-to-Scene Sync**: Import `.mp3`, `.wav`, or `.m4a` voiceovers. Smotion analyzes speech pauses from the audio waveform and automatically maps every script line and word-level caption timing to its exact scene.
- **Interactive "Ask -> Import -> Next" Asset Queue**: Smotion asks you one by one for each image a scene needs (e.g. *"Import an image of a coffee cup"*), optionally applies an offline **Vox Torn-Paper Sticker Cutout** (background removal + white torn border + drop shadow + masking tape), and moves to the next asset.
- **Hardware-Accelerated MP4 Export**: Renders 1080p 30 fps Vox-style paper-collage motion graphics directly on Android `Canvas` -> `MediaCodec` -> `MediaMuxer` with burned-in word-highlighted captions and muxed voiceover audio saved straight to `Movies/Smotion/`.

## Push from Termux & Auto-Build APK on GitHub Actions
```bash
pkg update && pkg install -y git unzip
mkdir -p ~/Smotion && cd ~/Smotion
unzip -o /sdcard/Download/Smotion-android-project.zip -d .
git init -b main
git remote add origin https://github.com/Sarim4151/Smotion.git
git add .
git commit -m "Initial Smotion offline Vox motion graphics Android app"
git push -u origin main
```
Once pushed, open the **Actions** tab on GitHub -> **Build Smotion Debug APK** -> download the `Smotion-debug-apk` artifact and install it on your phone.
