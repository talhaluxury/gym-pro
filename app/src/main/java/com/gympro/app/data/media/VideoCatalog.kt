package com.gympro.app.data.media

import android.content.Context
import androidx.room.withTransaction
import com.gympro.app.data.local.dao.ExerciseDao
import com.gympro.app.data.local.dao.ExerciseMediaDao
import com.gympro.app.data.local.database.GymProDatabase
import com.gympro.app.data.local.entity.ExerciseMediaEntity
import com.gympro.app.domain.logic.MatchCandidate
import com.gympro.app.domain.logic.VideoMatcher
import com.gympro.app.domain.logic.VideoSourcePolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class CatalogVideo(
    val exerciseSlug: String,
    val url: String,
    val thumbnail: String?,
    val title: String?,
    val durationSec: Long?,
    val attribution: String?,
    /** Optional: name the exercise instead of (or as well as) the slug; resolved by [com.gympro.app.domain.logic.VideoMatcher]. */
    val exerciseName: String? = null,
    /** Optional MuscleGroup key (e.g. "BICEPS") that narrows [exerciseName] matching. */
    val muscleGroup: String? = null
) {
    /** Stable key: changing the URL creates a new entry (and retires the old one together with its download). */
    val mediaKey: String get() = "catalog:$exerciseSlug:" + MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(8)
}

/**
 * The authorized video sources, read from assets/video_sources.json. The file ships EMPTY: no video URL is invented or scraped.
 * Add entries only for videos you own or are licensed to stream and download; hosts must also be listed in "allowedHosts".
 */
data class VideoCatalog(val allowedHosts: Set<String>, val videos: List<CatalogVideo>) {
    /** Entries that pass the source policy: HTTPS, an allowed host, and an optional HTTPS thumbnail. */
    fun validVideos(): List<CatalogVideo> = videos.filter {
        VideoSourcePolicy.isAllowed(it.url, allowedHosts) && (it.thumbnail == null || VideoSourcePolicy.isAllowed(it.thumbnail, null))
    }

    companion object {
        fun parse(json: String): VideoCatalog {
            val root = JSONObject(json)
            val hosts = root.optJSONArray("allowedHosts")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().toSet()
            val array = root.optJSONArray("videos")
            val videos = if (array == null) emptyList() else (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val slug = o.optString("exerciseSlug").trim()
                val name = o.optString("exerciseName").trim().ifEmpty { null }
                val url = o.optString("url").trim()
                if ((slug.isEmpty() && name == null) || url.isEmpty()) return@mapNotNull null
                CatalogVideo(
                    exerciseSlug = slug, url = url,
                    thumbnail = o.optString("thumbnail").trim().ifEmpty { null },
                    title = o.optString("title").trim().ifEmpty { null },
                    durationSec = if (o.has("durationSec")) o.optLong("durationSec").takeIf { it > 0 } else null,
                    attribution = o.optString("attribution").trim().ifEmpty { null },
                    exerciseName = name,
                    muscleGroup = o.optString("muscleGroup").trim().uppercase().ifEmpty { null }
                )
            }
            return VideoCatalog(hosts, videos)
        }
    }
}

/** Copies the catalog into `exercise_media` (idempotent, keyed by [CatalogVideo.mediaKey]); never touches user-attached links. */
@Singleton
class VideoCatalogSyncer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: GymProDatabase,
    private val mediaDao: ExerciseMediaDao,
    private val exerciseDao: ExerciseDao
) {
    /** Returns the media keys that are no longer in the catalog (their downloads should be removed by the caller). */
    suspend fun sync(): List<String> {
        val json = try { context.assets.open(ASSET).bufferedReader().use { it.readText() } } catch (_: IOException) { return emptyList() }
        val catalog = runCatching { VideoCatalog.parse(json) }.getOrNull() ?: return emptyList()
        val wanted = catalog.validVideos()
        return db.withTransaction {
            val keep = HashSet<String>()
            val candidates = if (wanted.none { it.exerciseSlug.isEmpty() }) emptyList() else
                exerciseDao.getAll().mapNotNull { e -> e.slug?.let { MatchCandidate(it, e.name, e.nameUr, e.muscleGroup) } }
            for (entry in wanted) {
                // Entries that only name an exercise are matched exactly and unambiguously, or skipped (never guessed).
                val slug = if (entry.exerciseSlug.isNotEmpty()) entry.exerciseSlug
                else VideoMatcher.resolve(entry.exerciseName.orEmpty(), entry.muscleGroup, candidates)
                if (slug == null) continue
                val v = if (slug == entry.exerciseSlug) entry else entry.copy(exerciseSlug = slug)
                val exercise = exerciseDao.getBySlug(v.exerciseSlug) ?: continue
                keep += v.mediaKey
                val existing = mediaDao.getByKey(v.mediaKey)
                val entity = ExerciseMediaEntity(
                    id = existing?.id ?: 0, mediaKey = v.mediaKey, exerciseId = exercise.id, title = v.title, videoUrl = v.url,
                    thumbnailUrl = v.thumbnail, durationMs = v.durationSec?.times(1000), sourceType = "CATALOG",
                    attribution = v.attribution, createdAt = existing?.createdAt ?: System.currentTimeMillis()
                )
                if (existing == null) mediaDao.insert(entity) else mediaDao.update(entity)
            }
            val stale = mediaDao.getCatalogEntries().filter { it.mediaKey !in keep }
            stale.forEach { mediaDao.deleteById(it.id) }
            stale.map { it.mediaKey }
        }
    }

    companion object { const val ASSET = "video_sources.json" }
}
