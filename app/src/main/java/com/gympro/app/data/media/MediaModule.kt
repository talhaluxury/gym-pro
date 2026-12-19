@file:OptIn(UnstableApi::class)

package com.gympro.app.data.media

import android.content.Context
import android.os.StatFs
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

/** [upstream] talks HTTPS (used by downloads); [playback] reads downloaded data from the cache first and streams the rest without writing to it. */
class MediaDataSources(val upstream: DataSource.Factory, val playback: DataSource.Factory)

object MediaStorage {
    /** App-specific internal storage (filesDir): other apps cannot read it, it is removed on uninstall, and it is excluded from backups. */
    const val DOWNLOAD_DIR = "video_downloads"
    /** Refuse to start a download below this much free space. */
    const val MIN_FREE_BYTES = 200L * 1024 * 1024
    /** A failure with less free space than this is reported as "storage full". */
    const val LOW_STORAGE_BYTES = 50L * 1024 * 1024

    fun dir(context: Context): File = File(context.filesDir, DOWNLOAD_DIR).also { it.mkdirs() }
    fun freeBytes(dir: File): Long = try { StatFs(dir.path).availableBytes } catch (_: Exception) { Long.MAX_VALUE }
    fun totalBytes(dir: File): Long = try { StatFs(dir.path).totalBytes } catch (_: Exception) { 0L }
}

@Module
@InstallIn(SingletonComponent::class)
object MediaModule {
    @Provides @Singleton
    fun databaseProvider(@ApplicationContext context: Context): DatabaseProvider = StandaloneDatabaseProvider(context)

    @Provides @Singleton
    fun downloadCache(@ApplicationContext context: Context, databaseProvider: DatabaseProvider): Cache =
        SimpleCache(MediaStorage.dir(context), NoOpCacheEvictor(), databaseProvider)

    @Provides @Singleton
    fun dataSources(@ApplicationContext context: Context, cache: Cache): MediaDataSources {
        val http = DefaultHttpDataSource.Factory()
            .setUserAgent("GymPro/1.0 (Android)")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(false) // HTTPS only: a redirect to plain HTTP is refused
        val upstream = DefaultDataSource.Factory(context, http)
        val playback = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null) // read-only: streaming never silently fills the download cache
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return MediaDataSources(upstream, playback)
    }
}
