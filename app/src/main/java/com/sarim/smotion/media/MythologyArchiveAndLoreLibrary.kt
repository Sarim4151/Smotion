package com.sarim.smotion.media

import com.sarim.smotion.model.FreeMediaCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * v9.4 100% Free, Keyless Mythology Museum Archives & Offline Lore Encyclopedia:
 * - Art Institute of Chicago Open Access API (50,000+ CC0 public-domain classical & myth artworks — no key)
 * - Cleveland Museum of Art Open Access API (37,000+ CC0 high-res sculptures, relics & paintings — no key)
 * - Offline Curated Mythology Encyclopedia (Greek, Norse, Hindu, Egyptian, Mesopotamian, Japanese)
 *   with Pantheon Family Trees, Realms Maps, Ancient Script Etymology, Parallel-Culture Archetypes,
 *   and 3-Act "Myth vs. Real Science/History" Script Templates.
 */
object MythologyArchiveAndLoreLibrary {

    enum class Pantheon(val label: String) {
        GREEK("Greek"),
        NORSE("Norse"),
        HINDU("Hindu"),
        EGYPTIAN("Egyptian"),
        MESOPOTAMIAN("Mesopotamian"),
        JAPANESE("Japanese")
    }

    data class MythLoreEntry(
        val pantheon: Pantheon,
        val name: String,
        val ancientScript: String,
        val etymology: String,
        val realm: String,
        val weaponOrSymbol: String,
        val familyTreeSpec: String,
        val realmsSpec: String,
        val parallelCultureSpec: String,
        val prophecyQuote: String,
        val relicVsSpec: String,
        val mythVsScienceScript: String
    )

