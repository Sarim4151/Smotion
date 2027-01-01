package com.sarim.smotion.model

import android.net.Uri
import kotlinx.serialization.Serializable

@Serializable
data class LlmPlanPayload(
    val title: String = "What, If and Why?",
    val scenes: List<LlmScenePayload> = emptyList()
)

@Serializable
data class LlmScenePayload(
    val id: Int = 1,
    val line: String = "",
    val headline: String = "",
    val surroundings: String = "",
    val techniqueNote: String = "",
    val animation: String = "pop_in",
    val graphicOverlay: String = "none",
    val graphicCalloutText: String = "",
    val sourceCitation: String = "",
    val sfxCue: String = "auto",
    val boardSurface: String = "none",
    val boardLines: List<String> = emptyList(),
    val scienceDiagram: String = "none",
    val storyAct: String = "none",
    val showActBumper: Boolean = false,
    val particlePreset: String = "auto",
    val vfxPreset: String = "auto",
    val transitionType: String = "paper_wipe",
    val cameraMotion: String = "zoom_in",
    val chartDataSpec: String = "",
    val chapterTitle: String = "",
    val guidedComicPanelPan: Boolean = false,
    val assets: List<LlmAssetPayload> = emptyList()
)

@Serializable
data class LlmAssetPayload(
    val role: String = "main_subject",
    val promptToUser: String = "",
    val mediaHint: String = "image",
    val assetAnimation: String = "AUTO"
)

