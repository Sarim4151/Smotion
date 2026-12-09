package com.sarim.smotion.ai

import android.content.Context
import com.sarim.smotion.model.DirectorLesson
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Persists corrections and preferences the user teaches Smotion when fixing scenes,
 * so the local AI learns from its mistakes across scenes and future projects.
 */
class DirectorMemoryStore(context: Context) {

    private val prefs = context.getSharedPreferences("smotion_director_memory", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun loadLessons(): List<DirectorLesson> {
        val raw = prefs.getString(KEY_LESSONS, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<DirectorLesson>>(raw)
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun addLesson(ruleText: String): List<DirectorLesson> {
        val trimmed = ruleText.trim()
        if (trimmed.isEmpty()) return loadLessons()
        val current = loadLessons().toMutableList()
        if (current.none { it.ruleText.equals(trimmed, ignoreCase = true) }) {
            current.add(0, DirectorLesson(ruleText = trimmed))
        }
        val capped = current.take(20)
        saveLessons(capped)
        return capped
    }

    fun removeLesson(id: Long): List<DirectorLesson> {
        val updated = loadLessons().filterNot { it.id == id }
        saveLessons(updated)
        return updated
    }

    fun clearAll(): List<DirectorLesson> {
        prefs.edit().remove(KEY_LESSONS).apply()
        return emptyList()
    }

    private fun saveLessons(lessons: List<DirectorLesson>) {
        prefs.edit().putString(KEY_LESSONS, json.encodeToString(lessons)).apply()
    }

    companion object {
        private const val KEY_LESSONS = "director_lessons_v2"
    }
}
