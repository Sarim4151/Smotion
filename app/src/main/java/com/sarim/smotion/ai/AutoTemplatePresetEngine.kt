package com.sarim.smotion.ai

import com.sarim.smotion.audio.LocalNeuralVoiceEngine
import com.sarim.smotion.model.CaptionStylePreset
import com.sarim.smotion.model.CinemaColorGrade
import com.sarim.smotion.model.VoxTheme

/**
 * v10.14 Script-Adaptive Documentary & Paper Motion Template Engine.
 * Automatically selects the best visual theme, color grade, caption style,
 * stop-motion cadence, and vocal emotion profile from the user's script.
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
            label = "Roanoke Mystery Editorial",
            badge = "Gold HUD • Parchment Maps • Torn-Paper Captions",
            theme = VoxTheme.EDITORIAL_DARK,
            colorGrade = CinemaColorGrade.COLD_NORDIC_MYSTERY,
            captionStyle = CaptionStylePreset.TORN_PAPER_ALPHABETS,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("roanoke", "vanished", "disappeared", "colony", "unsolved", "mystery", "lost", "ghost", "abandoned")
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
            label = "Investigative Cartography",
            badge = "Parchment Routes • Focus Rack",
            theme = VoxTheme.NEWSPRINT_RED,
            colorGrade = CinemaColorGrade.WARM_1970S_ARCHIVAL,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("map", "border", "empire", "ethiopia", "yemen", "turkey", "europe", "india", "route", "journey", "ocean", "island", "country", "voyage")
        ),
        DocumentaryTemplate(
            id = "science_blueprint",
            label = "Science Blueprint Lab",
            badge = "Cyan Grid • Diagrams • Equations",
            theme = VoxTheme.COBALT_ZINE,
            colorGrade = CinemaColorGrade.ORIGINAL,
            captionStyle = CaptionStylePreset.VOX_CLASSIC_BAR,
            posterize12Fps = false,
            filmGrain = false,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.ENTHUSIASTIC,
            keywords = listOf("physics", "quantum", "atom", "equation", "formula", "gravity", "relativity", "electron", "wave", "energy", "experiment", "laser")
        ),
        DocumentaryTemplate(
            id = "space_cosmos",
            label = "Cosmos & Black Hole",
            badge = "Teal Cinema • Orbits • Big Stats",
            theme = VoxTheme.EDITORIAL_DARK,
            colorGrade = CinemaColorGrade.TEAL_ORANGE_CINEMA,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = false,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.AUTO_ADAPTIVE,
            keywords = listOf("space", "universe", "black hole", "galaxy", "star", "planet", "sun", "moon", "nasa", "lightyear", "cosmos", "mars")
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
            keywords = listOf("century", "ancient", "king", "war", "1587", "1900", "historical", "archive", "empire", "civilization", "dynasty")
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
            label = "Cold Case & Investigation",
            badge = "Noir Contrast • Red String • Censor",
            theme = VoxTheme.NEWSPRINT_RED,
            colorGrade = CinemaColorGrade.NOIR_BW,
            captionStyle = CaptionStylePreset.DOCUMENTARY_MINIMAL,
            posterize12Fps = true,
            filmGrain = true,
            suggestedEmotion = LocalNeuralVoiceEngine.VoiceEmotionMode.SUSPENSE,
            keywords = listOf("crime", "murder", "detective", "suspect", "evidence", "fbi", "cia", "classified", "redacted", "heist", "conspiracy")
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
