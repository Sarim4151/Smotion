package com.sarim.smotion

import com.sarim.smotion.render.MotionGraphicsFxEngine

import com.sarim.smotion.audio.LocalNeuralVoiceEngine
import com.sarim.smotion.audio.OfflineNarratorDraft
import com.sarim.smotion.audio.PhononNativeBridge
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.AssetRequirement
import com.sarim.smotion.model.VaultAsset
import com.sarim.smotion.model.CaptionWord
import com.sarim.smotion.model.SceneBeat
import com.sarim.smotion.render.VoxVideoRenderer
import com.sarim.smotion.ai.AutoTemplatePresetEngine
import com.sarim.smotion.model.EpisodeStylePreset
import com.sarim.smotion.model.VoxTheme
import com.sarim.smotion.model.MediaKind
import com.sarim.smotion.model.MotionPreset
import com.sarim.smotion.model.SceneTransitionType
import com.sarim.smotion.model.VoxGraphicOverlay
import com.sarim.smotion.render.CinemaEditorialKit
import com.sarim.smotion.render.OfflineGeoMapRenderer
import com.sarim.smotion.render.TornPaperMotionRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmotionUniversalLogicTest {

    @Test
    fun calendarYearVsQuantityDetection() {
        assertTrue(CinemaEditorialKit.isLikelyCalendarYear(1587L, "1,587", "IN 1587, GOVERNOR JOHN WHITE"))
        assertTrue(CinemaEditorialKit.isLikelyCalendarYear(1969L, "1969", "APOLLO 11 LANDING"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(1587L, "$1,587", "COST"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(1500L, "1,500 people", "SETTLERS"))
        assertFalse(CinemaEditorialKit.isLikelyCalendarYear(115L, "115", "SETTLERS"))
    }

    @Test
    fun wordBoundaryTrimmingNeverSlicesMidWord() {
        assertEquals("IN 1587, GOVERNOR JOHN", CinemaEditorialKit.trimToWordBoundary("IN 1587, GOVERNOR JOHN WHITE", 26))
        assertEquals("SHORT", CinemaEditorialKit.trimToWordBoundary("SHORT", 26))
    }

    @Test
    fun ttsNormalizesAllCapsWordsButPreservesAcronyms() {
        assertEquals("Carved into a post: Croatoan.", OfflineNarratorDraft.normalizeForSpeech("Carved into a post: CROATOAN."))
        assertEquals("NASA and DARPA studied it.", OfflineNarratorDraft.normalizeForSpeech("NASA and DARPA studied it."))
    }

    @Test
    fun mapRouteDetectsTwoDistinctPlacesAndIgnoresGenericOcean() {
        assertEquals("England -> Roanoke", OfflineGeoMapRenderer.detectRouteBetweenPlaces("He sailed from England to Roanoke Island."))
        assertNull(OfflineGeoMapRenderer.detectNamedPlace("Supplies ran low across the ocean."))
    }

    @Test
    fun youtubeUploadPackContainsAllCreatorSections() {
        val pack = com.sarim.smotion.storage.YouTubeExportHelper.buildYouTubeUploadPack(
            projectTitle = "The 1587 Mystery of Roanoke",
            channelName = "What, If and Why?",
            scriptText = "What really happened to 115 settlers on Roanoke Island?",
            scenes = emptyList()
        )
        assertTrue(pack.contains("=== TITLE ==="))
        assertTrue(pack.contains("=== DESCRIPTION ==="))
        assertTrue(pack.contains("=== PINNED COMMENT ==="))
        assertTrue(pack.contains("=== YOUTUBE TAGS ==="))
    }

    @Test
    fun tornPaperTransitionsAndStopMotionEaseWorkCorrectly() {
        assertEquals(SceneTransitionType.TORN_PAPER_CENTER_RIP, SceneTransitionType.fromKey("torn_center_rip"))
        assertEquals(SceneTransitionType.TORN_PAPER_STRIPS, SceneTransitionType.fromKey("torn_strips"))
        assertEquals(SceneTransitionType.TORN_PAPER_CRUMPLE, SceneTransitionType.fromKey("torn_crumple"))
        assertEquals(SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR, SceneTransitionType.fromKey("torn_diagonal_tear"))
        assertEquals(MotionPreset.TORN_PAPER_REVEAL, MotionPreset.fromKey("torn_paper_reveal"))

        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.PAPER_WIPE))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_CENTER_RIP))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_STRIPS))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_CRUMPLE))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_DIAGONAL_TEAR))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_VERTICAL_RIP))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_COLLAGE_BURST))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_QUAD_SHUTTER))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_PAGE_PEEL))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_ZIGZAG_SHRED))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_BURNT_PARCHMENT))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_TAPE_UNPEEL))
        assertTrue(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.TORN_PAPER_PINHOLE_TEAR))
        assertFalse(TornPaperMotionRenderer.isTornTransition(SceneTransitionType.CROSSFADE))
        assertEquals(MotionPreset.TORN_PAPER_SLAP_DOWN, MotionPreset.fromKey("torn_paper_slap"))
        assertEquals(MotionPreset.TORN_PAPER_ACCORDION_FOLD, MotionPreset.fromKey("torn_paper_accordion"))
        assertEquals(MotionPreset.TORN_PAPER_FLIP_IN, MotionPreset.fromKey("torn_paper_flip"))
        assertEquals(MotionPreset.TORN_PAPER_CUTOUT_JITTER, MotionPreset.fromKey("torn_paper_jitter"))
        assertTrue(TornPaperMotionRenderer.isTornOverlay(VoxGraphicOverlay.TORN_PAPER_LOWER_THIRD))
        assertTrue(TornPaperMotionRenderer.isTornOverlay(VoxGraphicOverlay.TORN_PAPER_NOTE_STAMP))
        assertFalse(TornPaperMotionRenderer.isTornOverlay(VoxGraphicOverlay.NONE))

        assertEquals(0f, TornPaperMotionRenderer.stopMotionEase(0f), 0.001f)
        assertEquals(1f, TornPaperMotionRenderer.stopMotionEase(1f), 0.001f)
        assertTrue(TornPaperMotionRenderer.stopMotionEase(0.5f) in 0.5f..1.0f)

        // v10.36 Word-synced highlighter & EpisodeStylePreset checks
        assertTrue(TornPaperMotionRenderer.isHighlightWorthyWord("1587"))
        assertTrue(TornPaperMotionRenderer.isHighlightWorthyWord("vanished"))
        assertFalse(TornPaperMotionRenderer.isHighlightWorthyWord("the"))
        assertEquals(14, EpisodeStylePreset.entries.size)
        EpisodeStylePreset.entries.filter { it.paperFoleyEnabled }.forEach { preset ->
            assertTrue(TornPaperMotionRenderer.isTornTransition(preset.primaryTransition))
        }
    }

    @Test
    fun phononTtsCatalogAndBridgeConstantsAreJvmSafe() {
        val phononPack = LocalNeuralVoiceEngine.CATALOG.firstOrNull { it.id == "phonon_31m_en" }
        assertNotNull(phononPack)
        assertEquals(LocalNeuralVoiceEngine.EngineArch.PHONON_CPU, phononPack!!.arch)
        assertEquals(4, phononPack.phononFiles.size)
        assertTrue(phononPack.phononFiles.contains("model.q8.gguf"))
        assertTrue(phononPack.phononFiles.contains("default-voice.safetensors"))
        assertEquals(24_000, PhononNativeBridge.SAMPLE_RATE)

        val phononHi = LocalNeuralVoiceEngine.CATALOG.firstOrNull { it.id == "phonon_40m_hi" }
        assertNotNull(phononHi)
        assertEquals(LocalNeuralVoiceEngine.EngineArch.PHONON_CPU, phononHi!!.arch)
        assertTrue(phononHi.isHindi)
        assertTrue(phononHi.requiresHfToken)
        assertEquals(4, phononHi.phononFiles.size)
    }

    @Test
    fun longVideoAutoSegmentsIntoContiguousTwoMinuteParts() {
        val shortSegs = com.sarim.smotion.render.VoxVideoRenderer.computeVideoSegments(90_000L, 30)
        assertEquals(1, shortSegs.size)
        assertEquals(0, shortSegs[0].startFrame)
        assertEquals(2700, shortSegs[0].endFrame)

        val eightMinSegs = com.sarim.smotion.render.VoxVideoRenderer.computeVideoSegments(480_000L, 30)
        assertEquals(4, eightMinSegs.size)
        assertEquals(0, eightMinSegs.first().startFrame)
        assertEquals(14_400, eightMinSegs.last().endFrame)
        for (i in 0 until eightMinSegs.lastIndex) {
            assertEquals(eightMinSegs[i].endFrame, eightMinSegs[i + 1].startFrame)
            assertEquals(3600, eightMinSegs[i].frameCount)
        }
    }

    @Test
    fun tornPaperArtStudioParsesBlueprintAndFallbackCleanly() {
        val defaultPrompt = com.sarim.smotion.media.TornPaperArtStudio.buildDefaultTornPaperPrompt("D.B. Cooper over Washington")
        assertTrue(defaultPrompt.contains("torn-paper", ignoreCase = true))

        val fallbackBp = com.sarim.smotion.media.TornPaperArtStudio.parseCollageBlueprint(null, "D.B. Cooper Boeing 727 storm jump")
        assertTrue(fallbackBp.layers.size >= 3)
        assertTrue(fallbackBp.skyHex.startsWith("#"))

        val jsonBp = com.sarim.smotion.media.TornPaperArtStudio.parseCollageBlueprint(
            """{"skyHex":"#102030","paperHex":"#F5EEDB","accentHex":"#D94E34","stampTitle":"COOPER 1971","subLabel":"FLIGHT 305","layers":[{"shape":"plane","x":0.5,"y":0.3,"w":0.5,"h":0.25,"hex":"#334455","rot":-5},{"shape":"forest","x":0.5,"y":0.8,"w":0.9,"h":0.3,"hex":"#1A3322","rot":0}]}""",
            "fallback"
        )
        assertEquals("COOPER 1971", jsonBp.stampTitle)
        assertEquals(2, jsonBp.layers.size)
        assertEquals("plane", jsonBp.layers[0].shape)
    }

    @Test
    fun renamedVaultAssetMatchesScriptPromptCleanly() {
        val vault = listOf(
            com.sarim.smotion.model.VaultAsset(
                id = "v1",
                label = "D.B. Cooper Sketch",
                role = AssetRole.MAIN_SUBJECT,
                uriString = "file:///tmp/cooper.png",
                mediaKind = MediaKind.IMAGE,
                tags = listOf("cooper", "sketch"),
                addedAtMs = 0L
            ),
            com.sarim.smotion.model.VaultAsset(
                id = "v2",
                label = "Parachute",
                role = AssetRole.MAIN_SUBJECT,
                uriString = "file:///tmp/chute.png",
                mediaKind = MediaKind.IMAGE,
                tags = listOf("parachute"),
                addedAtMs = 0L
            )
        )
        val m1 = com.sarim.smotion.storage.AssetVaultStore.findBestMatch(vault, AssetRole.MAIN_SUBJECT, "FBI sketch of D.B. Cooper in sunglasses")
        assertEquals("v1", m1?.id)
        val m2 = com.sarim.smotion.storage.AssetVaultStore.findBestMatch(vault, AssetRole.MAIN_SUBJECT, "He strapped on the parachute and jumped")
        assertEquals("v2", m2?.id)
    }

    @Test
    fun voiceoverAlignerProgressivePauseSnappingAndLongSceneSplit() {
        val pauses = listOf(
            com.sarim.smotion.audio.VoiceoverAligner.SpeechPause(centerMs = 4200L, durationMs = 700L),
            com.sarim.smotion.audio.VoiceoverAligner.SpeechPause(centerMs = 8600L, durationMs = 800L)
        )
        val bounds = com.sarim.smotion.audio.VoiceoverAligner.computeProgressivePauseBoundaries(
            weights = listOf(30.0, 30.0, 30.0),
            pauses = pauses,
            startAnchorMs = 200L,
            endAnchorMs = 12800L,
            totalDurationMs = 13500L
        )
        assertEquals(4, bounds.size)
        assertEquals(0L, bounds.first())
        assertEquals(4200L, bounds[1])
        assertEquals(8600L, bounds[2])
        assertEquals(13500L, bounds.last())

        val longScene = com.sarim.smotion.model.LlmScenePayload(
            id = 1,
            line = "Decades later citizen scientists examined that tie under an electron microscope and discovered over one hundred thousand particles. That single clue narrowed the mystery down to someone who worked inside aviation.",
            headline = "THE TIE CLUE",
            surroundings = "forensic lab"
        )
        val split = com.sarim.smotion.audio.VoiceoverAligner.splitOversizedPlanScenes(listOf(longScene))
        assertEquals(2, split.size)
        assertTrue(split[0].line.contains("microscope"))
        assertTrue(split[1].line.contains("aviation"))
    }

    @Test
    fun staticIdentifierDetectionStopsFlightAndModelCountups() {
        assertTrue(CinemaEditorialKit.isStaticIdentifierOrDate(305L, "305", "FLIGHT 305"))
        assertTrue(CinemaEditorialKit.isStaticIdentifierOrDate(727L, "727", "BOEING 727"))
        assertTrue(CinemaEditorialKit.isStaticIdentifierOrDate(24L, "24", "ON NOVEMBER 24, 1971"))
        assertFalse(CinemaEditorialKit.isStaticIdentifierOrDate(200_000L, "$200,000", "RANSOM CASH"))
        assertFalse(CinemaEditorialKit.isStaticIdentifierOrDate(800L, "800+", "SUSPECTS INVESTIGATED"))
    }

    @Test
    fun shortsClipperSlicesScenesAndOffsetsAudioCleanly() {
        val scenes = listOf(
            SceneBeat(
                id = 1,
                line = "Intro line",
                headline = "INTRO",
                surroundings = "desk",
                animation = MotionPreset.KEN_BURNS,
                startMs = 0L,
                endMs = 5000L,
                words = emptyList(),
                assets = emptyList()
            ),
            SceneBeat(
                id = 2,
                line = "Hook beat",
                headline = "HOOK",
                surroundings = "plane",
                animation = MotionPreset.KEN_BURNS,
                startMs = 5000L,
                endMs = 11000L,
                words = listOf(CaptionWord("Hook", 5200L, 5800L), CaptionWord("beat", 5900L, 6400L)),
                assets = emptyList()
            ),
            SceneBeat(
                id = 3,
                line = "Twist beat",
                headline = "TWIST",
                surroundings = "forest",
                animation = MotionPreset.KEN_BURNS,
                startMs = 11000L,
                endMs = 18500L,
                words = listOf(CaptionWord("Twist", 11200L, 11900L)),
                assets = emptyList()
            )
        )
        val slice = VoxVideoRenderer.sliceScenesForShort(scenes, startIdx = 1, endIdx = 2)
        assertEquals(2, slice.scenes.size)
        assertEquals(5000L, slice.audioOffsetMs)
        assertEquals(13500L, slice.durationMs)
        assertEquals(1, slice.scenes[0].id)
        assertEquals(0L, slice.scenes[0].startMs)
        assertEquals(6000L, slice.scenes[0].endMs)
        assertEquals(200L, slice.scenes[0].words[0].startMs)
        assertEquals(2, slice.scenes[1].id)
        assertEquals(6000L, slice.scenes[1].startMs)
        assertEquals(13500L, slice.scenes[1].endMs)
    }

    @Test
    fun autoSplitLongScenesAndVarietyFlowEnsurePunchyRhythm() {
        val scenes = listOf(
            SceneBeat(
                id = 1,
                line = "Short hook line",
                headline = "HOOK",
                surroundings = "desk",
                animation = MotionPreset.KEN_BURNS,
                startMs = 0L,
                endMs = 4000L,
                words = emptyList(),
                assets = emptyList()
            ),
            SceneBeat(
                id = 2,
                line = "This is a very long documentary scene explaining every single forensic detail of the hijack. Investigators traced the ransom bills across fourteen seconds of narration.",
                headline = "LONG SCENE",
                surroundings = "plane",
                animation = MotionPreset.KEN_BURNS,
                startMs = 4000L,
                endMs = 18000L,
                words = emptyList(),
                assets = emptyList()
            )
        )
        val (split, count) = com.sarim.smotion.audio.VoiceoverAligner.splitLongTimelineScenes(scenes, maxSceneMs = 10_000L)
        assertEquals(1, count)
        assertEquals(3, split.size)
        assertEquals(0L, split.first().startMs)
        assertEquals(18000L, split.last().endMs)
        assertTrue(split.all { (it.endMs - it.startMs) <= 10_000L })

        val flowed = com.sarim.smotion.audio.VoiceoverAligner.applyVarietyFlow(split)
        for (i in 1 until flowed.size) {
            assertTrue(flowed[i].cameraMotion != flowed[i - 1].cameraMotion)
            assertTrue(flowed[i].transitionType != flowed[i - 1].transitionType)
        }
    }

    @Test
    fun projectAssetsZipParserAndSceneAutoMatcherBindCorrectly() {
        val m1 = com.sarim.smotion.storage.ProjectAssetsPackStore.parseAssetFileMeta("assets/01_db_cooper_sketch.png")
        assertTrue(m1 != null)
        assertEquals(1, m1!!.sceneNumber)
        assertEquals(AssetRole.MAIN_SUBJECT, m1.role)
        assertEquals("Db Cooper Sketch", m1.label)

        val m2 = com.sarim.smotion.storage.ProjectAssetsPackStore.parseAssetFileMeta("s02_bg_pacific_forest.jpg")
        assertTrue(m2 != null)
        assertEquals(2, m2!!.sceneNumber)
        assertEquals(AssetRole.BACKGROUND, m2.role)

        val m3 = com.sarim.smotion.storage.ProjectAssetsPackStore.parseAssetFileMeta("prop_ransom_cash_bundle.png")
        assertTrue(m3 != null)
        assertEquals(null, m3!!.sceneNumber)
        assertEquals(AssetRole.PROP_OVERLAY, m3.role)

        val pack = listOf(
            com.sarim.smotion.model.VaultAsset("a1", m1.label, m1.role, "file:///1.png", MediaKind.IMAGE, m1.tags, 0L),
            com.sarim.smotion.model.VaultAsset("a2", m2.label, m2.role, "file:///2.jpg", MediaKind.IMAGE, m2.tags, 0L),
            com.sarim.smotion.model.VaultAsset("a3", m3.label, m3.role, "file:///3.png", MediaKind.IMAGE, m3.tags, 0L)
        )
        val hitScene1 = com.sarim.smotion.storage.ProjectAssetsPackStore.matchProjectAssetForScene(
            pack, sceneId = 1, role = AssetRole.MAIN_SUBJECT, sceneLine = "He wore dark sunglasses", promptHint = "mysterious man"
        )
        assertEquals("a1", hitScene1?.id)

        val hitByKeyword = com.sarim.smotion.storage.ProjectAssetsPackStore.matchProjectAssetForScene(
            pack, sceneId = 5, role = AssetRole.PROP_OVERLAY, sceneLine = "He demanded a ransom cash bundle", promptHint = "money stack"
        )
        assertEquals("a3", hitByKeyword?.id)

        assertEquals(
            com.sarim.smotion.storage.ProjectAssetsPackStore.BundledAudioRole.VOICEOVER,
            com.sarim.smotion.storage.ProjectAssetsPackStore.classifyBundledAudio("audio/voiceover.mp3")
        )
        assertEquals(
            com.sarim.smotion.storage.ProjectAssetsPackStore.BundledAudioRole.BGM,
            com.sarim.smotion.storage.ProjectAssetsPackStore.classifyBundledAudio("bgm_mystery_score.mp3")
        )
        val hint = com.sarim.smotion.storage.ProjectAssetsPackStore.buildAssetCatalogPromptHint(pack)
        assertTrue(hint.contains("Db Cooper Sketch"))
        assertTrue(hint.contains("Ransom Cash Bundle"))

        // v10.49 Windows backslash path & subfolder filename collision safety
        val winMeta = com.sarim.smotion.storage.ProjectAssetsPackStore.parseAssetFileMeta("episode\\bg\\02_rainy_forest.jpg")
        assertNotNull(winMeta)
        assertEquals(2, winMeta!!.sceneNumber)
        assertEquals(AssetRole.BACKGROUND, winMeta.role)

        val used = mutableSetOf<String>()
        val f1 = com.sarim.smotion.storage.ProjectAssetsPackStore.buildUniqueSafeFileName("bg/01.png", used)
        val f2 = com.sarim.smotion.storage.ProjectAssetsPackStore.buildUniqueSafeFileName("hero/01.png", used)
        assertEquals("01.png", f1)
        assertEquals("hero_01.png", f2)
        assertTrue(f1 != f2)
    }

    @Test
    fun voicePauseParserUnderstandsCommasDashesEllipsesParagraphsAndBreakTags() {
        val script = """On December 4, 1872, a wooden ship drifted silently... <break time="0.8s" /> with zero crew on board.

Below deck sat 1,701 oak barrels—and nine were empty!"""
        val parsed = LocalNeuralVoiceEngine.parseScriptIntoExpressiveSentences(script, baseSentencePauseMs = 340)
        assertEquals(2, parsed.size)
        // Sentence 1: splits at comma, ellipsis/break tag, and never speaks "<break"
        assertTrue(parsed[0].clauses.size >= 3)
        assertTrue(parsed[0].clauses.none { it.text.contains("break", ignoreCase = true) })
        assertTrue(parsed[0].clauses.any { it.trailingPauseMs == 800 })
        // Paragraph break adds extra scene-change breath
        assertTrue(parsed[0].trailingSentencePauseMs >= 650)
        // Sentence 2: protects 1,701 from comma split, splits at em-dash with 440ms beat
        assertTrue(parsed[1].clauses.any { it.text.contains("1,701") })
        assertTrue(parsed[1].clauses.any { it.trailingPauseMs == 440 })
    }


    @Test
    fun youtubeChaptersEnforcesTenSecondMinimumGapAndZeroStart() {
        val scenes = listOf(
            SceneBeat(id = 1, line = "Hook line", headline = "HOOK", surroundings = "ocean", animation = MotionPreset.KEN_BURNS, startMs = 0L, endMs = 5000L, words = emptyList(), assets = emptyList()),
            SceneBeat(id = 2, line = "Too close beat", headline = "SHORT BEAT", surroundings = "deck", animation = MotionPreset.KEN_BURNS, startMs = 5000L, endMs = 9500L, words = emptyList(), assets = emptyList()),
            SceneBeat(id = 3, line = "Mystery deepens", headline = "THE MYSTERY", surroundings = "cabin", animation = MotionPreset.KEN_BURNS, startMs = 12000L, endMs = 24000L, words = emptyList(), assets = emptyList()),
            SceneBeat(id = 4, line = "Final theory", headline = "THE VERDICT", surroundings = "map", animation = MotionPreset.KEN_BURNS, startMs = 24000L, endMs = 36000L, words = emptyList(), assets = emptyList())
        )
        val chapters = com.sarim.smotion.storage.YouTubeExportHelper.buildYouTubeChaptersOnly(scenes)
        val lines = chapters.lines().filter { it.isNotBlank() }
        assertEquals(3, lines.size)
        assertEquals("00:00 HOOK", lines[0])
        assertEquals("00:12 THE MYSTERY", lines[1])
        assertEquals("00:24 THE VERDICT", lines[2])
    }

    @Test
    fun srtExporterProducesMonotonicNonOverlappingCues() {
        val scenes = listOf(
            SceneBeat(
                id = 1,
                line = "One two",
                headline = "S1",
                surroundings = "sea",
                animation = MotionPreset.KEN_BURNS,
                startMs = 0L,
                endMs = 2000L,
                words = listOf(CaptionWord("One", 0L, 1200L), CaptionWord("two", 1200L, 2100L)),
                assets = emptyList()
            ),
            SceneBeat(
                id = 2,
                line = "Three four",
                headline = "S2",
                surroundings = "sea",
                animation = MotionPreset.KEN_BURNS,
                startMs = 1900L,
                endMs = 4000L,
                words = listOf(CaptionWord("Three", 1900L, 3000L), CaptionWord("four", 3000L, 4000L)),
                assets = emptyList()
            )
        )
        val srt = com.sarim.smotion.storage.YouTubeExportHelper.buildSrtContent(scenes)
        assertTrue(srt.contains("00:00:00,000 --> 00:00:02,100"))
        assertTrue(srt.contains("00:00:02,100 --> 00:00:04,000"))
        assertTrue(srt.contains("Three four"))
    }

    @Test
    fun voiceSampleSnippetExtractsFirstSentenceAndFallsBackWhenBlank() {
        val fallback = com.sarim.smotion.viewmodel.SmotionViewModel.extractVoiceSampleSnippet("   ")
        assertTrue(fallback.contains("1872"))
        val sample = com.sarim.smotion.viewmodel.SmotionViewModel.extractVoiceSampleSnippet(
            "In 1872, a ghost ship drifted across the Atlantic. Then investigators found something stranger still."
        )
        assertEquals("In 1872, a ghost ship drifted across the Atlantic.", sample)
    }

    @Test
    fun motionEnergyPresetParsesAndScalesCleanly() {
        assertEquals(com.sarim.smotion.model.MotionEnergyPreset.CALM_DOC, com.sarim.smotion.model.MotionEnergyPreset.fromKey("calm"))
        assertEquals(com.sarim.smotion.model.MotionEnergyPreset.PUNCHY, com.sarim.smotion.model.MotionEnergyPreset.fromKey("PUNCHY"))
        assertEquals(com.sarim.smotion.model.MotionEnergyPreset.BALANCED, com.sarim.smotion.model.MotionEnergyPreset.fromKey("unknown"))
        assertTrue(com.sarim.smotion.model.MotionEnergyPreset.CALM_DOC.scale < com.sarim.smotion.model.MotionEnergyPreset.BALANCED.scale)
        assertTrue(com.sarim.smotion.model.MotionEnergyPreset.PUNCHY.scale > com.sarim.smotion.model.MotionEnergyPreset.BALANCED.scale)
    }


    @Test
    fun savedProjectDtoPreservesGlobalTogglesPitchAndMotionEnergy() {
        val dto = com.sarim.smotion.storage.SavedProjectDto(
            title = "Mary Celeste",
            scriptText = "Hook line.",
            voicePitch = 0.88f,
            globalCaptionsEnabled = false,
            globalHeadlinesEnabled = false,
            globalTornEffectsEnabled = false,
            motionEnergyName = com.sarim.smotion.model.MotionEnergyPreset.PUNCHY.name
        )
        assertEquals(0.88f, dto.voicePitch, 0.001f)
        assertFalse(dto.globalCaptionsEnabled)
        assertFalse(dto.globalHeadlinesEnabled)
        assertFalse(dto.globalTornEffectsEnabled)
        assertEquals("PUNCHY", dto.motionEnergyName)
    }

    @Test
    fun segmentPtsNormalizerPreventsFastPlaybackWhenHardwareEncoderDropsFrames() {
        val expectedDurationUs = 5_000_000L // 5.0 seconds
        // Simulate hardware encoder outputting only 100 frames instead of 150 frames (33% dropped)
        val totalOutputFrames = 100
        val firstPts = com.sarim.smotion.render.VoxVideoRenderer.computeNormalizedSegmentPtsUs(
            sampleIndex = 0,
            totalSamples = totalOutputFrames,
            expectedDurationUs = expectedDurationUs,
            segOffsetUs = 10_000_000L
        )
        val lastPts = com.sarim.smotion.render.VoxVideoRenderer.computeNormalizedSegmentPtsUs(
            sampleIndex = totalOutputFrames - 1,
            totalSamples = totalOutputFrames,
            expectedDurationUs = expectedDurationUs,
            segOffsetUs = 10_000_000L
        )
        assertEquals(10_000_000L, firstPts)
        // Last frame must land right near 15.0s minus 1 frame (not 13.3s!), preventing sped-up video
        val oneFrameUs = 1_000_000L / 30L
        assertTrue(lastPts >= 15_000_000L - (oneFrameUs * 2L))
        assertTrue(lastPts < 15_000_000L)
        // Strictly monotonic across all frames
        var prev = -1L
        for (i in 0 until totalOutputFrames) {
            val pts = com.sarim.smotion.render.VoxVideoRenderer.computeNormalizedSegmentPtsUs(
                sampleIndex = i,
                totalSamples = totalOutputFrames,
                expectedDurationUs = expectedDurationUs,
                segOffsetUs = 0L
            )
            assertTrue("PTS must strictly increase at frame $i", pts > prev)
            prev = pts
        }
    }

    @Test
    fun allGenreOverlaysParseAndDispatchCleanly() {
        val keys = listOf(
            "yellow_highlighter_sweep",
            "social_post_card",
            "chat_bubble_thread",
            "device_mockup_cursor",
            "typing_code_terminal",
            "finance_candlestick_ticker",
            "before_after_wipe",
            "audio_spectrum_pulse",
            "pngtuber_talking_avatar",
            "whiteboard_flowchart"
        )
        for (k in keys) {
            val parsed = VoxGraphicOverlay.fromKey(k)
            assertEquals(k, parsed.key)
            assertTrue(com.sarim.smotion.render.AllGenreMotionOverlaysRenderer.isAllGenreOverlay(parsed))
        }
    }

    @Test
    fun deadAirTrimmerCompressesLongSilencesWhilePreservingSpeech() {
        val sr = 44100
        val pcm = FloatArray((sr * 2.5).toInt()) { i ->
            if (i < sr / 2 || i >= sr * 2) 0.4f else 0.0f
        }
        val trimmed = com.sarim.smotion.audio.AudioToolsAndClipperEngine.trimDeadAirPcm(pcm, sampleRate = sr)
        assertTrue("Expected trimmed PCM to be shorter than 1.6s", trimmed.size < (sr * 1.6).toInt())
        assertTrue("Expected speech segments preserved (>1.0s)", trimmed.size > sr)
    }

    @Test
    fun beatSyncAndViralShortAutoClipperWorkCleanly() {
        val scenes = listOf(
            SceneBeat(id = 1, line = "Normal intro line.", headline = "INTRO", surroundings = "desk", animation = MotionPreset.KEN_BURNS, startMs = 0L, endMs = 10_000L, words = emptyList(), assets = emptyList()),
            SceneBeat(id = 2, line = "Why did 10 people vanish in 1872?!", headline = "MYSTERY", surroundings = "ocean", animation = MotionPreset.KEN_BURNS, startMs = 10_000L, endMs = 22_000L, words = emptyList(), assets = emptyList()),
            SceneBeat(id = 3, line = "Suddenly the truth shocked millions!", headline = "TRUTH", surroundings = "cabin", animation = MotionPreset.KEN_BURNS, startMs = 22_000L, endMs = 36_000L, words = emptyList(), assets = emptyList())
        )
        val snapped = com.sarim.smotion.audio.AudioToolsAndClipperEngine.snapScenesToBeats(scenes, listOf(9_800L, 22_250L))
        assertEquals(9_800L, snapped[0].endMs)
        assertEquals(9_800L, snapped[1].startMs)
        assertEquals(22_250L, snapped[1].endMs)

        val (shortScenes, offsetMs) = com.sarim.smotion.audio.AudioToolsAndClipperEngine.extractBestViralShortWindow(scenes)
        assertTrue(shortScenes.isNotEmpty())
        assertEquals(0L, shortScenes.first().startMs)
        assertTrue(offsetMs >= 0L)
    }

    @Test
    fun autoBgmRecommendsDistinctMoodsAcrossAllCreatorTopics() {
        assertEquals("mystery_pulse", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("The 1872 mystery of the Mary Celeste where 10 people vanished"))
        assertEquals("tech_cyber_beat", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("How Nvidia AI chips and new smartphone software changed coding"))
        assertEquals("finance_momentum", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("How this startup made 4 billion dollars on Wall Street"))
        assertEquals("gaming_anime_hype", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("Top anime boss fight in manga and gaming history"))
        assertEquals("dark_horror_tension", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("Inside the cursed underworld of Tartarus and dark mythology"))
        assertEquals("cosmic_space", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("What happens inside a black hole in deep space"))
        assertEquals("chill_lofi_story", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("A late night Reddit storytime and podcast advice"))
        assertEquals("viral_shorts_hook", com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript("Top 10 facts you never knew in 60 seconds"))
    }

    @Test
    fun studioVoicePrecisionAlignerAndSpectralDenoiserWorkCleanly() {
        assertEquals(1, com.sarim.smotion.audio.StudioVoicePrecisionEngine.countSyllables("time"))
        assertEquals(2, com.sarim.smotion.audio.StudioVoicePrecisionEngine.countSyllables("table"))
        assertEquals(5, com.sarim.smotion.audio.StudioVoicePrecisionEngine.countSyllables("documentary"))
        assertEquals(4, com.sarim.smotion.audio.StudioVoicePrecisionEngine.countSyllables("1872"))

        val sr = 44100
        val pcm = FloatArray(sr * 2) { i ->
            val t = i.toDouble() / sr.toDouble()
            val hiss = (((i * 37) % 120) - 60).toFloat() / 32768f
            val voice = if (t in 0.30..1.60) (kotlin.math.sin(2.0 * kotlin.math.PI * 210.0 * t) * 0.28).toFloat() else 0f
            (voice + hiss).coerceIn(-0.99f, 0.99f)
        }
        val (denoised, report) = com.sarim.smotion.audio.StudioVoicePrecisionEngine.denoiseVoicePcmSpectral(pcm, sr)
        assertEquals(pcm.size, denoised.size)
        assertTrue("Expected positive noise reduction", report.estimatedReductionDb >= 3f)

        val aligned = com.sarim.smotion.audio.StudioVoicePrecisionEngine.alignWordsWithSyllableBursts(
            words = listOf("Why", "did", "everything", "vanish?"),
            windowStartMs = 0L,
            windowEndMs = 2000L,
            pcmMono44100 = denoised,
            sampleRate = sr
        )
        assertEquals(4, aligned.size)
        assertTrue("Expected onset trimmed near 300ms speech start", aligned.first().startMs >= 200L)
        assertTrue("Expected offset trimmed near 1600ms speech end", aligned.last().endMs <= 1800L)
        for (i in 1 until aligned.size) {
            assertTrue("Expected monotonic word boundaries", aligned[i].startMs >= aligned[i - 1].endMs - 1L)
        }
    }

    @Test
    fun piperJsonToTokensTxtConverterProducesValidSherpaTokens() {
        val sampleJson = """{"audio":{"sample_rate":22050},"phoneme_id_map":{"$":[2],"_":[0],"^":[1],"a":[14],"b":[15]}}"""
        val tokensTxt = com.sarim.smotion.audio.LocalNeuralVoiceEngine.convertPiperJsonToTokensTxt(sampleJson)
        val lines = tokensTxt.trim().lines()
        assertEquals(listOf("_ 0", "^ 1", "$ 2", "a 14", "b 15"), lines)
    }

    @Test
    fun editorialMontageIntroStyleAndBeatPhasesAreDeterministic() {
        assertEquals(
            com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO,
            com.sarim.smotion.model.VoxGraphicOverlay.fromKey("editorial_montage_intro")
        )
        assertEquals(
            com.sarim.smotion.model.EditorialIntroStyle.KHUA_GALLERY,
            com.sarim.smotion.model.EditorialIntroStyle.fromKey("khua_gallery")
        )
        assertEquals(
            com.sarim.smotion.model.EditorialIntroStyle.PORTAL_WHIP,
            com.sarim.smotion.model.EditorialIntroStyle.fromKey("portal_whip")
        )

        val phases = listOf(0.05f, 0.18f, 0.31f, 0.43f, 0.55f, 0.68f, 0.79f, 0.90f, 0.98f).map { p ->
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatState(
                style = com.sarim.smotion.model.EditorialIntroStyle.KHUA_GALLERY,
                progress = p,
                assetCount = 8
            ).phase
        }
        assertEquals(
            listOf(
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.SHUTTER_OPEN,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.SPLIT_AND_MATCH_CUTS,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.APERTURE_SLIT,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.GOLD_FRAME_ZOOM,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.PARCHMENT_PEEL_TITLE,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.KINETIC_DEPTH_TYPE,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.SPIN_PORTAL,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.CURTAIN_GALLERY_WALL,
                com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.ANAMORPHIC_FLASH_OUT
            ),
            phases
        )

        // Verify 120 BPM musical beat clock & exact 45-second song choreography cues
        val clock0 = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatClock(0L)
        val clockMid = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatClock(250L)
        assertEquals(0, clock0.beatIndex)
        assertTrue("Expected sharp beat pulse at downbeat", clock0.beatPulse > 0.95f)
        assertTrue("Expected decay mid-beat", clockMid.beatPulse < 0.25f)

        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.SHUTTER_OPEN,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(2_000L, 45_000L, 6).phase
        )
        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.PARCHMENT_PEEL_TITLE,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(20_500L, 45_000L, 6).phase
        )
        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.ANAMORPHIC_FLASH_OUT,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(44_000L, 45_000L, 6).phase
        )
        // Also verify 30-second song-synced choreography hits Title Slate, Logo Finale & Flash Out
        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.PARCHMENT_PEEL_TITLE,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(15_000L, 30_000L, 6).phase
        )
        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.CURTAIN_GALLERY_WALL,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(26_000L, 30_000L, 6).phase
        )
        assertEquals(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.ANAMORPHIC_FLASH_OUT,
            com.sarim.smotion.render.EditorialMontageIntroRenderer.computeSongSyncedBeatState(29_200L, 30_000L, 6).phase
        )
    }

    @Test
    fun kokoroV10CatalogAndSpeakerMapping() {
        val v1Pack = com.sarim.smotion.audio.LocalNeuralVoiceEngine.CATALOG.firstOrNull {
            it.id == com.sarim.smotion.audio.LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID
        }
        assertNotNull(v1Pack)
        assertEquals(16, LocalNeuralVoiceEngine.defaultKokoroSidForPack(LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID))
        assertEquals(6, LocalNeuralVoiceEngine.defaultKokoroSidForPack(LocalNeuralVoiceEngine.KOKORO_V0_19_PACK_ID))
        val speakers = com.sarim.smotion.audio.LocalNeuralVoiceEngine.kokoroSpeakersForPack(
            com.sarim.smotion.audio.LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID
        )
        assertTrue(speakers.any { it.sid == 16 && it.label.contains("Michael") })
        assertTrue(speakers.any { it.sid == 14 && it.label.contains("Fenrir") })
        assertTrue(speakers.any { it.sid == 3 && it.label.contains("Heart") })
        assertTrue(speakers.any { it.sid == 26 && it.label.contains("George") })
        assertTrue(speakers.any { it.sid == 33 && it.label.contains("Hindi") })
        assertEquals(
            "en-us",
            com.sarim.smotion.audio.LocalNeuralVoiceEngine.resolveKokoroLang(
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID, 16, "Hello world"
            )
        )
        assertEquals(
            "en-gb",
            com.sarim.smotion.audio.LocalNeuralVoiceEngine.resolveKokoroLang(
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID, 26, "Hello world"
            )
        )
        assertEquals(
            "hi",
            com.sarim.smotion.audio.LocalNeuralVoiceEngine.resolveKokoroLang(
                com.sarim.smotion.audio.LocalNeuralVoiceEngine.KOKORO_V1_0_PACK_ID, 33, "नमस्ते दुनिया"
            )
        )
    }

    @Test
    fun virtualCameraRigProducesWhipPansAndCrashZooms() {
        val clock = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatClock(0L)
        val whipExit = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeCameraRig(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.SHUTTER_OPEN, 0.98f, clock
        )
        assertTrue("Expected horizontal whip-pan exit", kotlin.math.abs(whipExit.txNorm) > 0.20f)
        assertTrue("Expected motion blur on fast whip-pan", whipExit.blurStreakStrength > 0.5f)

        val crashZoom = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeCameraRig(
            com.sarim.smotion.render.EditorialMontageIntroRenderer.IntroBeatPhase.APERTURE_SLIT, 0.98f, clock
        )
        assertTrue("Expected Z-axis crash-zoom push-through", crashZoom.zoom > 1.8f)
        assertTrue("Expected radial motion blur on crash-zoom", crashZoom.isRadialBlur)
    }

    @Test
    fun audioReactiveBeatClockAndAssetTransforms() {
        val env = floatArrayOf(0.1f, 0.2f, 0.95f, 0.3f)
        val quietClock = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatClock(250L, null)
        val peakClock = com.sarim.smotion.render.EditorialMontageIntroRenderer.computeBeatClock(100L, env)
        assertTrue("Expected audio energy peak to boost beatPulse", peakClock.beatPulse > quietClock.beatPulse)

        val asset = com.sarim.smotion.model.AssetRequirement(
            assetId = "p2",
            sceneId = 1,
            role = AssetRole.PROP_OVERLAY,
            promptToUser = "test gif",
            offsetX = 0.25f,
            offsetY = -0.15f,
            scale = 1.6f,
            rotationDeg = 12f
        )
        assertEquals(0.25f, asset.offsetX, 0.001f)
        assertEquals(1.6f, asset.scale, 0.001f)
    }

    @Test
    fun perAssetTimingFieldsPersist() {
        val timedAsset = com.sarim.smotion.model.AssetRequirement(
            assetId = "gif_pop_1",
            sceneId = 2,
            role = AssetRole.PROP_OVERLAY,
            promptToUser = "animated reaction gif",
            enterDelayMs = 1250L,
            exitAtMs = 3600L
        )
        assertEquals(1250L, timedAsset.enterDelayMs)
        assertEquals(3600L, timedAsset.exitAtMs)

        val defaultAsset = com.sarim.smotion.model.AssetRequirement(
            assetId = "pic_full_1",
            sceneId = 2,
            role = AssetRole.MAIN_SUBJECT,
            promptToUser = "main visual"
        )
        assertEquals(-1L, defaultAsset.enterDelayMs)
        assertEquals(-1L, defaultAsset.exitAtMs)
    }

    @Test
    fun motionGraphicsFxEngineAndPureCutoutLogic() {
        val smooth = com.sarim.smotion.render.MotionGraphicsFxEngine.posterizeTimeMs(345L, 0)
        assertEquals(345L, smooth)
        val stepped10 = com.sarim.smotion.render.MotionGraphicsFxEngine.posterizeTimeMs(345L, 10)
        assertEquals(300L, stepped10)

        val (dx, dy) = com.sarim.smotion.render.MotionGraphicsFxEngine.compute3dShadowOffset(1.0f, 0.5f, 1.0f)
        assertTrue("Expected positive 3D shadow offset", dx > 10f && dy > 15f)

        assertEquals(MotionPreset.PAPER_UNFOLD_3D, MotionPreset.fromKey("paper_unfold_3d"))
        assertEquals(MotionPreset.INK_BLEED_REVEAL, MotionPreset.fromKey("ink_bleed_reveal"))

        val style = com.sarim.smotion.model.SceneStyleConfig(
            pureCutoutMode = true,
            shadow3dDepth = 1.1f,
            stopMotionFps = 12,
            highlightSweep = true,
            scribbleCallout = true,
            rackFocusDof = true,
            dashedConnector = true,
            ransomNoteHeadline = true,
            halftoneFilmFinish = true
        )
        assertTrue(style.pureCutoutMode)
        assertEquals(12, style.stopMotionFps)
    }

    @Test
    fun dioramaCutoutEdgePoseSwapAndCustomLooksPersist() {
        val asset = com.sarim.smotion.model.AssetRequirement(
            assetId = "hero_1",
            sceneId = 1,
            role = AssetRole.MAIN_SUBJECT,
            promptToUser = "coffee farmer",
            cutoutEdgeStyle = "THIN_WHITE_DIECUT",
            altFrameUris = listOf("content://pose_2", "content://pose_3")
        )
        assertEquals("THIN_WHITE_DIECUT", asset.cutoutEdgeStyle)
        assertEquals(2, asset.altFrameUris.size)

        val style = com.sarim.smotion.model.SceneStyleConfig(
            pureCutoutMode = true,
            paperDioramaPreset = "MOUNTAINS_FOREST",
            cutoutAmbientProp = "STEAM_WISPS",
            foleySfxGain = 1.25f
        )
        val look = com.sarim.smotion.model.CustomStylePreset(
            id = "look_1",
            name = "Coffee Collage",
            style = style
        )
        assertEquals("MOUNTAINS_FOREST", look.style.paperDioramaPreset)
        assertEquals("STEAM_WISPS", look.style.cutoutAmbientProp)
        assertEquals(1.25f, look.style.foleySfxGain, 0.001f)
    }

    @Test
    fun viral2026MotionFxAndTransitionsPersist() {
        assertEquals(MotionPreset.GRID_SHATTER_3D, MotionPreset.fromKey("grid_shatter_3d"))
        assertEquals(SceneTransitionType.LIQUID_INK_SPLASH, SceneTransitionType.fromKey("liquid_ink_splash"))
        assertEquals(SceneTransitionType.BURNING_PAPER_EMBER, SceneTransitionType.fromKey("burning_paper_ember"))

        val style = com.sarim.smotion.model.SceneStyleConfig(
            textBehindSubject = true,
            magnifyingGlassLoupe = true,
            liquidGlassBento = true,
            rgbChromaticSplit = true,
            duochromeWash = true,
            echoFanOut = true,
            maskedWipeHeadline = true
        )
        assertTrue(style.textBehindSubject)
        assertTrue(style.magnifyingGlassLoupe)
        assertTrue(style.liquidGlassBento)
        assertTrue(style.rgbChromaticSplit)
        assertTrue(style.duochromeWash)
        assertTrue(style.echoFanOut)
        assertTrue(style.maskedWipeHeadline)
        val waveStyle = com.sarim.smotion.model.SceneStyleConfig(voiceWaveformOverlay = true)
        assertTrue(waveStyle.voiceWaveformOverlay)
    }

    @Test
    fun topicAwarePaperDirectorAndNewPaperPresets() {
        assertEquals(MotionPreset.ORIGAMI_DIAMOND_FOLD, MotionPreset.fromKey("origami_diamond_fold"))
        assertEquals(MotionPreset.CRUMPLED_PAPER_UNFOLD, MotionPreset.fromKey("crumpled_paper_unfold"))
        assertEquals(MotionPreset.KRAFT_ENVELOPE_REVEAL, MotionPreset.fromKey("kraft_envelope_reveal"))
        assertEquals(SceneTransitionType.PAPER_PORTAL_ZOOM, SceneTransitionType.fromKey("paper_portal_zoom"))
        assertEquals(SceneTransitionType.TORN_WINDOW_PEEK, SceneTransitionType.fromKey("torn_window_peek"))
        assertEquals(SceneTransitionType.SPIRAL_NOTEBOOK_CURL, SceneTransitionType.fromKey("spiral_notebook_curl"))

        val coffeeStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "Coffee was first discovered in ancient Ethiopian coffee forests.",
            headline = "ANCIENT COFFEE",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 1,
            totalScenes = 5
        )
        assertTrue(coffeeStyle.pureCutoutMode)
        assertEquals("MOUNTAINS_FOREST", coffeeStyle.paperDioramaPreset)
        assertEquals("STEAM_WISPS", coffeeStyle.cutoutAmbientProp)

        val mysteryStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "A secret clue was hidden inside the classified file.",
            headline = "HIDDEN EVIDENCE",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 2,
            totalScenes = 5
        )
        assertFalse(mysteryStyle.magnifyingGlassLoupe)
        assertFalse(mysteryStyle.scribbleCallout)
        assertTrue(mysteryStyle.paperShadowboxTunnel)

        val saasStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "The software system scales every digital workflow.",
            headline = "SAAS SYSTEM",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 2,
            totalScenes = 5
        )
        assertTrue(saasStyle.paperUiCursorCard)
        assertTrue(saasStyle.isometricPaperStack)
        assertEquals("CITY_SKYLINE", saasStyle.paperDioramaPreset)
    }

    @Test
    fun paperFoleySmartPlanMatchesV125PaperEffects() {
        val scenes = listOf(
            SceneBeat(
                id = 1,
                line = "Opening scene",
                headline = "OPEN",
                surroundings = "paper",
                animation = MotionPreset.POP_IN,
                startMs = 0L,
                endMs = 2000L,
                words = emptyList(),
                assets = emptyList(),
                transitionType = SceneTransitionType.DIP_TO_BLACK
            ),
            SceneBeat(
                id = 2,
                line = "Turn to the notebook study notes.",
                headline = "NOTES",
                surroundings = "notebook",
                animation = MotionPreset.KRAFT_ENVELOPE_REVEAL,
                startMs = 5000L,
                endMs = 8000L,
                words = emptyList(),
                assets = emptyList(),
                transitionType = SceneTransitionType.SPIRAL_NOTEBOOK_CURL
            )
        )
        val plan = com.sarim.smotion.audio.PaperFoleySfxEngine.planSmartAutoFoley(scenes)
        assertEquals(com.sarim.smotion.model.SceneSfxCue.PAGE_FLIP, plan[1]?.cue)
    }

    @Test
    fun paperBookStampDetectiveAndPlaneDirectorLogic() {
        assertEquals(MotionPreset.POPUP_BOOK_FOLD, MotionPreset.fromKey("popup_book_fold"))
        assertEquals(MotionPreset.PULL_TAB_REVEAL, MotionPreset.fromKey("pull_tab_reveal"))

        val investigativeStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "The classified secret file was leaked in a newspaper report.",
            headline = "CLASSIFIED",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 1,
            totalScenes = 4
        )
        assertTrue(investigativeStyle.redactedTapeReveal)
        assertTrue(investigativeStyle.newspaperClippingPull)
        assertTrue(investigativeStyle.waxSealStamp)
        assertTrue(investigativeStyle.polaroidPinboardString)

        val travelStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "Coffee spread on a long trade route journey across continents.",
            headline = "GLOBAL ROUTE",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 2,
            totalScenes = 4
        )
        assertTrue(travelStyle.paperPlaneFlight)
    }

    @Test
    fun thumbnailHookWords_extractsCrisp2To3WordPaperHook() {
        assertEquals(
            "SECRET PAPER TRAIL",
            MotionGraphicsFxEngine.buildThumbnailHookWords("The Secret Paper Trail Revealed", "")
        )
        assertEquals(
            "WALL STREET CRASH",
            MotionGraphicsFxEngine.buildThumbnailHookWords("", "How the Wall Street Crash changed banking")
        )
        assertEquals("", MotionGraphicsFxEngine.buildThumbnailHookWords("", "   "))
    }

    @Test
    fun unifiedTopicAndScriptDirectorConnectsAllMotionLayers() {
        assertEquals(
            MotionPreset.KRAFT_ENVELOPE_REVEAL.key,
            com.sarim.smotion.ai.VoxDirectorPlaybook.pickBestAnimationForLine("A classified secret dossier was leaked.", 1)
        )
        assertEquals(
            MotionPreset.CRUMPLED_PAPER_UNFOLD.key,
            com.sarim.smotion.ai.VoxDirectorPlaybook.pickBestAnimationForLine("The war caused total collapse and chaos.", 2)
        )
        assertEquals(
            MotionPreset.ORIGAMI_DIAMOND_FOLD.key,
            com.sarim.smotion.ai.VoxDirectorPlaybook.pickBestAnimationForLine("The software architecture scales cleanly.", 3)
        )

        val scenes = listOf(
            SceneBeat(
                id = 1,
                line = "What if a secret classified file changed history?",
                headline = "CLASSIFIED FILE",
                surroundings = "paper",
                animation = MotionPreset.POP_IN,
                startMs = 0L,
                endMs = 3000L,
                words = emptyList(),
                assets = emptyList(),
                style = com.sarim.smotion.model.SceneStyleConfig(subjectScale = 1.35f)
            ),
            SceneBeat(
                id = 2,
                line = "Inside the leaked newspaper report, investigators found a clue.",
                headline = "LEAKED REPORT",
                surroundings = "paper",
                animation = MotionPreset.POP_IN,
                startMs = 3000L,
                endMs = 6000L,
                words = emptyList(),
                assets = emptyList()
            )
        )
        val directed = com.sarim.smotion.ai.VoxDirectorPlaybook.directEntireTimelineWithScriptAi(scenes)
        assertEquals(2, directed.size)
        // Preserves user's manual subjectScale while upgrading animation, transition, and paper FX
        assertEquals(1.35f, directed[0].style.subjectScale, 0.001f)
        assertEquals(MotionPreset.KRAFT_ENVELOPE_REVEAL, directed[1].animation)
        assertTrue(directed[1].style.newspaperClippingPull)
        assertTrue(directed[1].style.polaroidPinboardString)

        val tweaked = com.sarim.smotion.ai.VoxDirectorPlaybook.applyPaperStyleFeedback(
            com.sarim.smotion.model.SceneStyleConfig(),
            "add wax seal and paper plane over mountain forest"
        )
        assertTrue(tweaked.waxSealStamp)
        assertTrue(tweaked.paperPlaneFlight)
        assertEquals("MOUNTAINS_FOREST", tweaked.paperDioramaPreset)
    }

    @Test
    fun inferPaperStyleForScript_avoidsSubstringFalsePositivesAndPreservesManualSettings() {
        val style = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "Research said it happened toward a team photo with 19% growth.",
            headline = "NEW DATA",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 1,
            totalScenes = 4
        )
        assertFalse(style.paperUiCursorCard)
        assertFalse(style.rgbChromaticSplit)
        assertFalse(style.halftoneFilmFinish)
        assertEquals("NONE", style.paperDioramaPreset)
        assertEquals("NONE", style.cutoutAmbientProp)

        val scene = SceneBeat(
            id = 1,
            line = "The software architecture scales cleanly.",
            headline = "CLEAN SCALE",
            surroundings = "paper",
            animation = MotionPreset.POP_IN,
            startMs = 0L,
            endMs = 3000L,
            words = emptyList(),
            assets = emptyList(),
            style = com.sarim.smotion.model.SceneStyleConfig(
                watermarkText = "@Sarim",
                headlineScale = 1.25f,
                useKeyframes = true,
                kfEndScale = 1.4f
            )
        )
        val directed = com.sarim.smotion.ai.VoxDirectorPlaybook.directEntireTimelineWithScriptAi(listOf(scene))
        assertEquals("@Sarim", directed[0].style.watermarkText)
        assertEquals(1.25f, directed[0].style.headlineScale, 0.001f)
        assertTrue(directed[0].style.useKeyframes)
        assertEquals(1.4f, directed[0].style.kfEndScale, 0.001f)
    }

    @Test
    fun audioPackManager_recommendsAccurateMoodWithoutSubstringTraps() {
        assertEquals(
            "tech_cyber_beat",
            com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript(
                "How modern software architecture and AI chips power smartphones."
            )
        )
        assertEquals(
            "mystery_pulse",
            com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript(
                "A classified secret dossier vanished without a trace."
            )
        )
        assertEquals(
            "cosmic_space",
            com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript(
                "Inside a supermassive black hole at the edge of the galaxy."
            )
        )
        assertEquals(
            "dark_horror_tension",
            com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript(
                "The cursed haunted underworld of ancient nightmares."
            )
        )
        assertEquals(
            "finance_momentum",
            com.sarim.smotion.audio.AudioPackManager.recommendTrackIdForScript(
                "How Wall Street banks lost a billion dollars in the economy."
            )
        )
    }

    @Test
    fun v14AssetAnimationChoreographyAndPowerWordsWorkEndToEnd() {
        assertEquals(16, com.sarim.smotion.model.AssetAnimationStyle.entries.size)
        val emph = com.sarim.smotion.ai.VoxDirectorPlaybook.inferEmphasizedWords(
            "Your brain peaks at age 32 — that's a myth most people still believe.",
            "BRAIN MYTH"
        )
        assertTrue(emph.contains("32"))
        assertTrue(emph.lowercase().contains("myth"))

        val used = mutableSetOf<String>()
        val heroAnim = com.sarim.smotion.ai.VoxDirectorPlaybook.inferAssetAnimation(
            role = AssetRole.MAIN_SUBJECT,
            mediaKindName = "IMAGE",
            promptHint = "Nature Communications research paper plate",
            line = "A Nature Communications study scanned 4,000 brains.",
            sceneIndex = 1,
            totalScenes = 6,
            assetIndex = 0,
            usedInScene = used
        )
        used.add(heroAnim)
        val propAnim = com.sarim.smotion.ai.VoxDirectorPlaybook.inferAssetAnimation(
            role = AssetRole.PROP_OVERLAY,
            mediaKindName = "GIF",
            promptHint = "glowing brain pulse gif",
            line = "A Nature Communications study scanned 4,000 brains.",
            sceneIndex = 1,
            totalScenes = 6,
            assetIndex = 1,
            usedInScene = used
        )
        assertTrue(heroAnim != propAnim)
        assertEquals("TORN_UNROLL", heroAnim)
    }

    @Test
    fun v142VoiceoverMasterDurationAlwaysGovernsScenes() {
        val shortScenes = listOf(
            SceneBeat(
                id = 1,
                line = "Everyone told you your brain stops developing at twenty five.",
                headline = "AGE 25 MYTH",
                surroundings = "editorial paper desk",
                animation = MotionPreset.POP_IN,
                startMs = 0L,
                endMs = 4000L,
                words = listOf(
                    com.sarim.smotion.model.CaptionWord("Everyone", 0L, 1000L),
                    com.sarim.smotion.model.CaptionWord("twenty", 2000L, 3000L),
                    com.sarim.smotion.model.CaptionWord("five.", 3000L, 4000L)
                ),
                assets = emptyList()
            ),
            SceneBeat(
                id = 2,
                line = "New brain scans prove it actually reshapes itself five times.",
                headline = "FIVE BRAIN AGES",
                surroundings = "mri research desk",
                animation = MotionPreset.KEN_BURNS,
                startMs = 4000L,
                endMs = 8000L,
                words = listOf(
                    com.sarim.smotion.model.CaptionWord("New", 4000L, 5000L),
                    com.sarim.smotion.model.CaptionWord("five", 6500L, 7200L),
                    com.sarim.smotion.model.CaptionWord("times.", 7200L, 8000L)
                ),
                assets = emptyList()
            )
        )
        val fitted = com.sarim.smotion.audio.VoiceoverAligner.fitScenesToFullVoiceoverDuration(shortScenes, 20_000L)
        assertEquals(2, fitted.size)
        assertEquals(0L, fitted[0].startMs)
        assertEquals(10_000L, fitted[0].endMs)
        assertEquals(10_000L, fitted[1].startMs)
        assertEquals(20_000L, fitted[1].endMs)
        assertTrue(fitted[1].words.last().endMs <= 20_000L)
        assertTrue(fitted[1].words.first().startMs >= 10_000L)

        val withIntro = listOf(
            SceneBeat(
                id = 1,
                line = "",
                headline = "INTRO",
                surroundings = "montage intro",
                animation = MotionPreset.POP_IN,
                startMs = 0L,
                endMs = 5000L,
                words = emptyList(),
                assets = emptyList(),
                graphicOverlay = com.sarim.smotion.model.VoxGraphicOverlay.EDITORIAL_MONTAGE_INTRO
            )
        ) + shortScenes.map { it.copy(id = it.id + 1, startMs = it.startMs + 5000L, endMs = it.endMs + 5000L) }
        val fittedWithIntro = com.sarim.smotion.audio.VoiceoverAligner.fitScenesToFullVoiceoverDuration(withIntro, 20_000L)
        assertEquals(3, fittedWithIntro.size)
        assertEquals(5_000L, fittedWithIntro[0].endMs)
        assertEquals(25_000L, fittedWithIntro.last().endMs)
    }

    @Test
    fun v143ComicStoryModeUsesComicStyleWithoutPaperClutter() {
        val comicScript = "After Spider-Man decides to take a day off at the museum, Doctor Doom attacks with Doombots in this Marvel comic story."
        val rawScenes = listOf(
            SceneBeat(
                id = 1,
                line = "After Spider-Man decides to take a day off at the museum, Doctor Doom attacks with Doombots.",
                headline = "SPIDER-MAN DAY OFF",
                surroundings = "comic museum panel",
                animation = MotionPreset.POP_IN,
                startMs = 0L,
                endMs = 5000L,
                words = emptyList(),
                assets = listOf(
                    com.sarim.smotion.model.AssetRequirement(
                        assetId = "c1",
                        sceneId = 1,
                        role = AssetRole.MAIN_SUBJECT,
                        promptToUser = "Spider-Man comic panel"
                    )
                )
            )
        )
        val directed = com.sarim.smotion.ai.VoxDirectorPlaybook.directEntireTimelineWithScriptAi(rawScenes, comicScript)
        assertEquals(1, directed.size)
        val s1 = directed[0]
        assertTrue("Expected guidedComicPanelPan enabled for comic story", s1.guidedComicPanelPan)
        assertFalse("Expected pureCutoutMode OFF for comic story", s1.style.pureCutoutMode)
        assertEquals("NONE", s1.style.paperDioramaPreset)
        assertEquals(0, s1.style.stopMotionFps)
        assertFalse("Expected non-torn transition for comic story", s1.transitionType.key.contains("torn"))
        assertFalse("Expected comic asset animation without tape/paper", s1.assets[0].assetAnimation in setOf("PEEL_SLIDE", "TAPE_PEEL_CORNER", "TORN_UNROLL", "PENDULUM_SWING"))
    }

    @Test
    fun v144ComicStorytellerFullSuiteWorksEndToEnd() {
        assertEquals("ACTION", com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.detectComicImpactKind("Spider-Man crashes through six concrete walls!"))
        assertEquals("TWIST", com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.detectComicImpactKind("He discovers it was actually a Doombot decoy!"))
        assertEquals("CRASH!", com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.inferComicActionSfxWord("He crashes through six concrete walls."))
        assertEquals("BAM!", com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.inferComicActionSfxWord("Spider-Man punches straight through the armor."))

        val comicScene = SceneBeat(
            id = 1,
            line = "Meanwhile in New York, Spider-Man punches Doctor Doom!",
            headline = "SPIDER-MAN VS DOOM",
            surroundings = "comic city rooftop",
            animation = MotionPreset.POP_IN,
            startMs = 0L,
            endMs = 4000L,
            words = emptyList(),
            assets = emptyList(),
            sourceCitation = "Comic: Spidey #4",
            guidedComicPanelPan = true
        )
        assertEquals("COMIC: SPIDEY #4", com.sarim.smotion.render.ComicAndMangaOverlaysRenderer.inferComicNarratorBoxLabel(comicScene))
        assertTrue(com.sarim.smotion.ai.VoxDirectorPlaybook.CRAFT_TRAINING_PROMPT.contains("COMIC STORYTELLER MODE"))

        val directed = com.sarim.smotion.ai.VoxDirectorPlaybook.directEntireTimelineWithScriptAi(
            listOf(comicScene),
            "After Spider-Man decides to take a day off in this Marvel comic story, he punches Doctor Doom."
        )
        assertEquals(com.sarim.smotion.model.SceneSfxCue.COMIC_PUNCH_IMPACT, directed[0].sfxCue)
    }

    @Test
    fun v145InferPaperStyleReturnsCleanComicStyleForComicDomain() {
        val comicStyle = com.sarim.smotion.ai.VoxDirectorPlaybook.inferPaperStyleForScript(
            line = "Spider-Man punches Doctor Doom in New York City!",
            headline = "SPIDER-MAN VS DOOM",
            overlayKey = "none",
            boardSurface = "none",
            sceneIndex = 0,
            totalScenes = 6,
            scriptDomain = com.sarim.smotion.ai.ScriptSemanticDirector.ScriptDomain.COMIC_SUPERHERO
        )
        assertFalse(comicStyle.pureCutoutMode)
        assertEquals("NONE", comicStyle.paperDioramaPreset)
        assertEquals(0, comicStyle.stopMotionFps)
        assertFalse(comicStyle.polaroidPinboardString)
        assertFalse(comicStyle.waxSealStamp)
    }

    @Test
    fun autoTemplatePresetEngineDetectsNewExplainerStyles() {
        assertEquals(
            VoxTheme.KURZGESAGT_COSMOS,
            AutoTemplatePresetEngine.detectBestTemplate("A black hole and neutron star in the galaxy.", true).theme
        )
        assertEquals(
            VoxTheme.MATH_MATRIX_3B1B,
            AutoTemplatePresetEngine.detectBestTemplate("How a transformer neural matrix and vector gradient work in calculus.", false).theme
        )
        assertEquals(
            VoxTheme.EVIDENCE_BOARD,
            AutoTemplatePresetEngine.detectBestTemplate("The FBI detective uncovered classified heist evidence and a prime suspect.", false).theme
        )
        assertEquals(
            VoxTheme.TOPO_SPOTLIGHT_MAP,
            AutoTemplatePresetEngine.detectBestTemplate("Geopolitics of the shipping strait, oil canal, and border territory map.", false).theme
        )
        assertEquals(
            VoxTheme.INDUSTRIAL_GLITCH_HUD,
            AutoTemplatePresetEngine.detectBestTemplate("How a silicon GPU chip and semiconductor server power AI robots.", true).theme
        )
    }

    @Test
    fun v1630StepUpgradeShowcaseEnumsResolveCleanly() {
        assertEquals(VoxGraphicOverlay.STEP_PROGRESS_HUD, VoxGraphicOverlay.fromKey("step_progress_hud"))
        assertEquals(SceneTransitionType.GLOWING_LASER_WIPE, SceneTransitionType.fromKey("glowing_laser_wipe"))
        assertEquals(SceneTransitionType.BEFORE_AFTER_SPLIT_COMPARE, SceneTransitionType.fromKey("before_after_split_compare"))
        assertEquals(com.sarim.smotion.model.SceneParticlePreset.CHERRY_PETALS, com.sarim.smotion.model.SceneParticlePreset.fromKey("cherry_petals"))
        assertEquals(com.sarim.smotion.model.SceneParticlePreset.FIREFLIES_GLOW, com.sarim.smotion.model.SceneParticlePreset.fromKey("fireflies_glow"))
        assertEquals(com.sarim.smotion.model.SceneVfxPreset.VOLUMETRIC_GOD_RAYS, com.sarim.smotion.model.SceneVfxPreset.fromKey("volumetric_god_rays"))
        assertEquals(com.sarim.smotion.model.SceneVfxPreset.CINEMATIC_BLOOM_FINISH, com.sarim.smotion.model.SceneVfxPreset.fromKey("cinematic_bloom_finish"))
        val preset = com.sarim.smotion.model.EpisodeStylePreset.STEP_UPGRADE_SHOWCASE
        assertEquals("step_upgrade_showcase", preset.key)
        assertEquals(SceneTransitionType.GLOWING_LASER_WIPE, preset.primaryTransition)
        assertFalse(preset.paperFoleyEnabled)
    }

    @Test
    fun v1631NarratorAutoPausesAtDashCommaAndLongPivots() {
        val parsed = com.sarim.smotion.audio.LocalNeuralVoiceEngine.parseScriptIntoExpressiveSentences(
            "Look at your hand right now — you think you see it live, yet your brain shows an 80-millisecond-old recording."
        )
        assertEquals(1, parsed.size)
        val clauses = parsed.first().clauses
        assertTrue("Expected >= 3 expressive clauses with pauses", clauses.size >= 3)
        assertTrue("Em-dash clause should have >= 400ms pause", clauses[0].trailingPauseMs >= 400)
        assertTrue("Comma clause should have >= 230ms pause", clauses[1].trailingPauseMs >= 230)
        assertTrue("Hyphenated number should be smoothed for speech", clauses.last().text.contains("80 millisecond old"))
    }

    @Test
    fun v1640EveryWordAutoMatchesAllAvailableAssetsWithoutCaps() {
        val line = "Look at your hand right now, your brain shows an 80-millisecond-old recording on a ticking clock signal."
        val words = line.split(Regex("\\s+")).mapIndexed { idx, w ->
            CaptionWord(word = w, startMs = idx * 350L, endMs = (idx + 1) * 350L)
        }
        val scene = SceneBeat(
            id = 1,
            line = line,
            headline = "80MS DELAY",
            surroundings = "studio",
            animation = MotionPreset.POP_IN,
            startMs = 0L,
            endMs = words.last().endMs + 400L,
            words = words,
            assets = listOf(
                AssetRequirement(
                    assetId = "s1_bg",
                    sceneId = 1,
                    role = AssetRole.BACKGROUND,
                    promptToUser = "background"
                )
            )
        )
        val projectAssets = listOf(
            VaultAsset("h1", "01 Hand", AssetRole.MAIN_SUBJECT, "file:///tmp/s01_hero_01_hand.png", MediaKind.IMAGE, listOf("s1", "scene_1", "hand"), addedAtMs = 0L),
            VaultAsset("h2", "02 Brain", AssetRole.MAIN_SUBJECT, "file:///tmp/s01_hero_02_brain.png", MediaKind.IMAGE, listOf("s1", "scene_1", "brain"), addedAtMs = 0L),
            VaultAsset("h3", "Recording", AssetRole.MAIN_SUBJECT, "file:///tmp/recording.png", MediaKind.IMAGE, listOf("recording"), addedAtMs = 0L),
            VaultAsset("h4", "Clock", AssetRole.MAIN_SUBJECT, "file:///tmp/clock.png", MediaKind.IMAGE, listOf("clock"), addedAtMs = 0L),
            VaultAsset("p1", "01 80ms", AssetRole.PROP_OVERLAY, "file:///tmp/s01_prop_01_80ms.gif", MediaKind.GIF, listOf("s1", "scene_1", "80ms"), addedAtMs = 0L)
        )
        val vaultAssets = listOf(
            VaultAsset("vp1", "Signal", AssetRole.PROP_OVERLAY, "file:///tmp/signal.png", MediaKind.IMAGE, listOf("signal"), addedAtMs = 0L),
            VaultAsset("vh1", "Ticking", AssetRole.MAIN_SUBJECT, "file:///tmp/ticking.png", MediaKind.IMAGE, listOf("ticking"), addedAtMs = 0L)
        )

        val heroes = com.sarim.smotion.storage.ProjectAssetsPackStore.matchAllHeroesForScene(
            projectAssets = projectAssets,
            vaultAssets = vaultAssets,
            scene = scene,
            sceneNumber = 1
        )
        val props = com.sarim.smotion.storage.ProjectAssetsPackStore.matchAllNarrationGifsAndPropsForScene(
            projectAssets = projectAssets,
            vaultGifs = vaultAssets,
            scene = scene,
            sceneNumber = 1
        )
        val heroLabels = heroes.map { it.label.lowercase() }
        val propLabels = props.map { it.label.lowercase() }
        assertEquals("Expected all 5 matching heroes (2 scene-tagged + 3 word-matched incl. Vault)", 5, heroes.size)
        assertTrue(heroLabels.any { it.contains("hand") })
        assertTrue(heroLabels.any { it.contains("brain") })
        assertTrue(heroLabels.any { it.contains("recording") })
        assertTrue(heroLabels.any { it.contains("clock") })
        assertTrue(heroLabels.any { it.contains("ticking") })

        assertEquals("Expected both props (1 GIF + 1 static Vault PNG)", 2, props.size)
        assertTrue(propLabels.any { it.contains("80ms") })
        assertTrue(propLabels.any { it.contains("signal") })

        // Verify hyphenated compound "80-millisecond-old" snaps the 80ms prop right to word index 10 (3500ms)
        val prop80ms = props.first { it.label.lowercase().contains("80ms") }
        val delay80ms = com.sarim.smotion.storage.ProjectAssetsPackStore.computeSpokenWordEnterDelayMs(prop80ms, scene)
        assertEquals(3500L, delay80ms)
    }

    @Test
    fun v1650RustCoreBridgeAndFallbackWorkSafelyOnJvm() {
        val info = com.sarim.smotion.nativecore.SmotionRustCore.engineInfo()
        assertTrue(info.isNotBlank())
        val voice = FloatArray(512) { idx -> if (idx in 100..300) 0.8f else 0f }
        val bgm = FloatArray(512) { 0.5f }
        val mixed = com.sarim.smotion.nativecore.SmotionRustCore.mixAndSoftClipPcm(
            voice = voice,
            bgm = bgm,
            voiceGain = 1.0f,
            bgmGain = 0.4f,
            duckAmount = 0.6f
        )
        assertEquals(512, mixed.size)
        // Silent voice section should preserve BGM level; active voice section stays safely soft-clipped
        assertTrue(mixed[20] > 3000)
        assertTrue(mixed[250] in 15000..32767)
    }
}