    val LORE_ENTRIES: List<MythLoreEntry> = listOf(
        MythLoreEntry(
            pantheon = Pantheon.GREEK,
            name = "Tartarus & Hades",
            ancientScript = "ΤΑΡΤΑΡΟΣ",
            etymology = "The Primordial Abyss Beneath Hades",
            realm = "Deep Underworld / Tartarus",
            weaponOrSymbol = "Bident & Helm of Darkness",
            familyTreeSpec = "Chaos > Cronus & Rhea > Zeus, Poseidon, Hades",
            realmsSpec = "Mount Olympus | Mortal World | Underworld | Tartarus",
            parallelCultureSpec = "Greek: Hades | Norse: Hel | Egyptian: Osiris",
            prophecyQuote = "As far beneath Hades as Heaven is above Earth — Hesiod, Theogony",
            relicVsSpec = "Zeus's Thunderbolt vs Poseidon's Trident",
            mythVsScienceScript = "ACT I — WHAT: In Greek mythology, Tartarus was not just the underworld — it was a bottomless primordial prison beneath Hades where the Titans were chained in eternal darkness.\nACT II — IF: What if ancient Greeks inspired Tartarus from real geological terrors? Deep volcanic fissures, toxic sulfur vents in the Mediterranean, and subterranean sinkholes terrified early travelers.\nACT III — WHY: Why do abyss myths appear in nearly every ancient culture? Because humans instinctively map fear of the unknown onto the deepest places beneath our feet."
        ),
        MythLoreEntry(
            pantheon = Pantheon.NORSE,
            name = "Odin & Ragnarök",
            ancientScript = "ᛟᛞᛁᚾ",
            etymology = "Master of Fury, Wisdom & Runes",
            realm = "Asgard / Yggdrasil",
            weaponOrSymbol = "Gungnir Spear & Ravens Huginn/Muninn",
            familyTreeSpec = "Ymir > Borr > Odin > Thor, Baldr, Vidar",
            realmsSpec = "Asgard | Midgard | Jotunheim | Helheim",
            parallelCultureSpec = "Norse: Thor | Greek: Zeus | Hindu: Indra",
            prophecyQuote = "Axe-time, sword-time, shields are splintered — Völuspá, Poetic Edda",
            relicVsSpec = "Mjölnir Hammer vs Gungnir Spear",
            mythVsScienceScript = "ACT I — WHAT: Norse mythology foretold Fimbulwinter — three consecutive summers with no sun, plunging the world into Ragnarök.\nACT II — IF: What if Fimbulwinter actually happened? Ice-core and tree-ring studies point to the volcanic winter of 536 CE, when massive eruptions darkened European skies for 18 months.\nACT III — WHY: Why did oral myths preserve a climate catastrophe for centuries? Because storytelling was humanity's earliest memory bank."
        ),
        MythLoreEntry(
            pantheon = Pantheon.HINDU,
            name = "Shiva & The Cosmic Dance",
            ancientScript = "शिव",
            etymology = "The Auspicious Transformer",
            realm = "Mount Kailash / Cosmic Cycle",
            weaponOrSymbol = "Trishula Trident & Damaru Drum",
            familyTreeSpec = "Trimurti > Brahma, Vishnu, Shiva > Ganesha, Kartikeya",
            realmsSpec = "Swarga | Prithvi | Patala | Cosmic Void",
            parallelCultureSpec = "Hindu: Manu Flood | Sumerian: Gilgamesh | Greek: Deucalion",
            prophecyQuote = "Through the Tandava, creation and dissolution move in one eternal rhythm.",
            relicVsSpec = "Brahmastra vs Sudarshana Chakra",
            mythVsScienceScript = "ACT I — WHAT: Ancient Hindu cosmology described vast cycles of creation and dissolution lasting billions of years — astonishingly close to modern cosmological timescales.\nACT II — IF: What if ancient thinkers intuited cyclical time from astronomy and nature's repeating patterns, long before telescopes existed?\nACT III — WHY: Why is a statue of Nataraja standing outside CERN today? Because the dance of subatomic particles mirrors the ancient metaphor of cosmic creation and annihilation."
        ),
        MythLoreEntry(
            pantheon = Pantheon.EGYPTIAN,
            name = "Anubis & The Weighing of the Heart",
            ancientScript = "𓇋𓈖𓊪𓅱",
            etymology = "Guardian of the Scales & Duat",
            realm = "Duat / Hall of Two Truths",
            weaponOrSymbol = "Feather of Ma'at & Golden Scales",
            familyTreeSpec = "Ra > Geb & Nut > Osiris, Isis, Set, Anubis",
            realmsSpec = "Duat Gates | Hall of Ma'at | Field of Reeds | Ammit's Pit",
            parallelCultureSpec = "Egyptian: Anubis | Greek: Hermes | Norse: Valkyries",
            prophecyQuote = "My heart shall not speak falsely against me before the Lord of the Scales — Book of the Dead",
            relicVsSpec = "Ankh of Life vs Was Scepter",
            mythVsScienceScript = "ACT I — WHAT: In ancient Egypt, every soul faced Anubis in the Hall of Two Truths, where their heart was weighed against the feather of Ma'at.\nACT II — IF: What if mummification and Book of the Dead rituals also taught Egyptians the earliest empirical human anatomy and preservation chemistry?\nACT III — WHY: Why did the scales of justice survive 4,000 years into modern courtrooms? Because the symbol of balanced truth is universal."
        ),
        MythLoreEntry(
            pantheon = Pantheon.MESOPOTAMIAN,
            name = "Gilgamesh & The Great Flood",
            ancientScript = "𒄑𒂆𒈦",
            etymology = "King of Uruk, Seeker of Immortality",
            realm = "Ancient Sumer / Uruk",
            weaponOrSymbol = "Cuneiform Tablets & Cedar Axe",
            familyTreeSpec = "Anu > Enlil & Enki > Utnapishtim, Gilgamesh",
            realmsSpec = "Heavens of Anu | Uruk | Cedar Forest | Kur Underworld",
            parallelCultureSpec = "Sumerian: Utnapishtim | Hindu: Manu | Greek: Deucalion",
            prophecyQuote = "The life that you seek you will never find; when the gods created mankind, death they allotted — Epic of Gilgamesh",
            relicVsSpec = "Gilgamesh vs Humbaba",
            mythVsScienceScript = "ACT I — WHAT: Carved on clay tablets 4,000 years ago, the Epic of Gilgamesh is humanity's oldest surviving story — and it describes a catastrophic Great Flood.\nACT II — IF: What if archaeological flood layers in ancient Ur and the post-Ice-Age Black Sea deluge sparked flood legends across Eurasia?\nACT III — WHY: Why do separate civilizations tell nearly identical flood myths? Because early cities were built on river plains where mega-floods meant the end of the known world."
        ),
        MythLoreEntry(
            pantheon = Pantheon.JAPANESE,
            name = "Amaterasu & The Cave of Darkness",
            ancientScript = "天照大神",
            etymology = "Shining Across Heaven",
            realm = "Takamagahara (High Plain of Heaven)",
            weaponOrSymbol = "Yata no Kagami Mirror & Kusanagi Sword",
            familyTreeSpec = "Izanagi & Izanami > Amaterasu, Tsukuyomi, Susanoo",
            realmsSpec = "Takamagahara | Ashihara no Nakatsukuni | Yomi",
            parallelCultureSpec = "Japanese: Amaterasu | Egyptian: Ra | Greek: Apollo",
            prophecyQuote = "When the Sun Goddess sealed the stone cave, all of heaven and earth fell into eternal night — Kojiki",
            relicVsSpec = "Kusanagi Sword vs Yata no Kagami Mirror",
            mythVsScienceScript = "ACT I — WHAT: In Japanese mythology, the Sun Goddess Amaterasu hid inside a rocky cave, plunging the entire world into total darkness.\nACT II — IF: What if the myth of the hidden sun recorded a real total solar eclipse witnessed over ancient Japan?\nACT III — WHY: Why do solar eclipse myths appear from Kyoto to Athens? Because watching midday turn to midnight left an unforgettable imprint on human storytelling."
        )
    )

