package com.sarim.smotion.media

import android.content.Context
import com.sarim.smotion.model.AssetRole
import com.sarim.smotion.model.VaultAsset

/**
 * v10.5 Starter Paper Pack: named, script-matchable vintage cutouts (CC0 / Public Domain only,
 * fetched from Openverse — mostly rawpixel's public-domain engravings & botanical plates).
 * Each item is saved into the Asset Vault as "Starter • <name>" so the Auto-Pilot can identify it
 * from the script: any scene whose line/prompt mentions one of the item's keys gets that cutout.
 */
object StarterPaperPack {

    data class Item(val name: String, val query: String, val keys: List<String>)

    const val LABEL_PREFIX = "Starter • "
    private const val PREFS = "smotion_starter_pack_v105"

    private fun item(name: String, query: String, vararg keys: String) = Item(name, query, listOf(name) + keys)

    val ITEMS: List<Item> = listOf(
        // People & roles
        item("scientist", "scientist portrait vintage engraving", "science", "inventor", "chemist", "physicist", "researcher"),
        item("astronomer", "astronomer telescope vintage engraving", "astronomy", "galileo", "copernicus", "stargazer"),
        item("philosopher", "greek philosopher vintage engraving", "socrates", "plato", "aristotle", "thinker"),
        item("doctor", "doctor physician vintage illustration", "physician", "medicine", "surgeon", "plague", "hospital"),
        item("king", "king crown portrait vintage engraving", "emperor", "monarch", "throne", "ruler", "sultan"),
        item("queen", "queen portrait vintage engraving", "empress", "princess", "cleopatra"),
        item("knight", "medieval knight armor engraving", "crusader", "armor", "medieval"),
        item("soldier", "soldier vintage illustration", "army", "troops", "warrior", "general"),
        item("samurai", "samurai japanese woodblock print", "japan", "japanese", "shogun", "ninja"),
        item("viking", "viking warrior vintage illustration", "norse", "vikings", "raider"),
        item("pharaoh", "egyptian pharaoh vintage illustration", "egypt", "egyptian", "tutankhamun", "ramses"),
        item("monk", "monk vintage illustration", "priest", "buddhist", "religion"),
        item("sailor", "sailor vintage illustration", "navy", "pirate", "captain"),
        item("explorer", "explorer expedition vintage illustration", "expedition", "adventurer", "columbus", "voyage"),
        item("farmer", "farmer peasant vintage engraving", "peasant", "harvest", "goat", "herder", "shepherd"),
        item("merchant", "merchant trader vintage illustration", "trade", "trader", "market", "silk"),
        item("woman", "victorian woman portrait engraving", "lady", "mother", "girl"),
        item("man", "victorian man portrait engraving", "gentleman", "father"),
        item("child", "child vintage illustration", "children", "kid", "boy", "baby"),
        item("crowd", "crowd of people vintage engraving", "people", "population", "society"),
        // Myths & legends
        item("zeus", "zeus jupiter vintage engraving", "jupiter", "olympus", "greek god"),
        item("poseidon", "neptune poseidon vintage engraving", "neptune", "trident", "atlantis"),
        item("odin", "odin norse god illustration", "valhalla", "allfather", "ravens"),
        item("thor", "thor norse god hammer illustration", "mjolnir", "asgard"),
        item("hercules", "hercules vintage engraving", "heracles", "labors"),
        item("medusa", "medusa gorgon vintage engraving", "gorgon", "perseus", "snakes"),
        item("dragon", "dragon vintage engraving", "dragons", "wyvern", "serpent", "beast"),
        item("minotaur", "minotaur labyrinth illustration", "labyrinth", "theseus", "crete"),
        item("anubis", "anubis egyptian god illustration", "afterlife", "mummy", "tomb"),
        item("angel", "angel vintage engraving", "heaven", "wings", "divine"),
        item("demon", "demon devil vintage engraving", "devil", "hell", "underworld", "satan"),
        // Science & body
        item("brain", "human brain anatomy vintage illustration", "mind", "neuron", "psychology", "memory", "thinking"),
        item("skeleton", "human skeleton anatomy vintage engraving", "bones", "bone", "skull"),
        item("heart", "human heart anatomy vintage illustration", "blood", "pulse", "cardiac"),
        item("eye", "human eye anatomy vintage illustration", "vision", "sight", "eyes"),
        item("telescope", "telescope vintage illustration", "observatory", "lens"),
        item("microscope", "microscope vintage illustration", "bacteria", "germs", "cells", "laboratory"),
        item("globe", "globe vintage illustration", "earth", "geography"),
        item("moon", "moon vintage illustration", "lunar", "apollo", "crater"),
        item("saturn", "saturn planet vintage illustration", "rings", "jupiter planet", "solar system", "planets"),
        item("comet", "comet vintage illustration", "asteroid", "meteor", "halley"),
        // Machines & travel
        item("ship", "sailing ship vintage engraving", "ships", "boat", "titanic", "fleet"),
        item("train", "steam locomotive vintage engraving", "railway", "locomotive", "industrial", "revolution"),
        item("balloon", "hot air balloon vintage illustration", "flight", "balloons"),
        item("airplane", "early airplane vintage illustration", "plane", "aircraft", "wright", "aviation"),
        item("clock", "pocket watch vintage illustration", "watch"),
        item("book", "old book vintage illustration", "books", "library", "scripture"),
        item("gold", "gold coins vintage illustration", "money", "coins", "treasure", "wealth", "economy"),
        // Plants & food
        item("coffee", "coffee arabica botanical vintage illustration", "caffeine", "beans", "berries", "ethiopia", "ethiopian", "cafe"),
        item("tea", "tea plant camellia botanical vintage illustration", "camellia", "leaves", "china"),
        item("flower", "flower botanical vintage illustration", "flowers", "rose", "garden", "bloom"),
        item("tree", "tree vintage illustration", "trees", "forest", "oak", "woods"),
        item("wheat", "wheat grain vintage illustration", "grain", "bread", "agriculture", "farming"),
        item("mushroom", "mushroom fungi vintage illustration", "fungi", "fungus", "spores"),
        // Animals
        item("wolf", "wolf vintage engraving", "wolves"),
        item("lion", "lion vintage engraving", "lions", "predator", "africa"),
        item("eagle", "eagle vintage engraving", "bird", "hawk", "falcon"),
        item("horse", "horse vintage engraving", "horses", "cavalry", "rider"),
        item("whale", "whale vintage illustration", "whales", "deep sea", "marine"),
        item("snake", "snake serpent vintage engraving", "snakes", "viper", "cobra", "venom"),
        item("owl", "owl vintage illustration", "owls", "wisdom"),
        item("dinosaur", "dinosaur vintage illustration", "dinosaurs", "fossil", "extinct", "jurassic"),
        item("cat", "cat vintage illustration", "cats", "kitten", "pet"),
        item("dog", "dog vintage illustration", "dogs", "puppy", "hound"),
        // Places & landmarks (used as cutout set-pieces; the paper diorama stays the background)
        item("pyramid", "egyptian pyramids vintage engraving", "pyramids", "giza", "sphinx"),
        item("colosseum", "colosseum rome vintage engraving", "rome", "roman", "gladiator", "arena"),
        item("castle", "medieval castle vintage engraving", "fortress", "kingdom", "palace"),
        item("temple", "ancient greek temple vintage engraving", "parthenon", "athens", "ruins"),
        item("volcano", "volcano eruption vintage engraving", "eruption", "lava", "vesuvius", "pompeii"),
        item("map", "antique world map", "maps", "continents", "atlas")
    )

    private fun scriptWords(text: String): Set<String> {
        val words = text.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 2 }
        return (words + words.map { it.removeSuffix("s") }).toSet()
    }

    private fun mentions(item: Item, words: Set<String>, lower: String): Boolean =
        item.keys.any { k -> if (' ' in k) lower.contains(k) else k in words }

    /** Items the script mentions (by name or synonym), in script order of first mention. */
    fun itemsForScript(script: String): List<Item> {
        val words = scriptWords(script)
        val lower = script.lowercase()
        return ITEMS.filter { mentions(it, words, lower) }
    }

    /** Best already-installed starter cutout for this scene text, or null. */
    fun matchVaultAsset(vault: List<VaultAsset>, role: AssetRole, text: String): VaultAsset? {
        if (role != AssetRole.MAIN_SUBJECT) return null
        val words = scriptWords(text)
        val lower = text.lowercase()
        val item = ITEMS.firstOrNull { mentions(it, words, lower) } ?: return null
        return vault.firstOrNull { it.label == LABEL_PREFIX + item.name }
    }

    fun installedNames(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("installed", emptySet()) ?: emptySet()

    fun markInstalled(context: Context, name: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putStringSet("installed", installedNames(context) + name).apply()
    }
}
