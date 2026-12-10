# Smotion v10.15 — Complete Studio Guide & AI Agent Specification (v10.15.0)

> **App:** Smotion (`com.sarim.smotion`)  
> **Current Version:** `10.15.0` (`versionCode = 41`)  
> **Channel:** *What, If and Why?* (Science, Myths, Superheroes, Comics, History, Money & Mysteries)  
> **Platform:** 100% Standalone Android (Kotlin + Jetpack Compose, Zero PC Dependency)  
> **Target Device:** CMF Phone 1 (6 GB RAM, MediaTek Dimensity 7300) & Android 8.0+ (`minSdk = 26`, `targetSdk = 35`)  
> **Repository:** `https://github.com/Sarim4151/Smotion`

---

## What's New in v10.10 – v10.15 (Pro Paper Motion, Adaptive Human Voice & Script Templates)
- **Smooth Cinematic Camera Motion (`CinemaPolishAndTransitionsRenderer.kt`, `RetentionMotionKit.kt`, `VoxDirectorPlaybook.kt`)**: Removed repetitive 2.5s jump-zooms and beat-pulse throbbing; upgraded camera motion to subtle 3% cubic ease-in-out drifts, `130 ms` directional cut motion-blur, and automatic `STATIC_LOCK` on maps, charts, timelines, boards, and editorial cards.
- **Emotion-Aware Human AI Voice (`LocalNeuralVoiceEngine.kt`)**: Added `VoiceEmotionMode` (`Auto Emotion (Smart)`, `Energetic`, `Enthusiastic`, `Calm & Warm`, `Suspense / Mystery`, `Studio Documentary`) + `Human Expressiveness` slider, sub-sentence breath pauses, studio vocal mastering (65 Hz high-pass, 7.6 kHz de-metallic smoothing, 210 Hz warmth), and smooth emotion-linked BGM ducking (`AudioMixerTranscoder.kt`).
- **Pro Paper Motion Kit (`ProPaperMotionKit.kt`)**: Added letter-by-letter kinetic typography, cut-letter ransom paper titles, 320 ms focus-rack photo reveals, Polaroid frames with corner masking tape, match-cut text flashes, offset jagged-mask lower thirds, cycling archival texture, depth-scaled paper layers, difference-blend viewfinder HUD, trim-path accents, and Android 13+ AGSL `RuntimeShader` beat lens pass.
- **14 Script-Adaptive Templates (`AutoTemplatePresetEngine.kt`)**: Auto-Pilot automatically picks the best theme, color grade, caption style, and stop-motion cadence from the script, plus automatic `BeatGrid.analyze()` syncing.

## What's New in v10.9 (Cinema Documentary Kit, Vintage Parchment Map & Exact Caption Sync)
- **Removed Black Chapter Cards Between Clips**: Eliminated full-screen dark chapter interstitials (`CHAPTER 01`, `ACT II`, etc.) so clips flow seamlessly. Replaced with a sleek non-intrusive **Corner Documentary HUD** (top-left tracked chapter/title + thin gold rule, top-right year/topic tag, bottom-right `01 / 08` scene counter).
- **Removed Persistent `VS` / `LEGEND vs DISCOVERY` Cards**: `"What if..."` hooks no longer trigger `VS` split boxes; `VS` split now appears only when the script explicitly compares two sides with `" vs "` or `"versus"`.
- **Removed Talking Cartoon Man Puppet**: Default `hostPersona` is now `NONE` and the bottom-left cartoon avatar is disabled so it never overlaps citations or captions.
- **Sample-Accurate Narration-to-Caption Sync**: `LocalNeuralVoiceEngine` now records exact per-sentence `(startMs, spokenEndMs, slotEndMs)` timestamps directly from generated audio samples, `VoiceoverAligner` locks scenes and words to the active spoken window (excluding sentence pauses), and `BeatGrid.snapCuts` no longer shifts cuts away from spoken voiceover on export.
- **Vintage Torn-Parchment Sepia World Map (`OfflineGeoMapRenderer.kt`)**: Replaced the dark-blue radar box with an antique torn-edge parchment world map featuring aged sepia/burnt-umber continents, paper fold creases, accurate coordinates for Ethiopia, Yemen, Turkey, England, Roanoke, Greece, Egypt, and multi-stop animated crimson-ink route arcs.
- **Cinema Editorial Motion-Graphics Kit (`render/CinemaEditorialKit.kt`)**: Added big tracked rolling stat/year reveals with thin gold rule (`1587`, `117 PEOPLE`, `400+ YEARS UNSOLVED`), dark glass route cards (`ENGLAND ---> ROANOKE`), clean hairline pointer callouts (`CARVED POST`, `FORT ENTRANCE`), horizontal animated gold milestone timelines (`1587 — 1588 — 1589 — 1590`), staggered dash-bullet lists (`CINEMA_DASH_BULLETS`), and 3-card numbered theory rows (`CINEMA_THEORY_CARDS`).

## What's New in v10.8 (Script-Driven Props + Easier Editing)

- **One look, every video**: the paper-collage style and colours from the reference clips stay the same for every script. Script-specific things only appear when the script asks for them:
  - **Typewriter headline** (letters type in + key clicks + bell) only when the line/headline mentions typewriter, typed, wrote, letter, telegram, document, report, journal, diary, newspaper, article, memo, dossier, classified or headline. Works on the torn-newspaper masthead and the Ribbon banner.
  - Already script-driven: paper map (place names), stat card (numbers), arrow + circle (look / meet / this is…), steam (coffee / tea / cooking), Starter Pack cutouts (named objects).
- **Scene editor tabs**: ✏️ Text • 🎬 Look & Motion • 📐 Layout • 🧩 Extras • ⏱ Timing — one topic at a time, less scrolling.
- **Every slider shows its value and has ↺ Reset** (button lights up only when moved):
  - Voice Speed: `0.84× · 16% slower` (reset 0.84×; 1.00× = normal talking).
  - Voice Pitch: `0.92× · 8% lower · −1.4 semitones` (reset 0.92×; 1.00× = natural pitch).
  - Pause Between Sentences: `600 ms (+80 ms)` (reset 520 ms).
  - Voice / BGM / SFX volume: `120% · 20% louder` (reset 100%).
  - Background Dim, Subject Size, Subject Up/Down, Caption Position, Film Grain, Cutout Sensitivity.

## What's New in v10.7 (Real Paper Feel + Sound for Every Move)

Same **Retention Motion Pack** switch controls all of this (ON by default).

