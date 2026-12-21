package com.sarim.smotion.ai

import com.sarim.smotion.audio.LocalNeuralVoiceEngine
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.VoxTheme

/**
 * v16.1.1 Script-Adaptive Documentary & Explainer Style Template Engine.
 * Automatically selects the best visual theme (including all 8 native Explainer styles),
 * color grade, caption style, stop-motion cadence, and vocal emotion profile from the script.
 */
object AutoTemplatePresetEngine {

    data class DocumentaryTemplate(
        val id: String,
        val label: String,
        val badge: String,
        val theme: VoxTheme,
        val colorGrade: CinemaColorGrade,
        val captionStyle: CaptionStylePreset,
        val posterize12Fps: Boolean,
        val filmGrain: Boolean,
        val suggestedEmotion: LocalNeuralVoiceEngine.VoiceEmotionMode,
        val keywords: List<String>
    )

    val TEMPLATES: List<DocumentaryTemplate> = listOf(
        DocumentaryTemplate(
            id = "roanoke_editorial",
            label = "LEMMiNO Mystery Dossier",
            badge = "Obsidian Grid • Crimson Brackets • Suspense",
            theme = VoxTheme.LEMMINO_DOSSIER,
            colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.SUSPENSE,
            keywords = listOf(
                "roanoke", "vanished", "disappeared", "colony", "unsolved", "mystery",
                "lost", "ghost", "abandoned", "lemmino", "dossier", "missing", "expedition", "strange"
            )
        ),
        DocumentaryTemplate(
            id = "vox_newsprint",
            label = "Vox Newsprint Explainer",
            badge = "Newsprint • Highlighter • 12fps",
            theme = VoxTheme.VOX_YELLOW,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("why ", "how ", "explain", "newspaper", "report", "actually", "study", "coffee", "everyday")
        ),
        DocumentaryTemplate(
            id = "johnny_harris_map",
            label = "Topographic Spotlight Map",
            badge = "Contour Map • Golden Spotlight • Amber Routes",
            theme = VoxTheme.TOPO_SPOTLIGHT_MAP,
            colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf(
                "map", "border", "empire", "geopolitics", "strait", "shipping", "canal",
                "route", "journey", "ocean", "island", "country", "voyage", "territory", "continent", "oil"
            )
        ),
        DocumentaryTemplate(
            id = "math_neural_3b1b",
            label = "3Blue1Brown Math & AI Matrix",
            badge = "Cartesian Grid • Glowing Axes • Gold Wave",
            theme = VoxTheme.MATH_MATRIX_3B1B,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENTHUSIASTIC,
            keywords = listOf(
                "math", "matrix", "neural", "calculus", "vector", "algorithm", "transformer",
                "probability", "prime", "theorem", "geometry", "infinity", "equation", "formula",
                "fourier", "gradient", "graph", "dimension"
            )
        ),
        DocumentaryTemplate(
            id = "science_blueprint",
            label = "Science Blueprint Lab",
            badge = "Cyan Grid • Diagrams • Physics",
            theme = VoxTheme.COBALT_ZINE,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENTHUSIASTIC,
            keywords = listOf("physics", "quantum", "atom", "gravity", "relativity", "electron", "wave", "energy", "experiment", "laser", "frequency", "sound")
        ),
        DocumentaryTemplate(
            id = "space_cosmos",
            label = "Kurzgesagt Science Cosmos",
            badge = "Vector Cosmos • Orbital Rings • Neon Glow",
            theme = VoxTheme.KURZGESAGT_COSMOS,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENTHUSIASTIC,
            keywords = listOf(
                "space", "universe", "black hole", "galaxy", "star", "planet", "sun", "moon",
                "nasa", "lightyear", "cosmos", "mars", "wormhole", "supernova", "nebula",
                "orbit", "neutron", "radiation", "alien", "kurzgesagt"
            )
        ),
        DocumentaryTemplate(
            id = "industrial_tech_hud",
            label = "Industrial Glitch Tech HUD",
            badge = "Carbon HUD • Hazard Yellow • Scanlines",
            theme = VoxTheme.INDUSTRIAL_GLITCH_HUD,
            colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENERGETIC,
            keywords = listOf(
                "ai ", "chip", "silicon", "gpu", "cyber", "hack", "software", "code",
                "server", "robot", "startup", "nvidia", "processor", "drone", "missile",
                "radar", "glitch", "tech", "supercomputer", "semiconductor"
            )
        ),
        DocumentaryTemplate(
            id = "storybook_papercut",
            label = "Storybook Paper-Cut (TED-Ed)",
            badge = "Layered Hills • Warm Pastel • Storytelling",
            theme = VoxTheme.STORYBOOK_PAPERCUT,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf(
                "story", "fable", "riddle", "philosophy", "parable", "nature", "forest",
                "butterfly", "dandelion", "childhood", "poetry", "folklore", "lesson", "once upon"
            )
        ),
        DocumentaryTemplate(
            id = "swiss_grid_stomp",
            label = "Swiss Grid Viral Stomp",
            badge = "Modular Grid • Orange Slabs • Bold Pop",
            theme = VoxTheme.SWISS_GRID_STOMP,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENERGETIC,
            keywords = listOf(
                "design", "typography", "brand", "minimal", "architecture", "rules",
                "ranked", " vs ", "tier list", "top 5", "top 10", "breakdown", "stomp"
            )
        ),
        DocumentaryTemplate(
            id = "history_archive",
            label = "Archival History Dossier",
            badge = "1970s Warm • Polaroids • Timelines",
            theme = VoxTheme.VOX_YELLOW,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("century", "ancient", "king", "war", "1587", "1900", "historical", "archive", "civilization", "dynasty")
        ),
        DocumentaryTemplate(
            id = "psychology_mind",
            label = "Psychology & Paradox",
            badge = "Theory Cards • Dash Bullets",
            theme = VoxTheme.EDITORIAL_DARK,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("brain", "mind", "psychology", "illusion", "paradox", "memory", "dream", "sleep", "bias", "human", "conscious")
        ),
        DocumentaryTemplate(
            id = "mythology_lore",
            label = "Mythology & Ancient Lore",
            badge = "Gold Parchment • Prophecy Scrolls",
            theme = VoxTheme.MYTHOLOGY_GOLD,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.SUSPENSE,
            keywords = listOf("god", "zeus", "odin", "thor", "shiva", "krishna", "ram", "myth", "legend", "prophecy", "temple", "titan", "olympus")
        ),
        DocumentaryTemplate(
            id = "comic_panel_pop",
            label = "Comic Storyteller (No Paper)",
            badge = "Motion-Comic Panels • Bold Ink Pop",
            theme = VoxTheme.COMIC_POP,
            colorGrade = CinemaColorGrade.VIBRANT_COMIC_POP,
            captionStyle = CaptionStylePreset.COMIC_INK,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENERGETIC,
            keywords = listOf(
                "comic", "comics", "marvel", "dc", "batman", "spider", "spiderman", "spider-man",
                "superman", "invincible", "doom", "avengers", "fantastic four", "x-men", "joker",
                "wolverine", "deadpool", "venom", "iron man", "captain america", "justice league",
                "anime", "manga", "superhero", "hero", "villain", "issue", "panel"
            )
        ),
        DocumentaryTemplate(
            id = "crime_red_string",
            label = "Evidence Board & Cold Case",
            badge = "Corkboard • Tungsten Lamp • Red Strings",
            theme = VoxTheme.EVIDENCE_BOARD,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.SUSPENSE,
            keywords = listOf(
                "crime", "murder", "detective", "suspect", "evidence", "fbi", "cia",
                "classified", "redacted", "heist", "conspiracy", "investigation", "fraud", "scandal", "cartel"
            )
        ),
        DocumentaryTemplate(
            id = "economics_data",
            label = "Economics & Data Desk",
            badge = "Clean Charts • Big Stats • Static",
            theme = VoxTheme.VOX_YELLOW,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.STUDIO_NEUTRAL,
            keywords = listOf("money", "economy", "billion", "million", "market", "gdp", "inflation", "bank", "price", "percent", "trade")
        ),
        DocumentaryTemplate(
            id = "biology_atlas",
            label = "Biology & Micro Atlas",
            badge = "DNA Helix • Anatomy • Lab Grid",
            theme = VoxTheme.COBALT_ZINE,
            colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENTHUSIASTIC,
            keywords = listOf("dna", "cell", "virus", "bacteria", "heart", "blood", "evolution", "species", "body", "organ", "gene")
        ),
        DocumentaryTemplate(
            id = "timeline_chronicle",
            label = "Timeline Chronicle",
            badge = "Gold Milestones • Year Scrubber",
            theme = VoxTheme.EDITORIAL_DARK,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("timeline", "decade", "year", "before", "after", "first", "finally", "1947", "1969", "2020")
        ),
        DocumentaryTemplate(
            id = "viral_short_hook",
            label = "Viral 9:16 Hook",
            badge = "Bold Pop • 12fps • High Energy",
            theme = VoxTheme.EDITORIAL_DARK,
            colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
            captionStyle = CaptionStylePreset.HORMOZI_BOLD_POP,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("what if", "wait", "stop", "crazy", "secret", "nobody", "three", "3 reasons")
        )
    )

    fun detectBestTemplate(scriptText: String, isShorts: Boolean): DocumentaryTemplate {
        val lower = scriptText.lowercase()
        var best = if (isShorts) TEMPLATES.first { it.id == "viral_short_hook" } else TEMPLATES.first()
        var bestScore = 0
        for (tpl in TEMPLATES) {
            var score = tpl.keywords.count { kw -> lower.contains(kw) } * 2
            if (isShorts && tpl.id == "viral_short_hook") score += 1
            if (!isShorts && tpl.id == "roanoke_editorial") score += 1
            if (score > bestScore) {
                bestScore = score
                best = tpl
            }
        }
        return best
    }
}