@Serializable
data class DirectorLesson(
    val id: Long = System.currentTimeMillis(),
    val ruleText: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class VaultAsset(
    val id: String,
    val label: String,
    val role: AssetRole,
    val uriString: String,
    val mediaKind: MediaKind,
    val tags: List<String>,
    val addedAtMs: Long = 0L
)

enum class AssetRole(val key: String, val label: String) {
    BACKGROUND("background", "Background / Surroundings"),
    MAIN_SUBJECT("main_subject", "Main Subject Cutout"),
    PROP_OVERLAY("prop_overlay", "Prop / Motion Overlay");

    companion object {
        fun fromKey(raw: String): AssetRole {
            val n = raw.trim().lowercase()
            return when {
                n.contains("back") || n.contains("env") || n.contains("bg") -> BACKGROUND
                n.contains("prop") || n.contains("overlay") || n.contains("gif") || n.contains("extra") -> PROP_OVERLAY
                else -> MAIN_SUBJECT
            }
        }
    }
}

enum class MediaKind(val label: String) {
    IMAGE("Image"),
    GIF("Animated GIF"),
    VIDEO_CLIP("Video Clip")
}

enum class MotionEnergyPreset(val key: String, val label: String, val scale: Float) {
    CALM_DOC("calm", "Calm Doc", 0.55f),
    BALANCED("balanced", "Balanced", 1.0f),
    PUNCHY("punchy", "Punchy", 1.65f);

    companion object {
        fun fromKey(raw: String?): MotionEnergyPreset =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: BALANCED
    }
}

enum class VoxGraphicOverlay(val key: String, val label: String) {
    NONE("none", "None"),
    STAT_COUNTER("stat_counter", "Rolling Stat Counter"),
    BAR_CHART("bar_chart", "Animated Bar Chart"),
    HIGHLIGHT_CIRCLE("highlight_circle", "Red-Pen Circle"),
    CALLOUT_ARROW("callout_arrow", "Callout Arrow"),
    NEWSPAPER_QUOTE("newspaper_quote", "Newspaper Clipping"),
    WORLD_MAP_ROUTE("world_map_route", "World Map & Route"),
    TIMELINE_ERAS("timeline_eras", "History / Era Timeline"),
    FORMULA_BLACKBOARD("formula_blackboard", "Science Formula Card"),
    HYPOTHESIS_SPLIT("hypothesis_split", "What If? vs Reality"),
    KINETIC_HIGHLIGHT("kinetic_highlight", "Kinetic Highlighter"),
    VS_SPLIT_SCREEN("vs_split_screen", "VS Split-Screen Battle"),
    COMIC_PANEL_PAN("comic_panel_pan", "Comic 3-Panel Zoom"),
    RED_STRING_BOARD("red_string_board", "Red-String Detective Board"),
    REDACTION_CENSOR("redaction_censor", "CIA Redaction Reveal"),
    GEO_FLIGHT_PATH("geo_flight_path", "Geo Flight-Path Zoom"),
    ACADEMIC_PAPER_HIGHLIGHT("academic_paper_highlight", "Research Paper Highlight"),
    DATA_LINE_CHART("data_line_chart", "Animated Line Graph"),
    DATA_DONUT_CHART("data_donut_chart", "Comparison Donut Chart"),
    SCALE_MAGNITUDE_RULER("scale_magnitude_ruler", "Scale Magnitude Ruler"),
    MAGNIFIER_LOUPE("magnifier_loupe", "Microscope / Magnifier Loupe"),
    VERDICT_STAMP_CARD("verdict_stamp_card", "Hypothesis Verdict Stamp"),
    TORN_PAPER_LOWER_THIRD("torn_paper_lower_third", "Torn Paper Title Strip"),
    TORN_PAPER_NOTE_STAMP("torn_paper_note_stamp", "Torn Sticky Note Callout"),
    SCIENTIST_BIO_DOSSIER("scientist_bio_dossier", "Scientist / Bio Dossier"),
    YEAR_SCRUBBER_RULER("year_scrubber_ruler", "Year / Century Scrubber"),
    ANATOMY_CALLOUT_POINTERS("anatomy_callout_pointers", "Anatomy Callout Pointers"),
    CLAIM_VS_EVIDENCE_MATRIX("claim_vs_evidence_matrix", "Claim vs Evidence Matrix"),
    ARCHIVAL_QUOTE_WAVEFORM("archival_quote_waveform", "Archival Quote Waveform"),
    MYTH_FAMILY_TREE("myth_family_tree", "Pantheon Family Tree"),
    DEITY_LORE_CODEX("deity_lore_codex", "Deity / Monster Codex"),
    PROPHECY_SCROLL_REVEAL("prophecy_scroll_reveal", "Prophecy Scroll Reveal"),
    MYTH_REALMS_MAP("myth_realms_map", "Mythological Realms Map"),
    MYTH_ARTIFACT_COMPARE("myth_artifact_compare", "Relic & Beast VS Card"),
    ANCIENT_ODYSSEY_MAP("ancient_odyssey_map", "Ancient Odyssey Sea Map"),
    MYTH_CONSTELLATION_SKY("myth_constellation_sky", "Constellation Star-Myth"),
    ANCIENT_SCRIPT_MORPH("ancient_script_morph", "Ancient Script Decode"),
    PARALLEL_MYTH_COMPARE("parallel_myth_compare", "Parallel Myths Across Cultures"),
    COMIC_SPEECH_BUBBLE("comic_speech_bubble", "Comic Speech & Narrator Box"),
    COMIC_SFX_ONOMATOPOEIA("comic_sfx_onomatopoeia", "Comic Action Pop (BAM/ZAP)"),
    SUPERHERO_POWER_GRID("superhero_power_grid", "Hero Power-Scale Radar Grid"),
    COMIC_ISSUE_COVER_CARD("comic_issue_cover_card", "Vintage Comic Issue Frame"),
    MULTIVERSE_BRANCH_MAP("multiverse_branch_map", "Multiverse What-If Branch"),
    COMIC_GUIDED_PANEL_PAN("comic_guided_panel_pan", "Guided-View Panel Indicator"),
    COMIC_VS_MOVIE_CARD("comic_vs_movie_card", "Comic Canon vs Movie Split"),
    HERO_ALIGNMENT_CARD("hero_alignment_card", "Hero/Villain Alignment Card"),
    COMIC_ARC_TIMELINE("comic_arc_timeline", "Comic Reading-Order Arc"),
    COMIC_PAGE_LAYOUT_PREVIEW("comic_page_layout_preview", "4-Panel Motion-Comic Grid"),
    CINEMA_DASH_BULLETS("cinema_dash_bullets", "Cinema Dash Bullets (— List)"),
    CINEMA_THEORY_CARDS("cinema_theory_cards", "Cinema 3-Card Theory Row"),
    YELLOW_HIGHLIGHTER_SWEEP("yellow_highlighter_sweep", "Vox Yellow Highlighter Sweep"),
    SOCIAL_POST_CARD("social_post_card", "Social Post Card (X / Reddit)"),
    CHAT_BUBBLE_THREAD("chat_bubble_thread", "Chat Bubble Thread (iMessage)"),
    DEVICE_MOCKUP_CURSOR("device_mockup_cursor", "3D Phone / Browser + Cursor Zoom"),
    TYPING_CODE_TERMINAL("typing_code_terminal", "Live Typing Code / AI Terminal"),
    FINANCE_CANDLESTICK_TICKER("finance_candlestick_ticker", "Finance Chart & Revenue Ticker"),
    BEFORE_AFTER_WIPE("before_after_wipe", "Before vs After Wipe Card"),
    AUDIO_SPECTRUM_PULSE("audio_spectrum_pulse", "Live Audio Spectrum Visualizer"),
    PNGTUBER_TALKING_AVATAR("pngtuber_talking_avatar", "PNGTuber Reactive Host Avatar"),
    WHITEBOARD_FLOWCHART("whiteboard_flowchart", "Whiteboard Step Flowchart"),
    EDITORIAL_MONTAGE_INTRO("editorial_montage_intro", "Asset Montage Intro (Khua Style)"),
    STEP_PROGRESS_HUD("step_progress_hud", "Step-by-Step Upgrade HUD");

    companion object {
        fun fromKey(raw: String): VoxGraphicOverlay {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: NONE
        }
    }
}

enum class EditorialIntroStyle(val key: String, val label: String, val subtitle: String) {
    KHUA_GALLERY("khua_gallery", "Khua Gallery", "Paper slash -> aperture slit -> spin portal -> museum wall -> parchment title"),
    APERTURE_FLASH("aperture_flash", "Aperture Flash", "Dark cinema slit match-cuts across your video assets + title slam"),
    MUSEUM_PARALLAX("museum_parallax", "Museum Wall", "2.5D floating ornate frames popping in over hero spotlight"),
    PORTAL_WHIP("portal_whip", "Spin Portal", "Spinning gold medallion portals cycling all video assets");

    companion object {
        fun fromKey(raw: String): EditorialIntroStyle {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: KHUA_GALLERY
        }
    }
}

enum class SceneSfxCue(val key: String, val label: String) {
    AUTO("auto", "Auto (AI Pick)"),
    PAPER_RIP("paper_rip", "Paper Rip"),
    CAMERA_SHUTTER("camera_shutter", "Camera Shutter"),
    TYPEWRITER_DING("typewriter_ding", "Typewriter Ding"),
    SCI_FI_PING("sci_fi_ping", "Science Ping"),
    CHALK_SCRATCH("chalk_scratch", "Chalk Scratch"),
    CHALK_WRITING_LOOP("chalk_writing_loop", "Chalk Writing"),
    MARKER_SQUEAK("marker_squeak", "Marker Squeak"),
    WHOOSH_FAST("whoosh_fast", "Fast Whoosh"),
    CLOCK_TICKING("clock_ticking", "Suspense Clock"),
    HEARTBEAT_TENSE("heartbeat_tense", "Tense Heartbeat"),
    PAGE_FLIP("page_flip", "Page Flip"),
    GLITCH_STATIC("glitch_static", "Glitch Static"),
    REVEAL_CHORD("reveal_chord", "Reveal Chord"),
    DRAMATIC_BOOM("dramatic_boom", "Documentary Boom"),
    ANCIENT_WAR_HORN("ancient_war_horn", "Ancient War Horn"),
    TEMPLE_GONG("temple_gong", "Sacred Temple Gong"),
    THUNDERBOLT_CRACK("thunderbolt_crack", "Thunderbolt Crack"),
    UNDERWORLD_DRONE("underworld_drone", "Underworld Abyss Drone"),
    COMIC_PUNCH_IMPACT("comic_punch_impact", "Comic Punch / POW Impact"),
    LASER_REPULSOR_BLAST("laser_repulsor_blast", "Laser / Repulsor Blast"),
    ENERGY_POWERUP_CHARGE("energy_powerup_charge", "Energy Power-Up Charge"),
    COMIC_PAGE_SNAP("comic_page_snap", "Comic Page-Flip Snap"),
    PAPER_TEAR_BOARD("paper_tear_board", "Board Paper Tear Reveal"),
    PAPER_POP_STICKER("paper_pop_sticker", "Paper Pop (Sticker/Item)"),
    PAPER_SLIDE_CARD("paper_slide_card", "Paper Slide / Brush"),
    PAPER_CRUMPLE_SNAP("paper_crumple_snap", "Paper Crumple / Crinkle"),
    PAPER_TAPE_ZIP("paper_tape_zip", "Masking Tape Rip"),
    PAPER_UNFOLD_MAP("paper_unfold_map", "Paper Unfold / Spread"),
    NONE("none", "Silent");

    companion object {
        fun fromKey(raw: String): SceneSfxCue {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: AUTO
        }
    }
}

enum class BoardSurface(val key: String, val label: String) {
    NONE("none", "No Board"),
    GREEN_BLACKBOARD("green_blackboard", "Green Blackboard"),
    LAB_WHITEBOARD("lab_whiteboard", "Lab Whiteboard"),
    BLUEPRINT_GRID("blueprint_grid", "Blueprint Grid"),
    ARCHIVAL_NOTEBOOK("archival_notebook", "Archival Notebook");

    companion object {
        fun fromKey(raw: String): BoardSurface {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: NONE
        }
    }
}

enum class ScienceDiagramType(val key: String, val label: String) {
    NONE("none", "No Diagram"),
    ORBIT_GRAVITY("orbit_gravity", "Orbit & Gravity"),
    ATOM_PARTICLES("atom_particles", "Atom & Particles"),
    DNA_HELIX("dna_helix", "DNA Double Helix"),
    WAVE_FREQUENCY("wave_frequency", "Wave Oscilloscope"),
    CAUSE_FLOWCHART("cause_flowchart", "Cause → Effect Flow"),
    FUNCTION_GRAPH_2D("function_graph_2d", "2D Function Graph"),
    EQUATION_MORPH("equation_morph", "Equation Morph (3b1b)"),
    VECTOR_FIELD("vector_field", "Physics Vector Field");

    companion object {
        fun fromKey(raw: String): ScienceDiagramType {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: NONE
        }
    }
}

enum class SceneParticlePreset(val key: String, val label: String) {
    AUTO("auto", "Auto (AI Director)"),
    NONE("none", "No Particles"),
    ARCHIVE_DUST("archive_dust", "Archive Dust Motes"),
    FIRE_EMBERS("fire_embers", "Fire Embers"),
    COMIC_SPEEDLINES("comic_speedlines", "Comic Speedlines"),
    SPACE_STARFIELD("space_starfield", "Space Starfield"),
    STORM_RAIN_LIGHTNING("storm_rain_lightning", "Storm Rain + Lightning"),
    FLYING_PAPER_DOCS("flying_paper_docs", "Flying Paper Docs"),
    SNOW_MIST("snow_mist", "Snow / Mist"),
    DIGITAL_DATA_RAIN("digital_data_rain", "Digital Data Rain"),
    GOLDEN_MYTHIC_MOTES("golden_mythic_motes", "Golden Mythic Motes"),
    FLOATING_CURRENCY("floating_currency", "Floating Currency"),
    TARTARUS_ASH_FOG("tartarus_ash_fog", "Tartarus Ash & Fog"),
    DIVINE_GOD_RAYS("divine_god_rays", "Divine Golden God-Rays"),
    KIRBY_KRACKLE_ENERGY("kirby_krackle_energy", "Kirby Krackle Cosmic Energy"),
    CHERRY_PETALS("cherry_petals", "Cherry Blossom Petals"),
    FIREFLIES_GLOW("fireflies_glow", "Glowing Fireflies + Mist");

    companion object {
        fun fromKey(raw: String): SceneParticlePreset {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: AUTO
        }
    }
}

enum class SceneVfxPreset(val key: String, val label: String) {
    AUTO("auto", "Auto (AI Director)"),
    NONE("none", "None"),
    FILM_BURN_LEAK("film_burn_leak", "Film Burn / Light Leak"),
    INK_BLEED_REVEAL("ink_bleed_reveal", "Ink-Bleed Reveal"),
    CRT_VHS_GLITCH("crt_vhs_glitch", "CRT / VHS Glitch"),
    IMPACT_CAMERA_SHAKE("impact_camera_shake", "Impact Camera Shake"),
    SPOTLIGHT_DIMMER("spotlight_dimmer", "Spotlight Dimmer"),
    RADAR_SONAR_SWEEP("radar_sonar_sweep", "Radar / Sonar Sweep"),
    COMIC_HALFTONE_DOTS("comic_halftone_dots", "Comic Halftone Dots"),
    BEFORE_AFTER_WIPE("before_after_wipe", "Before / After Wipe"),
    SACRED_RUNE_HALO("sacred_rune_halo", "Sacred Rune / Mandala Halo"),
    BLOOD_MOON_ECLIPSE("blood_moon_eclipse", "Blood-Moon Eclipse"),
    COMIC_INK_SLASH_WIPE("comic_ink_slash_wipe", "Comic Diagonal Ink Slash"),
    MANGA_SCREENTONE_FX("manga_screentone_fx", "Manga Screentone Twist FX"),
    VOLUMETRIC_GOD_RAYS("volumetric_god_rays", "Volumetric God Rays"),
    CINEMATIC_BLOOM_FINISH("cinematic_bloom_finish", "Cinematic Bloom + Grading");

    companion object {
        fun fromKey(raw: String): SceneVfxPreset {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: AUTO
        }
    }
}

enum class CinemaColorGrade(val key: String, val label: String) {
    ORIGINAL("original", "Original"),
    TEAL_ORANGE_CINEMA("teal_orange", "Teal & Orange Cinema"),
    NOIR_BW("noir_bw", "Noir High-Contrast"),
    WARM_1970S_ARCHIVAL("warm_1970s", "1970s Archival Warm"),
    COLD_NORDIC_MYSTERY("cold_nordic", "Cold Nordic Mystery"),
    VIBRANT_COMIC_POP("comic_pop", "Vibrant Comic Pop");
}

enum class CaptionStylePreset(val key: String, val label: String) {
    VOX_CLASSIC_BAR("vox_classic", "Vox Classic Bar"),
    HORMOZI_BOLD_POP("hormozi_pop", "Hormozi Bold Pop"),
    DOCUMENTARY_MINIMAL("doc_minimal", "Minimal Documentary"),
    COMIC_INK("comic_ink", "Comic Ink Box"),
    TORN_PAPER_ALPHABETS("torn_paper_alphabets", "Torn-Paper Alphabets");
}

enum class SceneTransitionType(val key: String, val label: String) {
    PAPER_WIPE("paper_wipe", "Torn Paper Rip Wipe"),
    TORN_PAPER_CENTER_RIP("torn_center_rip", "Torn Paper Center Rip"),
    TORN_PAPER_STRIPS("torn_strips", "Torn Paper Multi-Strip"),
    TORN_PAPER_CRUMPLE("torn_crumple", "Crumpled Paper Unfold"),
    TORN_PAPER_DIAGONAL_TEAR("torn_diagonal_tear", "Diagonal Paper Peel"),
    TORN_PAPER_VERTICAL_RIP("torn_vertical_rip", "Vertical Curtain Rip"),
    TORN_PAPER_COLLAGE_BURST("torn_collage_burst", "Scrapbook Collage Burst"),
    TORN_PAPER_QUAD_SHUTTER("torn_quad_shutter", "4-Corner Paper Rip"),
    TORN_PAPER_PAGE_PEEL("torn_page_peel", "Notebook Page Curl"),
    TORN_PAPER_ZIGZAG_SHRED("torn_zigzag_shred", "Shredded Paper Ribbons"),
    TORN_PAPER_BURNT_PARCHMENT("torn_burnt_parchment", "Scorched Paper Burn Tear"),
    TORN_PAPER_TAPE_UNPEEL("torn_tape_unpeel", "Masking Tape Rip-Off"),
    TORN_PAPER_PINHOLE_TEAR("torn_pinhole_tear", "Pinhole Poke-Through Tear"),
    CROSSFADE("crossfade", "Crossfade"),
    DIP_TO_BLACK("dip_to_black", "Dip to Black"),
    FLASH_WHITE("flash_white", "Flash White"),
    WHIP_PAN_SLIDE("whip_pan", "Whip-Pan Slide"),
    HARD_CUT("hard_cut", "Hard Cut"),
    LIQUID_INK_SPLASH("liquid_ink_splash", "Liquid Ink Splash"),
    BURNING_PAPER_EMBER("burning_paper_ember", "Burning Paper Ember"),
    PAPER_PORTAL_ZOOM("paper_portal_zoom", "Paper Portal Zoom-Through"),
    TORN_WINDOW_PEEK("torn_window_peek", "Torn Paper Window Peek"),
    SPIRAL_NOTEBOOK_CURL("spiral_notebook_curl", "Spiral Notebook Page Curl"),
    AE_LIGHT_LEAK_WIPE("ae_light_leak", "AE Anamorphic Light Leak"),
    AE_RADIAL_SPIN_BLUR("ae_radial_spin", "AE Radial Spin-Zoom Blur"),
    AE_PETAL_FOREGROUND_WIPE("ae_petal_wipe", "AE Light Sweep Wipe"),
    AE_WHIP_BLUR_PAN("ae_whip_blur", "AE Whip-Pan Motion Blur"),
    GLOWING_LASER_WIPE("glowing_laser_wipe", "Glowing Laser Split-Wipe"),
    BEFORE_AFTER_SPLIT_COMPARE("before_after_split_compare", "Before / After Split-Screen");

    companion object {
        fun fromKey(raw: String): SceneTransitionType {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n || it.name.equals(raw.trim(), ignoreCase = true) } ?: PAPER_WIPE
        }
    }
}

