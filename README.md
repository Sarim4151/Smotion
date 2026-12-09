# Smotion v2 — Offline Vox-Style AI Motion Graphics Studio for Android

An on-device Android (Kotlin + Jetpack Compose) Vox paper-collage motion graphics creator — **100% free, offline, signed for seamless updates, and tuned for 6 GB RAM phones (like CMF Phone 1)**.

## What's New in v2
- **Persistent Signing Key (`app/signing/smotion-update.keystore`)**: Every GitHub Actions build is signed with the same persistent key so you can install updates directly over the previous APK without losing your learned AI rules.
- **Surroundings-Aware Multi-Layer Scene Director**: Understands the setting, mood, background environment, main subject, and supporting props — not just literal nouns in the script.
- **Scene-by-Scene Live Preview & Single-Scene AI Fixer**: Build and preview one scene at a time. If something is wrong in Scene 3, tell the AI what to fix for *only Scene 3* without restarting the project.
- **AI Director Memory (Learns From Mistakes)**: Every correction you give is saved as a persistent rule and automatically injected into future scenes and projects.
- **Manual Scene Editor**: Directly edit headlines, spoken lines, timings, motion presets, background dim, sticker scale/position, and individual layers yourself.
- **Images + Animated GIFs + Video Clips**: Import static photos, looping GIFs, or MP4 clips into any layer (background, subject, or prop overlay) with Vox torn-paper cutouts and parallax motion.

## Best Local `.litertlm` Models for CMF Phone 1 (6 GB RAM)
1. **Best Reasoning & JSON Quality**: `Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm` (`litert-community/Qwen2.5-1.5B-Instruct`)
2. **Fastest & Lowest RAM (Safest with heavy GIFs/clips)**: `Qwen3.5-0.8B_int8.litertlm` (`litert-community/Qwen3.5-0.8B`)

## Push Update from Termux
```bash
cd ~/Smotion
unzip -o /sdcard/Download/Smotion-v2-android-project.zip -d .
git add .
git commit -m "Upgrade Smotion v2: signing key, scene-by-scene editor, AI memory, GIF & clip support"
git push -u origin main
```