| Feature | What it does |
|---|---|
| **Sound for every move** | Export mix adds: soft thump on each punch-in, paper pop on stat cards, marker squeak on arrows, whoosh on exit moves, map-unfold rustle on the paper map, typewriter key clicks + bell on Ribbon headlines. Timings come from the same code the painter uses, so sound and picture match (and land on the beat). Uses the SFX volume slider; off when Auto SFX is off. |
| **Diorama blur** | Diorama-look scenes draw the background at 1/4 size and scale it up = soft miniature-set blur; cutouts stay sharp. ~0.5 MB extra. |
| **Real paper finish** | A fibre-grain paper tile (made once, 256 KB) plus two soft fold creases over the whole set, under captions. |
| **Lift shadows** | Hero and stacked layers get a second offset shadow, so they float above the paper set. |
| **Stop-motion boil** | Hero, extra layers, props and stat cards shift 1–2 px / <1° every 2 poster frames, like hand-moved paper. |
| **Typewriter headlines** | Headlines type in letter by letter (45 ms each) with a blinking block cursor; the mixer adds clicks and a bell. **Since v10.8 this only happens when the script asks for it** (see v10.8). |
| **Starter Pack review** | Vault → **Starter Pack review** chip: thumbnails of every downloaded cutout. **Swap** fetches the next public-domain match for that name; delete removes it. |

## What's New in v10.6 (Retention Motion Pack + Beat Sync)

All of it is drawn in code (no extra pictures), so it is safe on a 6 GB RAM phone. One switch turns it all on/off: **Stage 1 → Retention Motion Pack** (ON by default, saved per project).

| Feature | What it does | When it fires (automatic) |
|---|---|---|
| **Pacing punch-in** | Camera punches in ~4.5 % every ~2.5 s (max 3 per scene) | Any scene longer than 3 s; snapped to the music beat |
| **Hook slam** | Scene 1 slams in from 118 % → 100 % with an impact shake, and the hero uses Collage Burst | First scene only |
| **Exit moves** | Hero + layers + props + cards fly left, fly right or tear away upward in the last 300 ms | Every scene except the last (alternates) |
| **Paper map zoom** | Circle-mask reveal of a cream paper atlas, zoom onto the named country, the country lifts as an accent cutout, red pin + tape label | Line names a place (e.g. Ethiopia, Japan, Brazil) and no board/diagram/other overlay is set |
| **Stat counter card** | Taped newsprint card pops in and counts the number up (3 MILLION, 70%, $1,500) | Line has a number with a unit, or ≥ 100; bare years are skipped |
| **Draw-on arrow + circle** | Red marker loop draws around the subject, then an arrow draws on toward it | Line says look / see / meet / notice / watch / here / "this is…" |
| **Key-word captions** | Numbers and Names stay yellow and pop 18 % when spoken | Classic caption style |
| **Beat sync** | BGM tempo is detected on the phone (70–165 BPM). Layer pops, stat cards and arrows start on a beat; on export every cut within 150 ms of a beat moves onto it | Any BGM with a steady pulse (BPM shows on the switch) |
| **Per-scene look picker** | Stage 2 → **Scene Look**: Auto / Diorama / Red Poster / Title Card / Ribbon | Manual override; Auto keeps the old rules |
| **Lighter backgrounds** | Background photos/videos are stored as RGB_565 (half the memory) | Always |

Limits: the custom caption styles (not Classic) do not get key-word colors yet. Beat-snapped cuts are export-only (the live preview keeps the voice timing). The paper map knows about 20 regions/countries (the same ones as the route map).

## What's New in v10.5 (Paper Collage Studio Look + Starter Paper Pack)
- **Paper Collage Studio Look (Stage 1 toggle, ON by default, `render/CollageMotionKit.kt`)**: Every scene automatically gets one of four reference-style looks:
  | Look | When it is picked | What moves |
  |---|---|---|
  | **Torn Title Card** | Scene 1 (the hook) | Orange-red paper, headline printed huge on a torn cream sheet that pops in and slowly pushes in, paper confetti falling and spinning |
  | **Paper Diorama** | Lines about places / nature / history (`forest`, `mountain`, `river`, `village`, `ancient`, `coffee`, `discovered`...) | Mustard paper, layered paper mountains with snow caps, paper-cut pine + leafy trees swaying on both sides with parallax, drifting paper clouds & confetti shapes |
  | **Newsprint Poster** | Every 3rd scene (2, 5, 8...) | Bold red poster, torn newspaper strips top & bottom with halftone dots, masking tape & mustard chevrons, 5 small sticker copies of the scene's paper prop drifting/rotating around the hero |
  | **Ribbon Banner** | Every 3rd scene (3, 6, 9...) | Cream paper with stars & dots, headline on a red notched ribbon sliding in from the left, two paper gears spinning |
  - Lines mentioning `coffee`, `tea`, `steam`, `smoke`, `cook`, `brew`... also get rising **paper steam wisps**.
  - With the look ON, Auto-Pilot keeps **backgrounds as paper** (background slots are auto-resolved) and only fetches **main-subject cutouts** — exactly like the reference videos. Turn it OFF for classic photo backgrounds. A manually imported background photo is always respected.
