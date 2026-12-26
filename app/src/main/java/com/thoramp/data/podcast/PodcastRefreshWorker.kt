package com.thoramp.data.podcast

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.thoramp.data.ThorDatabase
import com.thoramp.data.stream.HttpTextFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/** Background podcast refresh; only scheduled when the user enables auto-refresh. */
class PodcastRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            val dao = ThorDatabase.getInstance(applicationContext).thorDao()
            val feeds = dao.getPodcastFeeds()
            if (feeds.isEmpty()) return@runCatching
            val fetcher = HttpTextFetcher()
            val parser = com.thoramp.data.podcast.PodcastFeedParser
            val queue = dao.getQueueOnce().map { it.toTrack() }.toMutableList()
            val knownUris = queue.map { it.uri }.toMutableSet()

            for (feed in feeds) {
                runCatching {
                    val fetched = fetcher.fetchFeed(feed.feedUrl, feed.etag, feed.lastModified)
                    if (fetched.notModified) return@runCatching
                    val parsed = parser.parse(fetched.body, feed.feedUrl)
                    parsed.episodes.forEach { episode ->
                        val track = episode.toPodcastTrack(feed.feedUrl, parsed.title, parsed.artworkUrl)
                        if (knownUris.add(track.uri)) queue.add(track)
                    }
                    dao.upsertPodcastFeed(
                        feed.copy(
                            title = parsed.title,
                            author = parsed.author,
                            artworkUrl = parsed.artworkUrl,
                            description = parsed.description,
                            etag = fetched.etag,
                            lastModified = fetched.lastModified,
                            lastFetched = System.currentTimeMillis()
                        )
                    )
                }
            }
            dao.replaceQueue(queue)
        }
        Result.success()
    }

    companion object {
        const val UNIQUE_NAME = "thoramp-podcast-refresh"
    }
}

object PodcastRefreshScheduler {
    fun setEnabled(context: Context, enabled: Boolean) {
        val manager = WorkManager.getInstance(context)
        if (!enabled) {
            manager.cancelUniqueWork(PodcastRefreshWorker.UNIQUE_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<PodcastRefreshWorker>(24, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .build()
        manager.enqueueUniquePeriodicWork(
            PodcastRefreshWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }
}