enum class CameraMotionPreset(val key: String, val label: String) {
    ZOOM_IN("zoom_in", "Zoom In (Dramatic)"),
    ZOOM_OUT("zoom_out", "Zoom Out (Reveal)"),
    PAN_LEFT_RIGHT("pan_lr", "Pan Left → Right"),
    PAN_RIGHT_LEFT("pan_rl", "Pan Right → Left"),
    STATIC_LOCK("static_lock", "Static Lock");

    companion object {
        fun fromKey(raw: String): CameraMotionPreset {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n || it.name.equals(raw.trim(), ignoreCase = true) } ?: ZOOM_IN
        }
    }
}

enum class EpisodeStylePreset(
    val key: String,
    val label: String,
    val theme: VoxTheme,
    val colorGrade: CinemaColorGrade,
    val captionStyle: CaptionStylePreset,
    val primaryTransition: SceneTransitionType,
    val secondaryTransition: SceneTransitionType,
    val defaultMotion: MotionPreset,
    val paperFoleyEnabled: Boolean
) {
    SCRAPBOOK_COLLAGE(
        key = "scrapbook_collage",
        label = "Scrapbook Collage",
        theme = VoxTheme.VOX_YELLOW,
        colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
        captionStyle = CaptionStylePreset.TORN_PAPER_ALPHABETS,
        primaryTransition = SceneTransitionType.TORN_PAPER_COLLAGE_BURST,
        secondaryTransition = SceneTransitionType.TORN_PAPER_TAPE_UNPEEL,
        defaultMotion = MotionPreset.TORN_PAPER_SLAP_DOWN,
        paperFoleyEnabled = true
    ),
    DARK_MYSTERY_DOSSIER(
        key = "dark_mystery_dossier",
        label = "Dark Mystery Dossier",
        theme = VoxTheme.EDITORIAL_DARK,
        colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.TORN_PAPER_CENTER_RIP,
        secondaryTransition = SceneTransitionType.TORN_PAPER_PINHOLE_TEAR,
        defaultMotion = MotionPreset.TORN_PAPER_REVEAL,
        paperFoleyEnabled = true
    ),
    SCIENCE_LAB_NOTEBOOK(
        key = "science_lab_notebook",
        label = "Science Lab Notebook",
        theme = VoxTheme.COBALT_ZINE,
        colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
        captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
        primaryTransition = SceneTransitionType.TORN_PAPER_PAGE_PEEL,
        secondaryTransition = SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR,
        defaultMotion = MotionPreset.TORN_PAPER_ACCORDION_FOLD,
        paperFoleyEnabled = true
    ),
    MYTHOLOGY_PARCHMENT(
        key = "mythology_parchment",
        label = "Mythology Parchment",
        theme = VoxTheme.MYTHOLOGY_GOLD,
        colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        primaryTransition = SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT,
        secondaryTransition = SceneTransitionType.TORN_PAPER_CRUMPLE,
        defaultMotion = MotionPreset.TORN_PAPER_FLIP_IN,
        paperFoleyEnabled = true
    ),
    COMIC_BOOK_POP(
        key = "comic_book_pop",
        label = "Comic Book Pop",
        theme = VoxTheme.NEWSPRINT_RED,
        colorGrade = CinemaColorGrade.VIBRANT_COMIC_POP,
        captionStyle = CaptionStylePreset.COMIC_INK,
        primaryTransition = SceneTransitionType.TORN_PAPER_STRIPS,
        secondaryTransition = SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED,
        defaultMotion = MotionPreset.TORN_PAPER_CUTOUT_JITTER,
        paperFoleyEnabled = true
    ),
    KURZGESAGT_COSMOS(
        key = "kurzgesagt_cosmos",
        label = "Kurzgesagt Cosmos",
        theme = VoxTheme.KURZGESAGT_COSMOS,
        colorGrade = CinemaColorGrade.ORIGINAL,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        primaryTransition = SceneTransitionType.CROSSFADE,
        secondaryTransition = SceneTransitionType.WHIP_PAN_SLIDE,
        defaultMotion = MotionPreset.POP_IN,
        paperFoleyEnabled = false
    ),
    LEMMINO_MYSTERY(
        key = "lemmino_mystery",
        label = "LEMMiNO Mystery",
        theme = VoxTheme.LEMMINO_DOSSIER,
        colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.DIP_TO_BLACK,
        secondaryTransition = SceneTransitionType.CROSSFADE,
        defaultMotion = MotionPreset.KEN_BURNS,
        paperFoleyEnabled = false
    ),
    EVIDENCE_BOARD(
        key = "evidence_board",
        label = "Evidence Board",
        theme = VoxTheme.EVIDENCE_BOARD,
        colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.TORN_PAPER_PINHOLE_TEAR,
        secondaryTransition = SceneTransitionType.WHIP_PAN_SLIDE,
        defaultMotion = MotionPreset.SLIDE_TAPE,
        paperFoleyEnabled = true
    ),
    MATH_MATRIX_3B1B(
        key = "math_matrix_3b1b",
        label = "3Blue1Brown Math",
        theme = VoxTheme.MATH_MATRIX_3B1B,
        colorGrade = CinemaColorGrade.ORIGINAL,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.CROSSFADE,
        secondaryTransition = SceneTransitionType.HARD_CUT,
        defaultMotion = MotionPreset.POP_IN,
        paperFoleyEnabled = false
    ),
    SWISS_GRID_STOMP(
        key = "swiss_grid_stomp",
        label = "Swiss Grid Stomp",
        theme = VoxTheme.SWISS_GRID_STOMP,
        colorGrade = CinemaColorGrade.ORIGINAL,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        primaryTransition = SceneTransitionType.WHIP_PAN_SLIDE,
        secondaryTransition = SceneTransitionType.HARD_CUT,
        defaultMotion = MotionPreset.POP_IN,
        paperFoleyEnabled = false
    ),
    INDUSTRIAL_GLITCH_HUD(
        key = "industrial_glitch_hud",
        label = "Industrial Glitch HUD",
        theme = VoxTheme.INDUSTRIAL_GLITCH_HUD,
        colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
        captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
        primaryTransition = SceneTransitionType.HARD_CUT,
        secondaryTransition = SceneTransitionType.WHIP_PAN_SLIDE,
        defaultMotion = MotionPreset.GRID_SHATTER_3D,
        paperFoleyEnabled = false
    ),
    STORYBOOK_PAPERCUT(
        key = "storybook_papercut",
        label = "Storybook Paper-Cut",
        theme = VoxTheme.STORYBOOK_PAPERCUT,
        colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
        captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
        primaryTransition = SceneTransitionType.TORN_PAPER_PAGE_PEEL,
        secondaryTransition = SceneTransitionType.CROSSFADE,
        defaultMotion = MotionPreset.POPUP_BOOK_FOLD,
        paperFoleyEnabled = true
    ),
    TOPO_SPOTLIGHT_MAP(
        key = "topo_spotlight_map",
        label = "Topographic Map",
        theme = VoxTheme.TOPO_SPOTLIGHT_MAP,
        colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.WHIP_PAN_SLIDE,
        secondaryTransition = SceneTransitionType.CROSSFADE,
        defaultMotion = MotionPreset.KEN_BURNS,
        paperFoleyEnabled = false
    ),
    STEP_UPGRADE_SHOWCASE(
        key = "step_upgrade_showcase",
        label = "Step-Upgrade Showcase",
        theme = VoxTheme.EDITORIAL_DARK,
        colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        primaryTransition = SceneTransitionType.GLOWING_LASER_WIPE,
        secondaryTransition = SceneTransitionType.GLOWING_LASER_WIPE,
        defaultMotion = MotionPreset.KEN_BURNS,
        paperFoleyEnabled = false
    )
}

