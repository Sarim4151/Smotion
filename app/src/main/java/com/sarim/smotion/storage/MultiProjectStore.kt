package com.sarim.smotion.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Multi-Project Studio Shelf (100% On-Device):
 * Stores multiple named episodes/Shorts so the creator can work on several videos at once,
 * duplicate any episode as a template, switch between them in 1 tap, or delete finished ones.
 */
object MultiProjectStore {

    private const val DIR_NAME = "smotion_projects_v8"
    private const val INDEX_FILE = "projects_index.json"

    data class SavedProjectSummary(
        val id: String,
        val title: String,
        val themeName: String,
        val sceneCount: Int,
        val updatedAtMs: Long
    )

    fun listProjects(context: Context): List<SavedProjectSummary> {
        val dir = File(context.filesDir, DIR_NAME)
        val idxFile = File(dir, INDEX_FILE)
        if (!idxFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(idxFile.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        SavedProjectSummary(
                            id = o.optString("id"),
                            title = o.optString("title", "Untitled Episode"),
                            themeName = o.optString("themeName", "EDITORIAL_DARK"),
                            sceneCount = o.optInt("sceneCount", 0),
                            updatedAtMs = o.optLong("updatedAtMs", 0L)
                        )
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    fun saveProjectSnapshot(
        context: Context,
        id: String,
        title: String,
        themeName: String,
        sceneCount: Int,
        snapshotJson: String
    ): List<SavedProjectSummary> {
        val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
        val safeId = id.replace(Regex("""[^a-zA-Z0-9_-]"""), "_").ifBlank { "proj_${System.currentTimeMillis()}" }
        File(dir, "$safeId.json").writeText(snapshotJson, Charsets.UTF_8)

        val current = listProjects(context).filterNot { it.id == safeId }.toMutableList()
        current.add(
            0,
            SavedProjectSummary(
                id = safeId,
                title = title.ifBlank { "Untitled Episode" },
                themeName = themeName,
                sceneCount = sceneCount,
                updatedAtMs = System.currentTimeMillis()
            )
        )
        persistIndex(dir, current.take(40))
        return listProjects(context)
    }

    fun loadProjectSnapshot(context: Context, id: String): String? {
        val f = File(File(context.filesDir, DIR_NAME), "$id.json")
        if (!f.exists()) return null
        return runCatching { f.readText(Charsets.UTF_8) }.getOrNull()
    }

    fun duplicateProject(context: Context, id: String): List<SavedProjectSummary> {
        val raw = loadProjectSnapshot(context, id) ?: return listProjects(context)
        val orig = listProjects(context).firstOrNull { it.id == id } ?: return listProjects(context)
        val newId = "proj_${System.currentTimeMillis()}"
        val copyTitle = "${orig.title} (Copy)"
        runCatching { ProjectAssetsPackStore.copyProjectAssets(context, id, newId) }
        val safeOldId = id.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "proj_default" }
        val rewrittenRaw = runCatching {
            val rebased = raw.replace("project_packs/$safeOldId/", "project_packs/$newId/")
            val obj = JSONObject(rebased)
            obj.put("title", copyTitle)
            obj.toString()
        }.getOrDefault(raw.replace("project_packs/$safeOldId/", "project_packs/$newId/"))
        return saveProjectSnapshot(
            context = context,
            id = newId,
            title = copyTitle,
            themeName = orig.themeName,
            sceneCount = orig.sceneCount,
            snapshotJson = rewrittenRaw
        )
    }

    fun deleteProject(context: Context, id: String): List<SavedProjectSummary> {
        val dir = File(context.filesDir, DIR_NAME)
        runCatching { File(dir, "$id.json").delete() }
        val updated = listProjects(context).filterNot { it.id == id }
        if (dir.exists()) persistIndex(dir, updated)
        return updated
    }

    private fun persistIndex(dir: File, list: List<SavedProjectSummary>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("themeName", p.themeName)
                put("sceneCount", p.sceneCount)
                put("updatedAtMs", p.updatedAtMs)
            })
        }
        File(dir, INDEX_FILE).writeText(arr.toString(), Charsets.UTF_8)
    }
}
