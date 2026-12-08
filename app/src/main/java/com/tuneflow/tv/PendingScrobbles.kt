package com.tuneflow.tv

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.tuneflow.core.network.SessionStore
import com.tuneflow.core.player.ScrobbleSubmission
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val MAX_PENDING = 500
private const val BACKOFF_MINUTES = 5L
private const val WORK_NAME = "scrobble-flush"

/** The plays that could not be sent to the server, kept until it can be reached again. */
internal interface PendingScrobbles {
    fun add(submission: ScrobbleSubmission)

    fun all(): List<ScrobbleSubmission>

    fun remove(submission: ScrobbleSubmission)
}

/** Kept on the device, and sent again as soon as the network is back. */
internal class StoredPendingScrobbles(context: Context) : PendingScrobbles {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences("tuneflow_pending_scrobbles", Context.MODE_PRIVATE)
    private val lock = Any()

    override fun add(submission: ScrobbleSubmission) {
        synchronized(lock) {
            val next = (read() + submission).distinct().takeLast(MAX_PENDING)
            preferences.edit().putString(KEY, write(next)).apply()
        }
        schedule(appContext)
    }

    override fun all(): List<ScrobbleSubmission> = synchronized(lock) { read() }

    override fun remove(submission: ScrobbleSubmission) {
        synchronized(lock) {
            preferences.edit().putString(KEY, write(read() - submission)).apply()
        }
    }

    private fun write(plays: List<ScrobbleSubmission>): String =
        JSONArray(
            plays.map { play ->
                JSONObject()
                    .put("account", play.accountKey)
                    .put("track", play.trackId)
                    .put("started", play.startedAtEpochMs)
            },
        ).toString()

    private fun read(): List<ScrobbleSubmission> =
        try {
            val stored = JSONArray(preferences.getString(KEY, null) ?: "[]")
            (0 until stored.length()).map { position ->
                val play = stored.getJSONObject(position)
                ScrobbleSubmission(play.getString("account"), play.getString("track"), play.getLong("started"))
            }
        } catch (_: JSONException) {
            emptyList()
        }

    companion object {
        private const val KEY = "plays"

        /** Plans a sending for the moment the network allows it. */
        fun schedule(context: Context) {
            val request =
                OneTimeWorkRequestBuilder<ScrobbleFlushWorker>()
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_MINUTES, TimeUnit.MINUTES)
                    .build()
            WorkManager.getInstance(context).enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }
    }
}

/** Sends the plays made while the server could not be reached, also when the application is closed. */
class ScrobbleFlushWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val store = StoredPendingScrobbles(applicationContext)
        val session = SessionStore(applicationContext).sessionFlow.first()
        val reporter = NavidromeScrobbleReporter(currentSession = { session }, pending = store)
        return if (store.all().isEmpty() || reporter.flushPending()) Result.success() else Result.retry()
    }
}