enum class ExportQualityProfile(val label: String, val is720p: Boolean, val fps: Int, val bitrate: Int) {
    FAST_DRAFT_720P("Fast Draft (720p • 24fps)", true, 24, 4_000_000),
    YOUTUBE_STANDARD_1080P("YouTube HD (1080p • 30fps)", false, 30, 8_000_000),
    MASTER_HIGH_1080P("Master High (1080p • 14Mbps)", false, 30, 14_000_000);
}

enum class DirectorStudioTab(val label: String) {
    LAYERS("Layers"),
    INTRO("Intro"),
    BG_TEXT("BG Text"),
    EDITOR("Editor"),
    AI_FIX("AI Fix"),
    TIMELINE("Timeline"),
    VFX("VFX"),
    POLISH("Polish"),
    SCIENCE_DOCS("Research"),
    MYTHOLOGY("Mythology"),
    COMICS("Comics");
}

enum class StoryAct(val key: String, val label: String, val roman: String) {
    NONE("none", "No Act", ""),
    ACT_WHAT("act_what", "WHAT", "ACT I"),
    ACT_IF("act_if", "IF", "ACT II"),
    ACT_WHY("act_why", "WHY", "ACT III");

    companion object {
        fun fromKey(raw: String): StoryAct {
            val n = raw.trim().lowercase()
            return entries.firstOrNull { it.key == n } ?: NONE
        }
    }
}

data class BgmMoodTrack(
    val id: String,
    val title: String,
    val mood: String,
    val remoteUrl: String,
    val fileName: String,
    val isCached: Boolean = false
)

data class YouTubePackaging(
    val titles: List<String> = emptyList(),
    val thumbnailConcept: String = "",
    val chaptersText: String = ""
)