    fun entryFor(pantheon: Pantheon): MythLoreEntry =
        LORE_ENTRIES.firstOrNull { it.pantheon == pantheon } ?: LORE_ENTRIES.first()

    private fun httpGetText(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 9000
                readTimeout = 10000
                setRequestProperty("User-Agent", "SmotionDocumentaryStudio/9.4 (Android; Educational)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    /**
     * Art Institute of Chicago Open Access API (100% free, no key, CC0 public-domain artworks).
     */
    suspend fun searchArtInstituteChicago(query: String, limit: Int = 5): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        if (q.isBlank()) return@withContext emptyList()
        val url = "https://api.artic.edu/api/v1/artworks/search?q=$q&query%5Bterm%5D%5Bis_public_domain%5D=true&fields=id,title,artist_display,image_id&limit=$limit"
        val raw = httpGetText(url) ?: return@withContext emptyList()
        val out = mutableListOf<FreeMediaCandidate>()
        try {
            val data = JSONObject(raw).optJSONArray("data") ?: return@withContext emptyList()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val imageId = obj.optString("image_id", "").trim()
                val title = obj.optString("title", "").trim()
                if (imageId.isNotBlank() && title.isNotBlank()) {
                    val iiifUrl = "https://www.artic.edu/iiif/2/$imageId/full/843,/0/default.jpg"
                    out += FreeMediaCandidate(
                        id = "artic_${obj.optInt("id", i)}",
                        title = title,
                        sourceName = "Art Institute of Chicago",
                        licenseLabel = "CC0 Public Domain",
                        downloadUrl = iiifUrl
                    )
                }
            }
        } catch (_: Throwable) {
        }
        out
    }

    /**
     * Cleveland Museum of Art Open Access API (100% free, no key, CC0 high-res sculptures & paintings).
     */
    suspend fun searchClevelandMuseum(query: String, limit: Int = 5): List<FreeMediaCandidate> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        if (q.isBlank()) return@withContext emptyList()
        val url = "https://openaccess-api.clevelandart.org/api/artworks/?q=$q&cc0=1&has_image=1&limit=$limit"
        val raw = httpGetText(url) ?: return@withContext emptyList()
        val out = mutableListOf<FreeMediaCandidate>()
        try {
            val data = JSONObject(raw).optJSONArray("data") ?: return@withContext emptyList()
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val webUrl = obj.optJSONObject("images")?.optJSONObject("web")?.optString("url", "").orEmpty().trim()
                if (webUrl.isNotBlank() && title.isNotBlank()) {
                    out += FreeMediaCandidate(
                        id = "cma_${obj.optInt("id", i)}",
                        title = title,
                        sourceName = "Cleveland Museum of Art",
                        licenseLabel = "CC0 Public Domain",
                        downloadUrl = webUrl
                    )
                }
            }
        } catch (_: Throwable) {
        }
        out
    }
}
