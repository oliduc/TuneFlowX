package com.tuneflow.tv

import android.util.Log
import com.tuneflow.core.network.DefaultNavidromeClientProvider
import com.tuneflow.core.network.NavidromeClientProvider
import com.tuneflow.core.network.NetworkErrorKind
import com.tuneflow.core.network.NetworkFactory
import com.tuneflow.core.network.NetworkResult
import com.tuneflow.core.network.SessionData
import com.tuneflow.core.network.SessionStore
import com.tuneflow.core.player.ScrobbleReporter
import com.tuneflow.core.player.ScrobbleSubmission
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SERVER_ERROR_FROM = 500
private const val REQUEST_TIMEOUT = 408
private const val TOO_MANY_REQUESTS = 429

internal class NavidromeScrobbleReporter(
    private val currentSession: () -> SessionData?,
    private val clientProvider: NavidromeClientProvider = DefaultNavidromeClientProvider,
    private val diagnostic: (String) -> Unit = { message -> Log.w(SCROBBLE_LOG_TAG, message) },
    /** Where the plays that could not be sent wait; null to drop them. */
    private val pending: PendingScrobbles? = null,
) : ScrobbleReporter {
    constructor(sessionStore: SessionStore, pending: PendingScrobbles? = null) :
        this(currentSession = { sessionStore.sessionState.value }, pending = pending)

    override fun currentAccountKey(): String? = currentSession()?.let { session -> runCatching { session.accountKey() }.getOrNull() }

    override suspend fun scrobble(submission: ScrobbleSubmission) {
        val session = currentSession()
        if (session != null && runCatching { session.accountKey() }.getOrNull() == submission.accountKey) {
            val result = send(session, submission)
            if (result is NetworkResult.Error) {
                diagnostic("Navidrome scrobble failed; playback continues: ${result.message}")
                if (result.canBeRetried()) pending?.add(submission)
            } else if (result != null) {
                flushPending()
            }
        }
    }

    /** Sends the plays kept while the server could not be reached; false when some are still waiting. */
    suspend fun flushPending(): Boolean {
        val session = currentSession()
        val store = pending
        var complete = true
        if (store != null && session != null) {
            val account = runCatching { session.accountKey() }.getOrNull()
            for (item in store.all().filter { it.accountKey == account }) {
                val result = send(session, item)
                if (result is NetworkResult.Error && result.canBeRetried()) {
                    complete = false
                    break
                }
                store.remove(item)
            }
        }
        return complete
    }

    private suspend fun send(
        session: SessionData,
        submission: ScrobbleSubmission,
    ): NetworkResult<Unit>? =
        try {
            withContext(Dispatchers.IO) {
                clientProvider.create(session).scrobble(
                    trackId = submission.trackId,
                    startedAtEpochMs = submission.startedAtEpochMs,
                )
            }
        } catch (error: IllegalArgumentException) {
            diagnostic("Navidrome scrobble failed; playback continues: ${error.message.orEmpty()}")
            null
        }
}

/** A server out of reach, or in trouble, may answer later; a refusal will not change. */
private fun NetworkResult.Error.canBeRetried(): Boolean {
    val status = httpCode
    return kind == NetworkErrorKind.Network ||
        (
            kind == NetworkErrorKind.Http &&
                (status == null || status >= SERVER_ERROR_FROM || status == REQUEST_TIMEOUT || status == TOO_MANY_REQUESTS)
        )
}

private fun SessionData.accountKey(): String = "${NetworkFactory.normalizeBaseUrl(serverUrl)}\u0000$username"

private const val SCROBBLE_LOG_TAG = "TuneFlowScrobble"