@Serializable
data class CaptionWord(
    val word: String,
    val startMs: Long,
    val endMs: Long
)

data class AssetRequirement(
    val assetId: String,
    val sceneId: Int,
    val role: AssetRole,
    val promptToUser: String,
    val mediaHint: String = "image / gif / clip",
    val importedUri: Uri? = null,
    val mediaKind: MediaKind = MediaKind.IMAGE,
    val useStickerCutout: Boolean = role != AssetRole.BACKGROUND,
    val removeLightBackground: Boolean = role != AssetRole.BACKGROUND,
    val skipped: Boolean = false,
    val fromVault: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val enterDelayMs: Long = -1L,
    val exitAtMs: Long = -1L,
    /** v12.2.0 Cutout edge style: "TORN_PAPER", "THIN_WHITE_DIECUT", or "CLEAN_ALPHA" */
    val cutoutEdgeStyle: String = "TORN_PAPER",
    /** v13.9.0 Per-asset animation choreography preset ("AUTO", "SLAP_DOWN", "PEEL_SLIDE", "ELASTIC_POP", "STAMP_SLAM", "CARD_FLIP", "PENDULUM_SWING", "FLOAT_BREATHE", "ORBIT_SWAY", "IMPACT_SHAKE") */
    val assetAnimation: String = "AUTO",
    /** v12.2.0 2-3 Frame Talking/Action Cutout Swap alternate pose URIs */
    val altFrameUris: List<String> = emptyList()
) {
    fun recommendedMediaKind(): MediaKind {
        val text = "${mediaHint} ${promptToUser}".lowercase()
        val gifHints = listOf("gif", "loop", "spark", "arrow", "lightning", "flame", "reaction", "pulse", "glow", "shockwave", "sticker", "animated")
        val videoHints = listOf("video", "clip", "footage", "timelapse", "flythrough", "crowd", "battle", "explosion", "ocean", "driving", "orbit", "moving", "rain", "fire", "space backdrop", "b-roll")
        return when {
            role == AssetRole.PROP_OVERLAY && gifHints.any { text.contains(it) } -> MediaKind.GIF
            videoHints.any { text.contains(it) } -> MediaKind.VIDEO_CLIP
            gifHints.any { text.contains(it) } -> MediaKind.GIF
            role == AssetRole.BACKGROUND -> MediaKind.VIDEO_CLIP
            role == AssetRole.PROP_OVERLAY -> MediaKind.GIF
            else -> MediaKind.IMAGE
        }
    }

    fun recommendedBadgeText(): String = when (recommendedMediaKind()) {
        MediaKind.VIDEO_CLIP -> "Recommended: VIDEO CLIP (MP4)"
        MediaKind.GIF -> "Recommended: ANIMATED GIF"
        MediaKind.IMAGE -> "Recommended: PHOTO / PNG PIC"
    }

    fun recommendedImportButtonText(): String = when (recommendedMediaKind()) {
        MediaKind.VIDEO_CLIP -> "Import Video Clip"
        MediaKind.GIF -> "Import Animated GIF"
        MediaKind.IMAGE -> "Import Photo / PNG"
    }

    val isResolved: Boolean
        get() = importedUri != null || skipped
}

@Serializable
data class CustomTextOverlay(
    val id: String = "txt_1",
    val text: String = "NEW LABEL",
    val x: Float = 0.5f,
    val y: Float = 0.30f,
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0.0f,
    /** TORN_PAPER, NEWSPRINT_TAG, YELLOW_HIGHLIGHT, TYPEWRITER_STAMP, CLEAN_OUTLINE */
    val style: String = "TORN_PAPER",
    val colorHex: Int = 0xFF14110D.toInt(),
    val appearDelayMs: Long = 0L
)

@Serializable
data class CustomAnnotationOverlay(
    val id: String = "ann_1",
    /** ARROW, CIRCLE, UNDERLINE, HIGHLIGHT_SWEEP */
    val kind: String = "ARROW",
    val startX: Float = 0.30f,
    val startY: Float = 0.38f,
    val endX: Float = 0.58f,
    val endY: Float = 0.54f,
    val colorHex: Int = 0xFFD32F2F.toInt(),
    val strokeScale: Float = 1.0f,
    val delayMs: Long = 220L
)

@Serializable
data class SceneStyleConfig(
    val backgroundDim: Float = 0.25f,
    val subjectScale: Float = 1.0f,
    val subjectOffsetX: Float = 0.0f,
    val subjectOffsetY: Float = 0.0f,
    val subjectRotationDeg: Float = 0.0f,
    val propScale: Float = 0.42f,
    val showHeadline: Boolean = true,
    val showCaptions: Boolean = true,
    val paperWipeTransition: Boolean = true,
    /** "AUTO" or a CollageMotionKit.Look name (DIORAMA, NEWSPRINT_POSTER, TITLE_CARD, RIBBON). */
    val collageLook: String = "AUTO",
    /** "AUTO" or a DynamicSceneTemplatesRenderer.SceneVisualTemplate name. */
    val visualTemplate: String = "AUTO",
    /** Custom background watermark word; blank = auto from headline; "NONE" = hide watermark. */
    val watermarkText: String = "",
    val showAtmosphere: Boolean = true,
    /** v13.3.0 Hide automatic fallback cartoon prop when no hero asset is assigned */
    val hideAutoProp: Boolean = false,
    val headlineScale: Float = 1.0f,
    val headlineOffsetY: Float = 0.0f,
    val captionScale: Float = 1.0f,
    val captionOffsetY: Float = 0.0f,
    /** v10.22 2-point keyframe motion for main subject */
    val useKeyframes: Boolean = false,
    val kfStartX: Float = 0.0f,
    val kfStartY: Float = 0.0f,
    val kfStartScale: Float = 1.0f,
    val kfStartRot: Float = 0.0f,
    val kfEndX: Float = 0.0f,
    val kfEndY: Float = 0.0f,
    val kfEndScale: Float = 1.16f,
    val kfEndRot: Float = 0.0f,
    /** v10.22 Editable Map Route spec ("England -> Roanoke Island") & Timeline spec ("1587: Founded | 1590: Empty | Today: Mystery") */
    val mapRouteSpec: String = "",
    val timelineSpec: String = "",
    /** v10.22 Comma-separated lowercase words emphasized in captions (crimson/gold pop + synced foley tick) */
    val emphasizedWords: String = "",
    /** v10.23 Animated Data Chart spec: e.g. "1587: 117 | 1588: 117 | 1590: 0" */
    val dataChartSpec: String = "",
    /** v10.25 Offline animated paper/ink/35mm film overlay pack */
    val offlineOverlayPack: String = "AUTO",
    /** v10.25 Offline historical/science/documentary vector emblem stamp */
    val offlineSymbolId: String = "AUTO",
    /** v12.1.0 Pure Cutout Stage (strips forced arch/gate/map/card backing) + 3D Layered Drop Shadow */
    val pureCutoutMode: Boolean = false,
    val shadow3dDepth: Float = 0.75f,
    /** v12.1.0 Stop-Motion Posterize Time FPS (0 = smooth, 8 / 10 / 12 = handmade stop-motion stutter + edge boil) */
    val stopMotionFps: Int = 0,
    /** v12.1.0 Vox Highlighter Sweep & Hand-Drawn Marker/Chalk Callouts */
    val highlightSweep: Boolean = false,
    val scribbleCallout: Boolean = false,
    /** v12.1.0 Depth-of-Field Rack Focus on background + Trim-Path Dashed Connector + Ransom-Note Headline + Halftone/Film Dust */
    val rackFocusDof: Boolean = false,
    val dashedConnector: Boolean = false,
    val ransomNoteHeadline: Boolean = false,
    val halftoneFilmFinish: Boolean = false,
    /** v12.2.0 2.5D Layered Paper Diorama Scenery: "NONE", "MOUNTAINS_FOREST", "CITY_SKYLINE", "OCEAN_WAVES", "CLOUDS_SUNBURST" */
    val paperDioramaPreset: String = "NONE",
    /** v12.2.0 Cutout Ambient Props: "NONE", "STEAM_WISPS", "SPARKLES", "MOTION_LINES" */
    val cutoutAmbientProp: String = "NONE",
    /** v12.2.0 Per-scene Auto-Foley SFX volume multiplier (0f = mute, 1f = normal, 1.5f = punchy) */
    val foleySfxGain: Float = 1.0f,
    /** v12.3.0 Viral & 2026 Motion FX Toggles */
    val textBehindSubject: Boolean = false,
    val magnifyingGlassLoupe: Boolean = false,
    val liquidGlassBento: Boolean = false,
    val rgbChromaticSplit: Boolean = false,
    val duochromeWash: Boolean = false,
    val echoFanOut: Boolean = false,
    val maskedWipeHeadline: Boolean = false,
    /** v12.4.0 Live Paper-Style Audio-Reactive Voice Waveform Bars */
    val voiceWaveformOverlay: Boolean = false,
    /** v12.5.0 Pure Paper-Style Motion FX (Comma + SaaSWAVE + Scrapbook) */
    val isometricPaperStack: Boolean = false,
    val hoverFloorShadow: Boolean = false,
    val quietMacroPause: Boolean = false,
    val paperUiCursorCard: Boolean = false,
    val paperShadowboxTunnel: Boolean = false,
    val stopMotionPaperCycle: Boolean = false,
    /** v12.7.0 Paper-Craft Book, Stamp & Detective FX (1-7) */
    val waxSealStamp: Boolean = false,
    val newspaperClippingPull: Boolean = false,
    val redactedTapeReveal: Boolean = false,
    val polaroidPinboardString: Boolean = false,
    val paperPlaneFlight: Boolean = false,
    /** v13.4.0 Cinematic AE Editorial Look: 3-plane bokeh depth, 2-color grading, glowing behind-text, smooth speed-ramp */
    val cinematicAeMode: Boolean = false,
    val aeForegroundBokeh: Boolean = false,
    val aeGlowingEditorialType: Boolean = false,
    val aeSubjectColorMatch: Boolean = false,
    /** v14.7.0 Comic Panel Order, Manga R->L, Visual Guides, Per-Panel SFX, Editable Speech Bubble & Shorts Retention */
    val comicMangaRightToLeft: Boolean = false,
    val comicPanelOrderCsv: String = "",
    val showComicPanelGuides: Boolean = false,
    val comicPanelSwitchSfx: Boolean = true,
    val comicAutoQuoteBubble: Boolean = true,
    val comicBubbleText: String = "",
    val comicBubbleNarratorLabel: String = "",
    val comicBubbleTailSide: String = "LEFT",
    val shortsSeamlessLoop: Boolean = false,
    val shortsClimaxTeaserHook: Boolean = false,
    /** v14.8.0 Touch-draggable & pinch-resizable comic speech bubble placement */
    val comicBubbleOffsetX: Float = 0.0f,
    val comicBubbleOffsetY: Float = 0.0f,
    val comicBubbleScale: Float = 1.0f
)