- **Starter Paper Pack (`media/StarterPaperPack.kt`)**: 70 named vintage cutouts (people, gods & monsters, anatomy, science instruments, planets, machines, plants, animals, landmarks) fetched from Openverse with a **CC0 / Public-Domain-only** filter (rawpixel's public-domain engravings first), auto-converted to torn-paper PNGs and saved in the Vault as `Starter • <name>`.
  - **Script-aware**: during Auto-Pilot, the pack items your script mentions (by name or synonym, e.g. `ethiopian` → `coffee`, `pharaoh`/`egypt` → `pharaoh`) are installed automatically (max 10 new per run) and attached to the matching scenes before any online search.
  - **One tap** in Stage 1: **Download Starter Paper Pack** installs every item for offline use.
  - Asset priority per scene: your Vault match → Starter Pack cutout → online auto-fill (Museums/NASA/Pexels/Pixabay/Unsplash/Wikimedia/Openverse) → Missing-Asset card in Stage 2.
- **Motion-design principles built in** (stagger, overshoot, squash & stretch, 12 fps stop-motion): headlines on the torn masthead, ribbon banner and title card now type in **word-by-word** (each word pops in 70–90 ms after the previous one with overshoot), and **Sticker Pop-In** / **Collage Burst** subjects squash & stretch as they land.
- **Layer Stack (Stage 2 → Scene Layers)**: stack several pictures in one scene. Slot order = stack order (chips are numbered); the first Main Subject is the hero, every extra **Subject Layer** lands in front of it one by one (260 ms stagger, overshoot + squash) with its own depth parallax and gentle bob. Use **+ Subject Layer**, **◀ Back** / **Front ▶** to build and reorder the stack (undo works).
- **Phone-safe layer cap (6 GB RAM)**: max **3 subject layers per scene** (1 hero + 2 extras). Only the hero may be a GIF/video; extra layers render as small still pictures (560 px, 1 frame, about 1.3 MB each), so a stacked scene stays near 60 MB of pictures instead of 160 MB+. The **+ Subject Layer** button refuses a 4th layer.
  - **Automatic**: when a line names more than one Starter Pack subject (e.g. "Zeus fought Poseidon", "a farmer found coffee"), Auto-Pilot adds up to 2 extra subject layers for that scene by itself.
- **Honest limit**: the reference clips' talking mouths / moving hands are generative AI video. Smotion animates paper layers, props, text and camera offline; it does not generate new character motion.

### Smart Auto-Fill + Ask Only When Missing
- **Every Scene, Every Slot Auto-Filled**: Full Auto-Pilot now searches online for BOTH the `background` and `main_subject` of every scene (previously only the first empty slot per scene), up to 3 scenes in parallel. It tries the slot's visual prompt, then headline + prompt, then proper nouns from the spoken line, then the headline; ranks hits by title relevance; avoids reusing the same image across scenes; and falls through up to 3 candidates if a download fails.
- **Missing-Asset Request Card (Stage 2)**: Only slots that still have no match online appear in a red card at the top of Stage 2: `Scene N • Role`, what visual is needed, an editable search keyword, and 1-tap **Gallery**, **Search**, **Skip**, plus **Retry Online Auto-Fill** and **Skip All → Paper Props**. Prop overlay slots are left to the procedural paper-prop library and never nag you.
- **Local AI (`.litertlm`) Reliability**: The script is sent to on-device models in chunks of 6 sentences with a 150 s per-chunk timeout and a 7 min total budget; truncated/malformed JSON is salvaged scene-by-scene; the director is told exactly what Smotion can render and that asset prompts are stock-photo search queries. The guard now ALWAYS returns exactly one scene per sentence with the exact spoken line (keeps captions + voice sync correct); any line the model missed is directed by the offline playbook.
- **Gemini Fix**: Moved off the retired `gemini-2.0-flash` to `gemini-flash-latest` (fallback `gemini-2.5-flash`), 90 s timeout.
- **Clean Paper-Collage Fix**: Particles are decided only from the spoken line + headline (auto-written surroundings no longer trigger starfields); surroundings use whole-word matching ("started" ≠ star, "research" ≠ sea); "explosion" no longer triggers fire embers.
- **Mood BGM Fix**: Auto-Pilot always attaches the script's mood-matched BGM (downloaded CC track or offline-synth fallback); downloaded `.ogg` tracks are now detected as cached.
- **Reliability**: Met Museum search fixed (`v1` API path), downloads are written atomically (no corrupt cached images), all photo decodes for cutouts are downsampled to 1600 px (prevents OOM on 6 GB RAM), cutout failures fall back to the raw photo instead of crashing, and Auto-Fill / Auto-Pilot / media download failures are logged to **Logs**.

## What's New in v10.4 (Neural TTS Fix, Live Logs, Local AI Scene Guard & Clean Paper-Collage)
- **Fixed Built-In Neural TTS Zero-Audio Bug**: Pinned GitHub Actions Sherpa-ONNX Android AAR to `sherpa-onnx-1.12.21.aar` (which retains full native `espeak-ng` + `piper-phonemize` support removed in upstream v2.0.x), added Unicode punctuation sanitization (`—`/`“”`/markdown) + empty-sentence retry + `espeak-ng-data` verification so Ryan, Lessac, Kokoro-82M, and Pratham Hindi synthesize crisp human audio offline.
- **In-App Live Diagnostic Log System (`storage/SmotionLogStore.kt`)**: Tap the **Terminal / Logs** icon in the TopAppBar (from Stage 1, 2, or 3) or the **Logs** Quick-Dock chip to inspect real-time color-coded logs for Neural TTS, Local AI (`.litertlm`), Auto-Pilot, Media Auto-Fill, and Video Render — with **Copy All**, **Save .txt to Downloads**, and **Clear**.
- **Local AI Scene-by-Scene & Asset Slot Guard (`ai/LocalScriptBrain.kt`)**: Compacted the on-device `.litertlm` prompt for 1B–4B models and added a hard structural guard so multi-sentence Shorts/documentary scripts are ALWAYS split sentence-by-sentence into distinct scenes and EVERY scene is guaranteed concrete `background` + `main_subject` visual asset prompts.
- **Clean Paper-Collage Motion Graphics (`ai/AutoVfxDirector.kt`)**: Removed automatic particle/VFX clutter (`ARCHIVE_DUST`, `FLOATING_CURRENCY`, `FLYING_PAPER_DOCS`, `DIGITAL_DATA_RAIN`, `FILM_BURN_LEAK`, etc.) from default documentary/paper-collage scenes. Particles now auto-trigger strictly only when the script explicitly depicts deep space, storms/lightning, fire/volcanoes, blizzards/snow, Tartarus/underworld, or comic/multiverse energy (manual Stage 2 overrides remain available).

## What's New in v10.3 (Zero-Gap Full Automation Polish)
- **Built-In Hindi Human AI Dubbing**: **Dub to Hindi** automatically uses your installed **Pratham Hindi (`piper_hi_pratham`)** offline neural voice pack first before falling back to system TTS.
- **Complete Multi-Project Shelf Serialization**: Saving to the Project Shelf now persists all v9.2–v10.3 scene fields (`particlePreset`, `vfxPreset`, `transitionType`, `cameraMotion`, `chapterTitle`, `chartDataSpec`, `guidedComicPanelPan`, `boardLines`).
- **Full Auto-Pilot Auto-BGM & Retention Pacing Audit**: Automatically attaches a downloaded mood BGM track (if none is picked yet) and populates your Stage 3 Retention Pacing Audit score immediately upon planning.
- **Stage 1 Quick-Dock Brand Polish Chips**: Restored compact 1-row toggles for **Progress Bar**, **1s Tear Hook**, **Subscribe Stamp**, and **Clear Logo**.
- **Live Audio Mix Preview**: Stage 2 playback now previews both voiceover and BGM honoring your live `voiceGain` and `bgmGain` sliders.

## What's New in v10.2 (Direct 1-Tap API Key Links Inside Vault)
- **Direct "Get Key ↗" Links in Permanent API Keys Vault**: Every API key field (`Pexels`, `ElevenLabs`, `NASA`, `Pixabay`, `Unsplash`, `Freesound`, and `Gemini`) now has a direct clickable **Get Key ↗** button that opens the official developer portal right from inside Smotion so you can grab and paste your free key in seconds.

## What's New in v10.1 (Built-In 100% Offline Human AI Voice Generator)
- **Built-In Sherpa-ONNX Neural TTS (`audio/LocalNeuralVoiceEngine.kt`)**: Runs studio-quality human neural voices natively inside Smotion on your phone (arm64-v8a) with **zero external apps, zero PC dependency, and zero API keys**.
- **5 Curated 1-Tap Voice Packs**:
  - **Ryan Documentary (US Male, ~64 MB)** — fast, crisp YouTube documentary narrator (recommended).
  - **Lessac Explainer (US Female, ~64 MB)** — warm Vox-style explainer narrator.
  - **Ryan Studio HD (US Male, ~110 MB)** — higher-fidelity studio documentary male voice.
  - **Kokoro-82M Studio (11 Human Voices, ~345 MB)** — ultra-natural English neural TTS with 11 US/UK speakers (`Heart`, `Bella`, `Nicole`, `Sarah`, `Sky`, `Adam`, `Michael`, `Emma`, `Isabella`, `George`, `Lewis`).
  - **Pratham Hindi (IN Male, ~64 MB)** — 100% offline natural Hindi documentary narrator.
- **Auto-Pilot Priority #1**: Once you download any voice pack inside Stage 1, **Full Auto-Pilot** automatically uses your built-in human AI voice first (falling back to ElevenLabs if configured, then Android TTS), complete with documentary sentence pauses and broadcast mastering.

## What's New in v10.0 (Full Auto-Pilot & 100% Connected Engine)
- **True 1-Tap Full Auto-Pilot Mode (ON by default in Stage 1)**: Paste your script and tap **Run Full Auto-Pilot & Direct Video** to automatically chain:
  1. **Auto-Voiceover**: Uses your saved ElevenLabs key if configured, otherwise generates a 100% offline narrator draft WAV automatically.
  2. **3-Tier AI Directing**: Local on-device LiteRT-LM (`.litertlm`) → Saved Gemini API key (if configured in the Permanent Vault) → Built-in zero-key offline `VoxDirectorPlaybook`.
  3. **Auto Geo-Route Prefetch**: Automatically fetches real GPS flight coordinates via OpenStreetMap Nominatim for every `GEO_FLIGHT_PATH` / `WORLD_MAP_ROUTE` scene.
  4. **Genre-Aware Multi-API Visual Auto-Fill + Torn-Paper Cutouts**: Automatically fills empty slots across all scenes using your Vault, **Pexels**, **Pixabay**, **Unsplash**, **NASA APOD/Archive**, **Art Institute of Chicago**, **Cleveland Museum of Art**, **Wikimedia Commons**, and **Openverse**, automatically applying Vox torn-paper cutouts to foreground subjects and populating source citations.
- **All 7 Permanent Vault API Keys Live-Wired**: `Pexels`, `Pixabay`, `Unsplash`, `NASA`, `Freesound`, `ElevenLabs` (+ Voice ID), and `Gemini` are all permanently persisted in `ApiKeysStore` and actively queried by their respective engines (`FreeDocumentaryMediaFetcher`, `FreeSfxArchiveFetcher`, `ResearchPaperAndScienceClient`, `ElevenLabsVoiceClient`, `LocalScriptBrain`).
- **Full Global Toggle Persistence**: `ProjectStorage` auto-save/resume now persists `autoVfxDirectorEnabled`, `showRetentionBar`, `enablePaperTearHook`, `showSubscribeStamp`, `enableEndScreenOutro`, `hostPersona`, and `fullAutoPilotEnabled` across app restarts.

## 1. Quick Start for Creators (Step-by-Step)

### Step 1: Install Optional On-Device AI Models (100% Phone-Only)
You can use Smotion completely offline without any PC:
1. **On-Device Script AI (LiteRT-LM `.litertlm`)**: Download an ungated 6 GB RAM-friendly model such as `Qwen2.5-1.5B-Instruct` or `Gemma-4-E2B` from Hugging Face (`litert-community`), then tap **Import Local AI Model** in Stage 1.
2. **On-Device Human-Like AI Voice (Sherpa-ONNX Kokoro-82M / Piper)**: In Stage 1, tap **Download Free On-Device AI Voice APK (Sherpa-ONNX Kokoro / Piper)** (opens `https://k2-fsa.github.io/sherpa/onnx/tts/apk-engine.html`), install a Kokoro or Piper `arm64-v8a` APK, and select the `★ Sherpa (AI)` engine chip inside Smotion.
3. **Optional Cloud Voice (ElevenLabs)**: Paste your `xi-api-key` in Stage 1 and choose from curated documentary presets.

### Step 2: Create a Video (3 Stages)
1. **Stage 1 — Setup (`1. Setup`)**:
   - Paste or write your script (or tap **Sync Pack** in the top bar to load a full Episode Pack from an AI agent).
   - Choose your **Voice** (Offline Local Neural / Sherpa-ONNX with Speed, Pitch & Breath Pause sliders, ElevenLabs, or Import MP3/WAV).
   - Pick your **Visual World / Theme** (`Vox Classic Yellow`, `What, If & Why Slate`, `Newsprint Crimson`, `Science Blueprint`, `Myths & Legends`, `Superheroes & Comics`).
   - Pick your **Paper-Cutout Host Puppet** (`Doc Narrator`, `Myth Sage`, `Comic Hero`, `Detective`, or `No Puppet`).
   - Optionally select **BGM**, **Custom `.ttf`/`.otf` Font**, or tap **1-Tap Offline Hindi Auto-Dub** to generate a Hindi version automatically.
   - Tap **Analyze Script & Start Scene-by-Scene Director**.
2. **Stage 2 — Scene Director (`2. Direct`)**:
   - Tap any scene pill or scrub the **96-bar Visual Waveform Timeline** (yellow = scene cuts, cyan = SFX cues).
   - Drag or pinch-zoom directly on the live HD preview to position subjects.
   - **Auto-Illustrated Scenes**: Even if you import zero photos, Smotion automatically assigns one of **38+ built-in paper-cutout vector props** matched to the scene's topic.
   - **Free Online Media Search (Zero API Key)**: Tap **Auto-Fetch Free Media** to search **Wikimedia Commons**, **The Met Museum Open Access API v1.1** (myths, paintings, sculptures), **NASA Image Library** (space, planets), and **Openverse** (comics, pop culture, CC art).
   - **Reusable Studio Asset Vault**: Tap the **Folder icon** in the top bar anytime to search stored assets, filter by role, reuse an asset in 1 tap, **delete individual assets** (frees disk space immediately), **Clear All**, or **Delete Draft**.
3. **Stage 3 — Export (`3. Export`)**:
   - Tap **Render Final MP4** to hardware-encode a 30 fps `1080×1920` (9:16 Shorts) or `1920×1080` (16:9 YouTube) video with mastered voiceover, ducked BGM, auto SFX, lip-synced host puppet, and audio-burst-synced captions.

---

## 2. Optional AI Agent Sync System (`EpisodePackImporter.kt`)

Any AI agent (Gemini, Claude, ChatGPT, or a local model) can prepare a complete episode for Smotion so the user imports everything in **1 tap** via **Sync Pack** (top bar download icon).

### Supported Formats
1. **Raw JSON** (pasted directly into the Sync Pack dialog) or a **`.json`** file.
2. **`.zip` Episode Pack** containing `episode.json` at the root plus any custom PNG/JPG/GIF/MP4/MP3/WAV assets inside the ZIP (e.g., `assets/zeus.png`, `voiceover.wav`). All unpacked assets are automatically saved into the permanent **Studio Asset Vault**.

### Exact `episode.json` Schema (Copy-Paste Template for AI Agents)

```json
{
  "title": "What If Gravity Stopped for 5 Seconds?",
  "aspectFormat": "9:16",
  "theme": "EDITORIAL_DARK",
  "hostPersona": "DOCUMENTARY_HOST",
  "channelWatermark": "WHAT, IF AND WHY?",
  "voiceoverFile": "",
  "bgmFile": "",
  "scenes": [
    {
      "id": 1,
      "storyAct": "act_what",
      "showActBumper": true,
      "headline": "GRAVITY TURNS OFF",
      "line": "What if Earth's gravity suddenly vanished for just five seconds?",
      "surroundings": "Warm editorial paper collage sky with drifting clouds",
      "animation": "pop_in",
      "graphicOverlay": "newspaper_quote",
      "graphicCalloutText": "9.8 m/s² -> 0.0 m/s²",
      "sourceCitation": "NASA Earth Fact Sheet",
      "sfxCue": "dramatic_boom",
      "boardSurface": "none",
      "boardLines": [],
      "scienceDiagram": "none",
      "assetRole": "main_subject",
      "assetPrompt": "Earth planet floating in space",
      "assetFile": "",
      "assetUrl": ""
    }
  ]
}
```

### Allowed Enum Values for AI Agents
- **`theme`**: `VOX_YELLOW`, `EDITORIAL_DARK`, `NEWSPRINT_RED`, `COBALT_ZINE`, `MYTHOLOGY_GOLD`, `COMIC_POP`
- **`hostPersona`**: `NONE`, `DOCUMENTARY_HOST`, `MYTH_SAGE`, `COMIC_HERO`, `DETECTIVE`
- **`aspectFormat`**: `9:16` or `16:9`
- **`storyAct`**: `none`, `act_what`, `act_if`, `act_why`
- **`animation`**: `pop_in`, `ken_burns`, `slide_tape`, `tilt_wiggle`, `paper_wipe`, `collage_burst`
- **`graphicOverlay`**: `none`, `stat_counter`, `bar_chart`, `highlight_circle`, `callout_arrow`, `newspaper_quote`, `world_map_route`, `timeline_eras`, `formula_blackboard`, `hypothesis_split`, `kinetic_highlight`, `vs_split_screen`, `comic_panel_pan`
- **`sfxCue`**: `auto`, `paper_rip`, `camera_shutter`, `typewriter_ding`, `sci_fi_ping`, `chalk_scratch`, `chalk_writing_loop`, `marker_squeak`, `whoosh_fast`, `clock_ticking`, `heartbeat_tense`, `page_flip`, `glitch_static`, `reveal_chord`, `dramatic_boom`, `none`
- **`boardSurface`**: `none`, `green_blackboard`, `lab_whiteboard`, `blueprint_grid`, `archival_notebook`
- **`scienceDiagram`**: `none`, `orbit_gravity`, `atom_particles`, `dna_helix`, `wave_frequency`, `cause_flowchart`, `function_graph_2d`, `equation_morph`, `vector_field`
- **`assetRole`**: `background`, `main_subject`, `prop_overlay`

---

## 3. Complete Architecture Map (58 Kotlin Files — new v10.5–10.8 files listed first)

| Package | File | Purpose |
| :--- | :--- | :--- |
| `render/` | `CollageMotionKit.kt` | v10.5 four paper-collage looks (Diorama / Newsprint Poster / Title Card / Ribbon), kinetic word-by-word headlines, typewriter line, prop scatter, steam & confetti |
| `render/` | `RetentionMotionKit.kt` | v10.6–10.8 retention pack: pacing punch-in, hook slam, exit moves, draw-on arrow/circle, stat counter card, key-word test, typewriter trigger, stop-motion boil, paper grain finish, and `motionSfx()` (the sound list the mixer uses) |
| `audio/` | `BeatGrid.kt` | v10.6 on-device BGM tempo finder (70–165 BPM) + cut snapping (≤150 ms) |
| `media/` | `StarterPaperPack.kt` | v10.5 70 named public-domain cutouts (Openverse CC0/PD), script matching, install tracking |
| `app/src/test/` | `RetentionLogicTest.kt` | 8 JVM tests: beat grid, cut snap, stats, key words, pointer/typewriter triggers, motion sounds, boil |
| `com.sarim.smotion` | `MainActivity.kt` | Edge-to-edge Compose host activity |
| `ai/` | `LocalScriptBrain.kt` | On-device LiteRT-LM (`.litertlm`) inference engine |
| `ai/` | `VoxDirectorPlaybook.kt` | Deterministic & LLM scene planner (1 clean hero per scene) |
| `ai/` | `DirectorMemoryStore.kt` | Persistent user rules & learned director lessons |
| `audio/` | `OfflineNarratorDraft.kt` | Sentence-by-sentence offline TTS with breath pauses, warm EQ, Sherpa-ONNX engine selector, and Hindi (`hi-IN`) + English (`en-US`) support |
| `audio/` | `ElevenLabsVoiceClient.kt` | Optional ElevenLabs studio narration client |
| `audio/` | `VoiceoverWaveformExtractor.kt` | 96-bar timeline waveform, 100ms lip-sync speech envelope, and audio-burst word-level caption aligner |
| `audio/` | `VoiceoverAligner.kt` | Audio duration reader & scene timing alignment |
| `audio/` | `AudioMixerTranscoder.kt` | Master AAC mixer (voice enhancer + ducked BGM + procedural SFX) |
| `audio/` | `AudioPackManager.kt` | Mood BGM pack downloader & offline cache |
| `audio/` | `SceneAudioPreviewPlayer.kt` | Live scene audio playback synced with preview canvas |
| `media/` | `FreeDocumentaryMediaFetcher.kt` | Zero-API-key fetcher: Wikimedia Commons, The Met Museum v1.1, NASA Library, Openverse + optional Pexels |
| `model/` | `SmotionModels.kt` | Core data classes & enums (`SceneBeat`, `VoxTheme`, `HostPuppetPersona`, `CreatorStylePreset`, `VaultAsset`) |
| `render/` | `VoxFramePainter.kt` | Master Canvas renderer shared by live preview & MP4 export |
| `render/` | `VoxVideoRenderer.kt` | Hardware-accelerated 30 fps H.264/AAC MP4 encoder |
| `render/` | `FrameLayoutEngine.kt` | Strict non-overlapping boundary engine for 9:16 & 16:9 + text auto-fit |
| `render/` | `PaperCollageSceneryRenderer.kt` | 6 tactile paper-collage worlds (incl. Myths & Legends + Comic Halftone), torn masthead, channel seal, and sweeping yellow highlighter clipping |
| `render/` | `PaperCutoutPropLibrary.kt` | 38+ procedural HD paper-cutout vector props across Science, Myths, Superheroes/Comics, and Mysteries |
| `render/` | `PaperHostPuppetRenderer.kt` | 100% on-device lip-synced paper-cutout host puppet (4 personas) |
| `render/` | `OfflineGeoMapRenderer.kt` | High-detail offline vector world map with Bezier coastlines & route arcs |
| `render/` | `ScienceDiagramRenderer.kt` | Animated science diagrams + full-screen `WHAT / IF / WHY` act bumpers |
| `render/` | `ManimScienceRenderer.kt` | 2D function graphs, equation morphs & physics vector fields |
| `render/` | `BoardWriterRenderer.kt` | Live chalk/marker blackboard, whiteboard, blueprint & notebook writer |
| `render/` | `StickerCutoutProcessor.kt` | Auto-PNG background remover + Finger-Touch Edge Cleaner + Jagged Torn Paper Border Effect + Vault PNG saver |
| `render/` | `SpecialSceneEffectsRenderer.kt` | VS Split-Screen Battle, Comic 3-Panel Zoom, Retention Progress Bar, 1s Paper-Tear Hook Opener & Subscribe CTA Stamp |
| `render/` | `MediaLayerDecoder.kt` | Memory-safe Bitmap/GIF/Video frame decoder for 6 GB RAM |
| `storage/` | `EpisodePackImporter.kt` | Optional `.zip` / `.json` / paste Gemini Episode Pack sync importer |
| `storage/` | `AssetVaultStore.kt` | Permanent on-device asset storage with search, reuse, individual delete, clear all, and MB usage tracker |
| `storage/` | `ProjectStorage.kt` | Auto-save & resume project persistence |
| `storage/` | `CustomFontManager.kt` | Custom `.ttf` / `.otf` channel font importer |
| `storage/` | `CustomLogoManager.kt` | Custom channel PNG logo uploader & circular paper seal stamp |
| `storage/` | `MultiProjectStore.kt` | Multi-Project Studio Shelf (save, open, duplicate & delete multiple episodes) |
| `ui/` | `SmotionTheme.kt` | Pro Obsidian Studio dark Material 3 palette & rounded shapes |
| `ui/` | `SmotionApp.kt` | Full Compose UI: Top bar, 3-step stepper, Setup, Director, Export, Sync Pack & Asset Vault modals |
| `viewmodel/` | `SmotionViewModel.kt` | Central reactive state & coroutine orchestration |

---

## 4. Build, Signing & GitHub Actions Rules (For Developers & AI Agents)

- **Build Stack:** AGP `8.11.1` • Kotlin `2.4.20` • Gradle `8.14.4` • JDK `17` • `litertlm-android:0.19.1`
- **Persistent Updateable Signing Keystore (NEVER REPLACE):**
  - Path: `app/signing/smotion-update.keystore`
  - Alias: `smotion`
  - SHA-256: `D6:72:38:38:05:3A:6B:95:FA:22:A1:A8:D8:9E:4E:3B:D4:C8:2F:E1:32:76:EC:84:F9:43:8F:7A:46:47:79:C2`
- **Run tests (JVM, no phone needed):** `gradle :app:testReleaseUnitTest`
- **Hard Project Constraints:**
  1. **100% Standalone Android**: Never add features that depend on a PC or external server.
  2. **No YouTube Thumbnail Exporter**: Explicitly excluded by the channel owner.
  3. **Keep `SMOTION_GUIDE.md` Updated**: Every future version bump MUST update the version header, changelog, architecture table, and Episode Pack schema in this file.
  4. **Zero-Error Pre-Push Audit**: Verify brace/string balance, `@OptIn` annotations, nullable types, and `versionCode` bump before zipping.

### Standard Termux Push Command
```bash
cd ~/Smotion
LATEST_ZIP=$(ls -t ~/storage/downloads/Smotion-v*.zip | head -n 1)
unzip -o "$LATEST_ZIP" -d .
git add -A && git commit -m "Update Smotion" && git push
```

---

## 5. Version Changelog

- **v9.1.0 (`versionCode = 17`)**: Added **Auto-PNG + Torn Paper on Import / Online Fetch** toggle right inside the Stage 2 Scene Import Window (automatically converts both local imports and online-fetched Wikimedia/Met/NASA/Openverse images into transparent Torn Paper PNGs & saves them to the Vault), plus a 1-tap **Fine-Tune in Auto-PNG Studio** button on every imported scene slot.
- **v8.0.0 (`versionCode = 14`)**: Added **Auto-PNG + Torn Paper Cutout Studio** (auto background removal, sensitivity slider, finger-touch edge cleaner, jagged torn paper border, direct save to Vault), **VS Split-Screen Battle** & **Comic 3-Panel Zoom** overlays, **Retention Progress Bar**, **1s Paper-Tear Hook Opener**, **Subscribe CTA Paper Stamp**, **Custom Channel Logo PNG** in top-right seal, and **Multi-Project Studio Shelf** (Save/Open/Duplicate/Delete).
- **v7.6.0 (`versionCode = 13`)**: Added optional **Gemini Episode Pack Sync** (`.zip`/`.json`/paste), upgraded **Permanent Studio Asset Vault** with individual/bulk delete & storage MB tracking, polished **Obsidian Studio UI** with 3-step progress stepper, and added **`SMOTION_GUIDE.md`**.
- **v7.5.0 (`versionCode = 12`)**: Made app 100% standalone Android (removed PC server), added **38+ Paper-Cutout Props** (Science, Myths, Superheroes/Comics, Mysteries), **Myths & Legends** + **Superheroes & Comics** visual worlds, **Lip-Synced Paper Host Puppet**, **Newspaper Clipping Sweeping Highlighter**, **Audio-Burst Word-Level Caption Sync**, **4 Free Zero-API-Key Online Media APIs** (Wikimedia, The Met v1.1, NASA, Openverse), and **1-Tap Offline Hindi Auto-Dub**.
- **v7.4.0 (`versionCode = 11`)**: Added on-device **Sherpa-ONNX / Piper TTS Engine Selector** with Android `TTS_SERVICE` manifest queries.
- **v7.3.0 (`versionCode = 10`)**: Upgraded offline TTS to sentence-by-sentence synthesis with real silent breath pauses, speed/pitch/pause sliders, warm vocal EQ, and optional **ElevenLabs** client.
- **v7.2.0 (`versionCode = 9`)**: Added tactile **Paper-Collage Scenery Renderer**, removed `"SCENE X/Y"` debug label, upgraded to floating documentary subtitles, isolated `WHAT / IF / WHY` act bumpers.
- **v7.1.0 (`versionCode = 8`)**: Added **`FrameLayoutEngine`** strict non-overlapping boundaries, upgraded HD Bezier offline world map, hid center snap-guide unless Safe Zones is ON.
- **v7.0.0 (`versionCode = 7`)**: Added offline vector world map, 96-bar waveform timeline scrubber, and custom `.ttf`/`.otf` channel font importer.

### v9.1.0 (`versionCode = 17`) — Ultimate Documentary Studio Upgrade
- **On-Device AI Subject Segmentation (`MlKitSubjectCutoutEngine.kt`)**: Integrates `com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1` (~200 KB APK overhead, 100% on-device) to cleanly cut out people, statues, and superheroes from busy photos & comic panels before wrapping them in Smotion's Torn Paper border (with seamless fallback to flood-fill).
- **3 New Viral Documentary Overlays (`SpecialSceneEffectsRenderer.kt`)**:
  - `RED_STRING_BOARD` — Corkboard with 3 pinned evidence cards, animated taut crimson yarn, and red `"CONNECTED"` stamp.
  - `REDACTION_CENSOR` — Declassified CIA dossier with black censor bars that peel open on beat + crimson underline.
  - `GEO_FLIGHT_PATH` — Johnny Harris-style vintage/dark atlas powered by `NominatimGeoResolver.kt` (free OpenStreetMap Nominatim + offline 55-city table) with pulsing pins, curved dashed route arc, and rotating airplane icon.
- **2 New Free Zero-API-Key Online Libraries**:
  - **Library of Congress JSON API (`loc.gov`)** inside `FreeDocumentaryMediaFetcher.kt` (millions of historic photos, maps & newspapers).
  - **Internet Archive CC0 Sound Effects (`FreeSfxArchiveFetcher.kt`)** to search & download real CC0 SFX straight into your Asset Vault.
- **Precision Speech-Envelope Word Alignment (`VoiceoverAligner.kt`)**: Snaps imported voiceover karaoke captions to actual spoken bursts so words never drift across pauses.
- **Creator YouTube Studio Publishing (`YouTubeExportHelper.kt`)**: 1-Tap **9:16 Shorts Auto-Reframe** across all scenes + 1-Tap **YouTube Chapters + `.srt` Subtitles Exporter** to `Downloads/Smotion/`.

---

## What's New in v9.2.0 (`versionCode = 18`)
1. **10 Hardware-Accelerated Procedural Particle Systems** (`ViralParticlesAndVfxRenderer.kt`): Archive Dust Motes, Fire Embers, Comic Speedlines, Space Starfield, Storm Rain + Lightning, Flying Paper Docs, Snow/Mist, Digital Data Rain, Golden Mythic Motes, and Floating Currency.
2. **8 Viral Documentary Visual FX & Transitions**: Film Burn / Organic Light Leak, Ink-Bleed Reveal, CRT/VHS Scanlines & RGB Glitch, Impact Camera Shake, 3D Parallax Depth Drift, Spotlight Focus Dimmer, Radar/Sonar Sweep, Comic Halftone Ben-Day Dots, plus Before vs. After Curtain Wipe.
3. **AI Auto-VFX Director (`AutoVfxDirector.kt`)**: Automatically analyzes every scene's script line, headline, surroundings, SFX cue, and overlay to pick the ideal particles, visual FX, 3D parallax drift, and impact shake automatically (with 1-tap per-scene override in Stage 2).
4. **Timeline Scene Controls**: Move Up, Move Down, Split Scene, and Duplicate Scene right inside Stage 2 with automatic re-indexing.
5. **Retention Pacing Audit ("What, If and Why?" Check)**: Scores your timeline `0–100%` in Stage 3, flagging slow hooks (> 5.5s), static scenes (> 6.5s without overlays), and empty asset slots before you export.
6. **YouTube End-Screen Outro Card (Last 8s)**: Optional paper-collage outro aligned to YouTube Studio's clickable Watch Next boxes & circular channel subscribe ring.

---

## What's New in v9.3.0 (`versionCode = 19`) — Documentary, Research Paper & Science Studio
1. **Free Keyless Research Paper Finder (`ResearchPaperAndScienceClient.kt`)**: Search 250M+ peer-reviewed papers from **OpenAlex**, **arXiv**, and **PubMed** right inside Stage 2—1-tap **Highlight in Scene** (animated 2-column academic journal overlay + highlighter sweep + DOI/citation stamp) or **Paper → 3-Act WHAT/IF/WHY Script**.
2. **Offline PDF Research Paper Importer (`PdfPaperImporter.kt`)**: Uses Android's built-in `PdfRenderer` to import any `.pdf` research paper or declassified report from Downloads, flip pages, and drop crisp torn-paper cutouts straight into your scene.
3. **NASA Science & Space Media Archive**: Expanded NASA Image & Video Library triggers for science, quantum, climate, astronomy, telescope, and JWST queries alongside Wikimedia & Library of Congress.
4. **Live World Bank Data-to-Chart Fetcher**: Pull real 50-year datasets (GDP, Population, Life Expectancy, CO₂, Internet Users, Renewable Energy) for any country ISO code directly into Smotion's animated line or donut chart renderer.
5. **1-Tap Scientist & Historical Figure Bio Dossier**: Fetches verified portraits & credentials via Wikimedia REST API and renders a Vox/Lemmino lower-third dossier card.
6. **11 New Science & Documentary Overlays (`ScienceDocumentaryOverlaysRenderer.kt`)**: Research Paper Highlight, Animated Line Graph, Comparison Donut Chart, Scale Magnitude Ruler (`1 nm → 1 AU`), Microscope/Magnifier Loupe, Hypothesis Verdict Stamp (`CONFIRMED` / `DEBUNKED` / `PEER-REVIEWED` / `DECLASSIFIED`), Scientist Bio Dossier, Year/Century Scrubber, Anatomy Callout Pointers, Claim vs. Evidence Matrix, Archival Quote Waveform, plus full-screen **Lemmino / Johnny Harris Chapter Title Cards**.
7. **Fact-Check Citation Audit & YouTube Bibliography Exporter**: Stage 3 flags uncited statistical/scientific claims before export and generates a copy-pasteable `"SOURCES & RESEARCH PAPERS"` block synced with chapter titles.

---

## What's New in v9.4.0 (`versionCode = 20`) — Mythology, Ancient Lore & Dark History Studio
1. **Museum-Grade CC0 Ancient Art Finder (`MythologyArchiveAndLoreLibrary.kt`)**: Adds keyless **Art Institute of Chicago** (50,000+ CC0 works) and **Cleveland Museum of Art** (37,000+ CC0 works) alongside The Met Museum for classical statues, Greek vases, Egyptian reliefs, Hindu bronzes, and Renaissance myth art.
2. **9 Mythology & Ancient Lore Visualizers (`MythologyOverlaysAndVfxRenderer.kt`)**: Pantheon Family Tree, Deity/Monster Lore Codex, Unrolling Prophecy Scroll, Mythological Realms Map (Olympus → Tartarus / Yggdrasil / Duat), Relic & Beast VS Card, Ancient Odyssey Sea-Route Map, Constellation Star-Myth Sky, Ancient Script & Etymology Decode Banner, and Parallel Myths Across Cultures comparator.
3. **4 Mythology Particles & VFX (Auto-Triggered by `AutoVfxDirector`)**: Tartarus Ash & Underworld Fog, Divine Golden God-Rays, Rotating Sacred Rune / Mandala Halo, and Blood-Moon Eclipse.
4. **4 Offline Synthesized Mythology SFX (`AudioMixerTranscoder.kt`)**: Ancient War Horn, Sacred Temple Gong, Thunderbolt Crack, and Underworld Abyss Drone—generated directly in PCM with zero downloads.
5. **Offline 6-Pantheon Lore Encyclopedia & Myth vs. Science 3-Act Templates**: Greek, Norse, Hindu, Egyptian, Mesopotamian, and Japanese starter scripts and 1-tap scene lore presets right inside Stage 2.

---

## What's New in v9.9.0 (`versionCode = 25`) — Comic Book, Superhero & Manga Studio + Comic Page Generator
1. **On-Device Full 4-Panel Comic Book Page Generator (`ComicPageGenerator.kt`)**: 1-tap generates a crisp HD `1080×1520` vintage 4-panel comic book page PNG directly on your phone (with masthead banner, `#Issue` corner box, halftone margins, imported panel art or procedural Kirby Krackle action art, yellow narrator caption boxes, hand-inked speech bubbles, and climax `KRAKOOM!` starburst), saves to `Downloads/Smotion/`, attaches it to the active scene, and turns on Guided-View Camera Pan automatically.
2. **Guided-View 4-Panel Camera Pan**: ComiXology-style motion-comic camera that smoothly pans and zooms **Panel 1 → Panel 2 → Panel 3 → Panel 4** on any imported or generated comic/manga page.
3. **10 Comic & Manga Visualizers (`ComicAndMangaOverlaysRenderer.kt`)**: Comic Speech & Narrator Box, Comic Action Onomatopoeia (`BAM!`, `KRAKOOM!`, `ZAP!`, `THWIP!`, `SNIKT!`), Superhero 6-Axis Power-Scaling Radar Grid, Vintage Comic Issue Cover Frame, Multiverse What-If Branching Timeline, Comic Canon vs. Movie Split Board, Hero/Villain Alignment & Weakness Trading Card, Comic Reading-Order Arc Flowchart, 4-Panel Motion-Comic Grid, and Guided-View Panel Indicator.
4. **3 New Comic/Manga Particles & VFX (Auto-Triggered by `AutoVfxDirector`)**: Kirby Krackle Cosmic Energy particles, Diagonal Comic Ink Slash Wipe, and High-Contrast Manga Screentone Twist Freeze-Frame.
5. **4 Offline Synthesized Comic & Superhero SFX (`AudioMixerTranscoder.kt`)**: Comic Punch Impact, Laser/Repulsor Blast, Energy Power-Up Charge, and Comic Page-Flip Snap.
6. **4 Offline Comic & "What If?" 3-Act Script Templates**: *What If a Hero Turned Villain?*, *Power-Scale VS Breakdown*, *Comic Canon vs. Movie*, and *Multiverse Timeline Crisis*.

---

## What's New in Smotion v9.9.0 (`versionCode = 25`) — General Creator, Cinema Polish & Reliability Upgrade

1. **Clean Genre Studio Tabs in Stage 2 (`Core` | `Science & Docs` | `Mythology` | `Comics`)**: Keeps your phone screen uncluttered while putting every documentary, mythology, and comic book tool 1 tap away.
2. **20-Step Undo / Redo History (`↶` / `↷`)**: Instantly undo or redo scene edits, transitions, camera motion, pacing changes, and batch auto-fills from the TopAppBar in Stage 2.
3. **Global Cinema Color Grading (6 1-Tap LUTs)**: `Original`, `Teal & Orange Cinema`, `Noir High-Contrast`, `1970s Archival Warm`, `Cold Nordic Mystery`, and `Vibrant Comic Pop`.
4. **4 Viral Caption Styles + Vertical Position Slider**: Switch between `Vox Classic Bar`, `Hormozi Bold Pop`, `Minimal Documentary`, and `Comic Ink Box`, and slide captions anywhere vertically so they never block YouTube Shorts UI.
5. **6 Per-Scene Cut Transitions & 2.35:1 Anamorphic Letterbox Bars**: Choose `Paper Wipe`, `Crossfade`, `Dip to Black`, `Flash White`, `Whip-Pan Slide`, or `Hard Cut` per scene, plus optional cinema letterbox bars.
6. **Per-Scene Camera Motion Presets**: Choose `Zoom In (Dramatic)`, `Zoom Out (Reveal)`, `Pan Left → Right`, `Pan Right → Left`, or `Static Lock` per scene.
7. **Global Pacing / Speed Multiplier**: Re-time your entire timeline in 1 tap (`0.85× Shorts`, `1.0× Std`, `1.15× Doc`).
8. **1-Tap Batch Auto-Fill Empty Scenes**: Automatically fetches copyright-safe visuals from open archives for every empty scene in one batch.
9. **Export Quality Profiles**: Pick `Fast Draft (720p • 24fps • 4Mbps)` for instant previews, `YouTube HD (1080p • 30fps • 8Mbps)` for standard uploads, or `Master High (1080p • 30fps • 14Mbps)`.
10. **Independent Audio Mix Sliders**: Fine-tune Voiceover, BGM, and SFX volume independently (`0%–200%`) right in Stage 3.
11. **Saved Brand Kit Defaults & Shareable `.smotion.json` Backup**: Save your channel watermark, theme, color grade, caption style, audio gains, export profile, and letterbox so they auto-load on launch, plus export a portable `.smotion.json` backup to `Downloads/Smotion/`.
12. **Render File-Size / Duration Estimator + Keep-Screen-On Protection**: Displays estimated MP4 size and runtime before rendering, and locks `FLAG_KEEP_SCREEN_ON` automatically while rendering so Android never kills your export.
