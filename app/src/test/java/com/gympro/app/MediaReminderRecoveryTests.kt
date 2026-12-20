package com.gympro.app

import com.gympro.app.data.media.CatalogVideo
import com.gympro.app.data.media.VideoCatalog
import com.gympro.app.domain.logic.*
import com.gympro.app.domain.model.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class VideoSourcePolicyTest {
    @Test fun onlyHttpsIsAccepted() {
        assertTrue(VideoSourcePolicy.isAllowed("https://videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("http://videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("file:///sdcard/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("javascript:alert(1)", null))
        assertFalse(VideoSourcePolicy.isAllowed("https://user:pw@videos.example.org/a.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("https://videos.example.org/a b.mp4", null))
        assertFalse(VideoSourcePolicy.isAllowed("", null))
        assertFalse(VideoSourcePolicy.isAllowed(null, null))
    }

    @Test fun hostAllowListMatchesHostAndSubdomainsOnly() {
        val hosts = setOf("cdn.example.org")
        assertTrue(VideoSourcePolicy.isAllowed("https://cdn.example.org/a.mp4", hosts))
        assertTrue(VideoSourcePolicy.isAllowed("https://eu.cdn.example.org/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://notcdn.example.org/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://cdn.example.org.evil.com/a.mp4", hosts))
        assertFalse(VideoSourcePolicy.isAllowed("https://cdn.example.org/a.mp4", emptySet()))
    }

    @Test fun qualityOptionsContainOnlyWhatTheSourceOffers() {
        assertEquals(listOf(720, 1080), VideoSourcePolicy.standardQualities(listOf(1080, 720, 240)))
        assertEquals(emptyList<Int>(), VideoSourcePolicy.standardQualities(listOf(240, 540)))
    }
}

class VideoCatalogTest {
    private val json = """
        {"allowedHosts":["cdn.example.org"],"videos":[
          {"exerciseSlug":"bench-press","url":"https://cdn.example.org/b.mp4","thumbnail":"https://cdn.example.org/b.jpg","title":"Bench","durationSec":45},
          {"exerciseSlug":"squat","url":"http://cdn.example.org/s.mp4"},
          {"exerciseSlug":"deadlift","url":"https://other.example.net/d.mp4"},
          {"exerciseSlug":"","url":"https://cdn.example.org/x.mp4"}
        ]}
    """.trimIndent()

    @Test fun invalidEntriesAreDropped() {
        val valid = VideoCatalog.parse(json).validVideos()
        assertEquals(listOf("bench-press"), valid.map { it.exerciseSlug })
        assertEquals(45L, valid.first().durationSec)
    }

    @Test fun mediaKeyIsStableAndChangesWithTheUrl() {
        val a = CatalogVideo("bench-press", "https://cdn.example.org/b.mp4", null, null, null, null)
        assertEquals(a.mediaKey, a.copy().mediaKey)
        assertNotEquals(a.mediaKey, a.copy(url = "https://cdn.example.org/b2.mp4").mediaKey)
        assertTrue(a.mediaKey.startsWith("catalog:bench-press:"))
    }

    /** Every shipped catalog entry must be HTTPS on an allowed host and carry attribution; nothing may be silently dropped by the source policy. */
    @Test fun shippedCatalogEntriesAllPassTheSourcePolicy() {
        val file = listOf("src/main/assets/video_sources.json", "app/src/main/assets/video_sources.json").map(::File).first { it.exists() }
        val catalog = VideoCatalog.parse(file.readText())
        assertEquals(catalog.videos.size, catalog.validVideos().size)
        assertTrue(catalog.videos.all { !it.attribution.isNullOrBlank() })
    }
}