enum class FoleySoundProfile(val key: String, val label: String, val subtitle: String) {
    NO_POP_SOUNDS("no_pop_sounds", "No Pop Sounds", "Silences harsh tile/sticker pops; keeps booms, rips, whooshes & comic impacts"),
    CLEAN_CINEMATIC("clean_cinematic", "Clean Cinematic", "Only dramatic booms, whooshes, reveal chords & comic hits (no paper pops/crinkles)"),
    COMIC_ACTION_ONLY("comic_action_only", "Comic Action Only", "Comic punches, laser blasts, page snaps & booms — zero paper foley"),
    FULL_PAPER_FOLEY("full_paper_foley", "Full Paper Foley", "All tactile paper rips, crinkles & sticker pops enabled");

    companion object {
        fun fromKey(raw: String?): FoleySoundProfile =
            entries.firstOrNull {
                it.key.equals(raw?.trim(), ignoreCase = true) ||
                    it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: NO_POP_SOUNDS
    }
}

@Serializable
data class SavedPlaybookProfile(
    val id: String,
    val name: String,
    val directorModeKey: String,
    val foleyProfileKey: String = FoleySoundProfile.NO_POP_SOUNDS.key,
    val captionStyleKey: String = CaptionStylePreset.VOX_CLASSIC_BAR.key,
    val aspectFormatName: String = AspectFormat.VERTICAL_9_16.name,
    val enableAutoSfx: Boolean = true
)

@Serializable
data class CustomStylePreset(
    val id: String,
    val name: String,
    val style: SceneStyleConfig
)

data class SceneBeat(
    val id: Int,
    val line: String,
    val headline: String,
    val surroundings: String,
    val techniqueNote: String = "",
    val animation: MotionPreset,
    val graphicOverlay: VoxGraphicOverlay = VoxGraphicOverlay.NONE,
    val graphicCalloutText: String = "",
    val sourceCitation: String = "",
    val sfxCue: SceneSfxCue = SceneSfxCue.AUTO,
    val boardSurface: BoardSurface = BoardSurface.NONE,
    val boardLines: List<String> = emptyList(),
    val scienceDiagram: ScienceDiagramType = ScienceDiagramType.NONE,
    val storyAct: StoryAct = StoryAct.NONE,
    val showActBumper: Boolean = false,
    val startMs: Long,
    val endMs: Long,
    val words: List<CaptionWord>,
    val assets: List<AssetRequirement>,
    val style: SceneStyleConfig = SceneStyleConfig(),
    val approved: Boolean = false,
    val particlePreset: SceneParticlePreset = SceneParticlePreset.AUTO,
    val vfxPreset: SceneVfxPreset = SceneVfxPreset.AUTO,
    val enableParallax3D: Boolean = true,
    val enableImpactShake: Boolean = false,
    val chartDataSpec: String = "",
    val chapterTitle: String = "",
    val guidedComicPanelPan: Boolean = false,
    val transitionType: SceneTransitionType = SceneTransitionType.PAPER_WIPE,
    val cameraMotion: CameraMotionPreset = CameraMotionPreset.ZOOM_IN,
    val customTextOverlays: List<CustomTextOverlay> = emptyList(),
    val customAnnotations: List<CustomAnnotationOverlay> = emptyList()
)

enum class AssetAnimationStyle(val key: String, val label: String) {
    AUTO("AUTO", "Auto AI"),
    SLAP_DOWN("SLAP_DOWN", "Paper Slap"),
    PEEL_SLIDE("PEEL_SLIDE", "Peel Slide"),
    ELASTIC_POP("ELASTIC_POP", "Elastic Pop"),
    STAMP_SLAM("STAMP_SLAM", "Stamp Slam"),
    CARD_FLIP("CARD_FLIP", "3D Flip"),
    PENDULUM_SWING("PENDULUM_SWING", "Pendulum"),
    FLOAT_BREATHE("FLOAT_BREATHE", "Float Breathe"),
    ORBIT_SWAY("ORBIT_SWAY", "Orbit Sway"),
    IMPACT_SHAKE("IMPACT_SHAKE", "Impact Shake"),
    SPRING_DROP("SPRING_DROP", "Bouncy Drop"),
    TORN_UNROLL("TORN_UNROLL", "Paper Unroll"),
    ZOOM_WHIP("ZOOM_WHIP", "Whip Zoom"),
    TAPE_PEEL_CORNER("TAPE_PEEL_CORNER", "Corner Tape"),
    HEARTBEAT_PULSE("HEARTBEAT_PULSE", "Heartbeat"),
    SPIRAL_SPIN_IN("SPIRAL_SPIN_IN", "Spin-In");

