package com.gympro.app.data.media

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

/**
 * Resolves a matching RepDB free-tier exercise illustration by exact normalized English name.
 * RepDB's free set contains still illustrations, not real photographs or exercise videos.
 * The dataset requires visible attribution; see the exercise detail screen.
 */
object RepDbImageCatalog {
    private const val DATA_URL = "https://exercise-dataset.com/exercises.json"
    private const val IMAGE_BASE = "https://exercise-dataset.com/"
    private const val CACHE_FILE = "repdb_exercises_v1.json"
    @Volatile private var cached: JSONObject? = null
    private val lock = Any()

    suspend fun illustrationUrl(context: Context, exerciseName: String): String? = withContext(Dispatchers.IO) {
        val root = cached ?: synchronized(lock) { cached } ?: loadRoot(context) ?: return@withContext null
        val wanted = normalize(exerciseName)
        val rows = root.optJSONArray("exercises") ?: return@withContext null
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val name = normalize(row.optString("name_en"))
            if (name != wanted) continue
            val images = row.optJSONObject("images")?.optJSONObject("flat") ?: return@withContext null
            val relative = sequenceOf("peak", "main", "start").mapNotNull { key ->
                images.optString(key).takeIf { it.isNotBlank() && it != "null" }
            }.firstOrNull() ?: return@withContext null
            return@withContext if (relative.startsWith("https://")) relative else IMAGE_BASE + relative.trimStart('/')
        }
        null
    }

    private fun loadRoot(context: Context): JSONObject? {
        synchronized(lock) {
            cached?.let { return it }
            val cache = File(context.filesDir, CACHE_FILE)
            val fromDisk = runCatching { if (cache.exists()) JSONObject(cache.readText()) else null }.getOrNull()
            if (fromDisk != null) {
                cached = fromDisk
                return fromDisk
            }
            val connection = (URL(DATA_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 12_000
                readTimeout = 18_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "GymPro-Android/1.0")
            }
            return try {
                connection.connect()
                if (connection.responseCode !in 200..299) return null
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val parsed = JSONObject(body)
                runCatching { cache.writeText(body) }
                cached = parsed
                parsed
            } catch (_: Exception) {
                null
            } finally {
                connection.disconnect()
            }
        }
    }

    private fun normalize(value: String): String = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace("\\p{Mn}+".toRegex(), "")
        .lowercase()
        .replace("[^a-z0-9]+".toRegex(), "")
}