    companion object {
        fun fromKey(raw: String): AssetAnimationStyle {
            val norm = raw.trim().uppercase()
            return entries.firstOrNull { it.key == norm } ?: AUTO
        }
    }
}

enum class MotionPreset(val key: String, val label: String) {
    POP_IN("pop_in", "Sticker Pop-In"),
    KEN_BURNS("ken_burns", "Ken Burns Zoom"),
    SLIDE_TAPE("slide_tape", "Tape Slide-In"),
    TILT_WIGGLE("tilt_wiggle", "Collage Wiggle"),
    PAPER_WIPE("paper_wipe", "Paper Wipe Cut"),
    COLLAGE_BURST("collage_burst", "Collage Burst"),
    TORN_PAPER_REVEAL("torn_paper_reveal", "Torn Paper Unfold"),
    TORN_PAPER_SLAP_DOWN("torn_paper_slap", "Collage Slap & Tape"),
    TORN_PAPER_ACCORDION_FOLD("torn_paper_accordion", "Accordion Paper Unfold"),
    TORN_PAPER_FLIP_IN("torn_paper_flip", "Stop-Motion Card Flip"),
    TORN_PAPER_CUTOUT_JITTER("torn_paper_jitter", "Hand-Cut Stop-Motion Boil"),
    PAPER_UNFOLD_3D("paper_unfold_3d", "3D Paper Unfold"),
    INK_BLEED_REVEAL("ink_bleed_reveal", "Ink-Bleed Reveal"),
    GRID_SHATTER_3D("grid_shatter_3d", "3D Grid Shatter"),
    ORIGAMI_DIAMOND_FOLD("origami_diamond_fold", "Origami Diamond Fold"),
    CRUMPLED_PAPER_UNFOLD("crumpled_paper_unfold", "Crumpled Paper Unfold"),
    KRAFT_ENVELOPE_REVEAL("kraft_envelope_reveal", "Kraft Envelope Reveal"),
    POPUP_BOOK_FOLD("popup_book_fold", "Pop-Up Book Accordion"),
    PULL_TAB_REVEAL("pull_tab_reveal", "Pull-Tab Paper Reveal");

    companion object {
        fun fromKey(raw: String): MotionPreset {
            val normalized = raw.trim().lowercase()
            return entries.firstOrNull { it.key == normalized } ?: POP_IN
        }
    }
}

enum class AspectFormat(val label: String, val width: Int, val height: Int) {
    VERTICAL_9_16("9:16 Shorts (1080×1920)", 1080, 1920),
    HORIZONTAL_16_9("16:9 YouTube (1920×1080)", 1920, 1080)
}

enum class VoxTheme(
    val label: String,
    val bgHex: Int,
    val paperGridHex: Int,
    val accentHex: Int,
    val inkHex: Int,
    val captionBgHex: Int
) {
    VOX_YELLOW(
        label = "Vox Classic Yellow",
        bgHex = 0xFFF4EFE4.toInt(),
        paperGridHex = 0xFFDCD4C2.toInt(),
        accentHex = 0xFFFFD400.toInt(),
        inkHex = 0xFF151515.toInt(),
        captionBgHex = 0xFF151515.toInt()
    ),
    EDITORIAL_DARK(
        label = "What, If & Why Slate",
        bgHex = 0xFF11161F.toInt(),
        paperGridHex = 0xFF222B3B.toInt(),
        accentHex = 0xFFFFC933.toInt(),
        inkHex = 0xFFF7F5EE.toInt(),
        captionBgHex = 0xFF0A0C10.toInt()
    ),
    NEWSPRINT_RED(
        label = "Newsprint Crimson",
        bgHex = 0xFFEFECE6.toInt(),
        paperGridHex = 0xFFD0CAC0.toInt(),
        accentHex = 0xFFE53935.toInt(),
        inkHex = 0xFF181818.toInt(),
        captionBgHex = 0xFF181818.toInt()
    ),
    COBALT_ZINE(
        label = "Science Blueprint",
        bgHex = 0xFF0B1F3A.toInt(),
        paperGridHex = 0xFF1A3A63.toInt(),
        accentHex = 0xFF38BDF8.toInt(),
        inkHex = 0xFFEFF6FF.toInt(),
        captionBgHex = 0xFF061121.toInt()
    ),
    MYTHOLOGY_GOLD(
        label = "Mythology Parchment",
        bgHex = 0xFF2B1D12.toInt(),
        paperGridHex = 0xFF4A3423.toInt(),
        accentHex = 0xFFF59E0B.toInt(),
        inkHex = 0xFFFEF3C7.toInt(),
        captionBgHex = 0xFF1A110A.toInt()
    ),
    COMIC_POP(
        label = "Comic Halftone Pop",
        bgHex = 0xFF1D4ED8.toInt(),
        paperGridHex = 0xFF1E3A8A.toInt(),
        accentHex = 0xFFFACC15.toInt(),
        inkHex = 0xFFFFFFFF.toInt(),
        captionBgHex = 0xFF111827.toInt()
    ),
    KURZGESAGT_COSMOS(
        label = "Kurzgesagt Cosmos",
        bgHex = 0xFF0E0B29.toInt(),
        paperGridHex = 0xFF231D54.toInt(),
        accentHex = 0xFF00E5FF.toInt(),
        inkHex = 0xFFFFFFFF.toInt(),
        captionBgHex = 0xFF070518.toInt()
    ),
    LEMMINO_DOSSIER(
        label = "LEMMiNO Mystery",
        bgHex = 0xFF090B0E.toInt(),
        paperGridHex = 0xFF1A1F28.toInt(),
        accentHex = 0xFFE11D48.toInt(),
        inkHex = 0xFFF1F5F9.toInt(),
        captionBgHex = 0xFF040507.toInt()
    ),
    EVIDENCE_BOARD(
        label = "Evidence Board",
        bgHex = 0xFF1C1613.toInt(),
        paperGridHex = 0xFF332822.toInt(),
        accentHex = 0xFFDC2626.toInt(),
        inkHex = 0xFFFAF5EE.toInt(),
        captionBgHex = 0xFF0E0B09.toInt()
    ),
    MATH_MATRIX_3B1B(
        label = "3Blue1Brown Math",
        bgHex = 0xFF0C1017.toInt(),
        paperGridHex = 0xFF1C2738.toInt(),
        accentHex = 0xFF58C4DD.toInt(),
        inkHex = 0xFFF8FAFC.toInt(),
        captionBgHex = 0xFF06080C.toInt()
    ),
    SWISS_GRID_STOMP(
        label = "Swiss Grid Stomp",
        bgHex = 0xFFF2F0EA.toInt(),
        paperGridHex = 0xFFD4CFC4.toInt(),
        accentHex = 0xFFFF4500.toInt(),
        inkHex = 0xFF111111.toInt(),
        captionBgHex = 0xFF111111.toInt()
    ),
    INDUSTRIAL_GLITCH_HUD(
        label = "Industrial Glitch HUD",
        bgHex = 0xFF0A0C0F.toInt(),
        paperGridHex = 0xFF1B2028.toInt(),
        accentHex = 0xFFFACC15.toInt(),
        inkHex = 0xFFF8FAFC.toInt(),
        captionBgHex = 0xFF050608.toInt()
    ),
    STORYBOOK_PAPERCUT(
        label = "Storybook Paper-Cut",
        bgHex = 0xFFF6ECDC.toInt(),
        paperGridHex = 0xFFE3D3B8.toInt(),
        accentHex = 0xFFE07A5F.toInt(),
        inkHex = 0xFF2B2D42.toInt(),
        captionBgHex = 0xFF2B2D42.toInt()
    ),
    TOPO_SPOTLIGHT_MAP(
        label = "Topographic Map",
        bgHex = 0xFF0D141C.toInt(),
        paperGridHex = 0xFF1E2D3D.toInt(),
        accentHex = 0xFFF59E0B.toInt(),
        inkHex = 0xFFF8FAFC.toInt(),
        captionBgHex = 0xFF070B10.toInt()
    );

    val isLight: Boolean
        get() = (((bgHex shr 16) and 0xFF) * 299 + ((bgHex shr 8) and 0xFF) * 587 + (bgHex and 0xFF) * 114) >= 145_000
}

enum class CreatorStylePreset(
    val label: String,
    val subtitle: String,
    val theme: VoxTheme,
    val posterize12Fps: Boolean,
    val filmGrain: Boolean
) {
    WHAT_IF_AND_WHY(
        label = "What, If & Why",
        subtitle = "Documentary slate + gold + 12fps collage + citations",
        theme = VoxTheme.EDITORIAL_DARK,
        posterize12Fps = true,
        filmGrain = true
    ),
    VOX_CLASSIC(
        label = "Vox Classic",
        subtitle = "Warm newsprint + yellow highlighter + paper rips",
        theme = VoxTheme.VOX_YELLOW,
        posterize12Fps = true,
        filmGrain = true
    ),
    INVESTIGATIVE_MAP(
        label = "Investigative Map",
        subtitle = "Dark topographic contours + golden spotlight + amber routes",
        theme = VoxTheme.TOPO_SPOTLIGHT_MAP,
        posterize12Fps = false,
        filmGrain = true
    ),
    SCIENCE_BLUEPRINT(
        label = "Science Blueprint",
        subtitle = "Lab grid + cyan schematics + formula cards",
        theme = VoxTheme.COBALT_ZINE,
        posterize12Fps = false,
        filmGrain = false
    ),
    DOCUMENTARY_NOIR(
        label = "Archival Noir",
        subtitle = "Crimson newsprint + archival grain + shutter SFX",
        theme = VoxTheme.NEWSPRINT_RED,
        posterize12Fps = true,
        filmGrain = true
    ),
    MYTH_AND_LEGEND(
        label = "Myths & Legends",
        subtitle = "Ancient parchment + golden embers + marble ruins",
        theme = VoxTheme.MYTHOLOGY_GOLD,
        posterize12Fps = true,
        filmGrain = true
    ),
    COMIC_SUPERHERO(
        label = "Superheroes & Comics",
        subtitle = "Ben-Day halftone dots + action lines + bold ink",
        theme = VoxTheme.COMIC_POP,
        posterize12Fps = true,
        filmGrain = false
    ),
    CINEMATIC_AE_EDITORIAL(
        label = "Cinematic AE Editorial",
        subtitle = "Smooth 30fps • 3-plane bokeh • glowing behind-text • light leaks",
        theme = VoxTheme.EDITORIAL_DARK,
        posterize12Fps = false,
        filmGrain = true
    ),
    KURZGESAGT_COSMOS(
        label = "Kurzgesagt Cosmos",
        subtitle = "Flat vector cosmos • glowing orbital rings • neon cyan & coral",
        theme = VoxTheme.KURZGESAGT_COSMOS,
        posterize12Fps = false,
        filmGrain = false
    ),
    LEMMINO_MYSTERY(
        label = "LEMMiNO Mystery",
        subtitle = "Obsidian dossier grid • crimson brackets • slow suspense",
        theme = VoxTheme.LEMMINO_DOSSIER,
        posterize12Fps = false,
        filmGrain = true
    ),
    EVIDENCE_BOARD(
        label = "Evidence Board",
        subtitle = "Dark corkboard • sweeping tungsten lamp • red-string pins",
        theme = VoxTheme.EVIDENCE_BOARD,
        posterize12Fps = true,
        filmGrain = true
    ),
    MATH_MATRIX_3B1B(
        label = "3Blue1Brown Math",
        subtitle = "Blackboard Cartesian grid • glowing teal axes • gold wave",
        theme = VoxTheme.MATH_MATRIX_3B1B,
        posterize12Fps = false,
        filmGrain = false
    ),
    SWISS_GRID_STOMP(
        label = "Swiss Grid Stomp",
        subtitle = "Exposed modular grid • International Orange slabs • kinetic type",
        theme = VoxTheme.SWISS_GRID_STOMP,
        posterize12Fps = false,
        filmGrain = false
    ),
    INDUSTRIAL_GLITCH_HUD(
        label = "Industrial Glitch HUD",
        subtitle = "Carbon telemetry frame • hazard yellow • CRT scanlines",
        theme = VoxTheme.INDUSTRIAL_GLITCH_HUD,
        posterize12Fps = false,
        filmGrain = true
    ),
    STORYBOOK_PAPERCUT(
        label = "Storybook Paper-Cut",
        subtitle = "Layered warm paper hills • soft depth shadows • drifting pollen",
        theme = VoxTheme.STORYBOOK_PAPERCUT,
        posterize12Fps = true,
        filmGrain = true
    )
}

/** v14.7.0 1-Tap Channel Profile Presets (switches Theme, Captions, Aspect, Guided-View & Paper/Comic mode together) */
enum class ChannelProfilePreset(
    val label: String,
    val theme: VoxTheme,
    val captionStyle: CaptionStylePreset,
    val aspectFormat: AspectFormat,
    val stylePreset: CreatorStylePreset,
    val isComic: Boolean,
    val isAe: Boolean
) {
    COMICZ_STORYTELLER(
        label = "Comic Storyteller",
        theme = VoxTheme.COMIC_POP,
        captionStyle = CaptionStylePreset.COMIC_INK,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.COMIC_SUPERHERO,
        isComic = true,
        isAe = false
    ),
    WHAT_IF_PAPER(
        label = "What If & Why (Paper)",
        theme = VoxTheme.VOX_YELLOW,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.WHAT_IF_AND_WHY,
        isComic = false,
        isAe = false
    ),
    ECHOES_MYTHOLOGY(
        label = "Mythology Dark",
        theme = VoxTheme.MYTHOLOGY_GOLD,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.MYTH_AND_LEGEND,
        isComic = false,
        isAe = true
    ),
    CLEAN_DOCUMENTARY(
        label = "16:9 Documentary",
        theme = VoxTheme.EDITORIAL_DARK,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        aspectFormat = AspectFormat.HORIZONTAL_16_9,
        stylePreset = CreatorStylePreset.CINEMATIC_AE_EDITORIAL,
        isComic = false,
        isAe = true
    ),
    KURZGESAGT_SCIENCE(
        label = "Kurzgesagt Science",
        theme = VoxTheme.KURZGESAGT_COSMOS,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.KURZGESAGT_COSMOS,
        isComic = false,
        isAe = false
    ),
    LEMMINO_MYSTERY_DOC(
        label = "LEMMiNO Mystery",
        theme = VoxTheme.LEMMINO_DOSSIER,
        captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
        aspectFormat = AspectFormat.HORIZONTAL_16_9,
        stylePreset = CreatorStylePreset.LEMMINO_MYSTERY,
        isComic = false,
        isAe = false
    ),
    SWISS_SHORTS_STOMP(
        label = "Swiss Grid Shorts",
        theme = VoxTheme.SWISS_GRID_STOMP,
        captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.SWISS_GRID_STOMP,
        isComic = false,
        isAe = false
    ),
    DARK_TECH_HUD(
        label = "Dark Tech HUD",
        theme = VoxTheme.INDUSTRIAL_GLITCH_HUD,
        captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
        aspectFormat = AspectFormat.VERTICAL_9_16,
        stylePreset = CreatorStylePreset.INDUSTRIAL_GLITCH_HUD,
        isComic = false,
        isAe = false
    )
}

enum class HostPuppetPersona(val key: String, val label: String) {
    NONE("none", "No Puppet"),
    DOCUMENTARY_HOST("doc_host", "Doc Narrator"),
    MYTH_SAGE("myth_sage", "Myth Sage"),
    COMIC_HERO("comic_hero", "Comic Hero"),
    DETECTIVE("detective", "Detective")
}

enum class WorkflowStage {
    PROJECTS,
    SETUP,
    SCENE_DIRECTOR,
    FINAL_EXPORT
}


data class FreeMediaCandidate(
    val id: String,
    val title: String,
    val sourceName: String,
    val licenseLabel: String,
    val downloadUrl: String
)

data class StyleBakeOffItem(
    val preset: CreatorStylePreset,
    val previewBitmap: android.graphics.Bitmap
)
