package com.example.myapplication.data

import com.example.myapplication.data.social.SupabaseException
import com.example.myapplication.i18n.tr
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

/** Remote service an outbound user action targets. */
enum class PendingActionService {
    SOUNDCLOUD,
    YANDEX,
    YOUTUBE,
    SPOTIFY,
    SUPABASE
}

/** Outbound user intent that may need offline/flaky-network queuing and coalescing. */
enum class PendingActionKind {
    TRACK_LIKE,
    TRACK_UNLIKE,
    ARTIST_FOLLOW,
    ARTIST_UNFOLLOW,
    TRACK_DISLIKE,
    RADIO_FEEDBACK
}

/** Strict classification of an outbound action's remote execution result. */
sealed class ActionOutcome {
    data object Success : ActionOutcome()

    /**
     * Transient network or temporary upstream outage (offline, DNS, timeout, TLS/connection reset,
     * HTTP 408/429/5xx). Safely queued for automatic retry when connectivity returns.
     */
    data class TransientFailure(
        val reason: String,
        val httpCode: Int? = null
    ) : ActionOutcome()

    /**
     * Explicit rejection by the remote service (HTTP 400/401/403/404/422/451, invalid/expired auth,
     * forbidden, region/copyright refusal, DataDome bot block). Never retried in a network loop.
     */
    data class PermanentFailure(
        val reason: String,
        val httpCode: Int? = null,
        val isAuthIssue: Boolean = false,
        val isAntiBot: Boolean = false,
        val captchaUrl: String? = null
    ) : ActionOutcome()
}

/**
 * Exception-based UI notice for [com.example.myapplication.ui.MusicViewModel.actionQueueNotice].
 * Normal online success emits nothing (silence of normality).
 */
sealed class ActionQueueNotice {
    abstract val id: Long
    abstract val service: PendingActionService
    abstract val kind: PendingActionKind
    abstract val message: String
    abstract val detail: String?
    abstract val timestampMs: Long

    /** Action deferred due to offline / poor network; optimistic local state is preserved. */
    data class QueuedForNetwork(
        override val id: Long,
        override val service: PendingActionService,
        override val kind: PendingActionKind,
        override val message: String,
        val pendingCount: Int,
        override val detail: String? = null,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : ActionQueueNotice()

    /** Action explicitly refused by the remote service; not retried as a network failure. */
    data class RejectedByService(
        override val id: Long,
        override val service: PendingActionService,
        override val kind: PendingActionKind,
        override val message: String,
        override val detail: String? = null,
        val httpCode: Int? = null,
        val isAuthIssue: Boolean = false,
        val isAntiBot: Boolean = false,
        override val timestampMs: Long = System.currentTimeMillis()
    ) : ActionQueueNotice()
}

/** Persisted pending remote user action. */
data class PendingAction(
    val id: String = UUID.randomUUID().toString(),
    val coalesceKey: String,
    val service: PendingActionService,
    val kind: PendingActionKind,
    val targetId: String,
    val label: String = "",
    val trackId: Long = 0L,
    val extra: String? = null,
    val silent: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = createdAtMs,
    val attempts: Int = 0,
    val nextAttemptAtMs: Long = 0L,
    val lastError: String? = null
) {
    companion object {
        fun trackLikeKey(service: PendingActionService, targetId: String): String =
            "track_like:${service.name}:$targetId"

        fun artistFollowKey(service: PendingActionService, targetId: String): String =
            "artist_follow:${service.name}:$targetId"

        fun trackDislikeKey(service: PendingActionService, targetId: String): String =
            "track_dislike:${service.name}:$targetId"

        fun radioFeedbackKey(
            service: PendingActionService,
            sessionId: String,
            targetId: String,
            eventType: String
        ): String = "radio_feedback:${service.name}:$sessionId:$targetId:$eventType"
    }
}

/** Persistence abstraction for [PendingActionQueue] (file-backed in prod, in-memory in tests). */
interface PendingActionStore {
    fun read(): List<PendingAction>
    fun write(actions: List<PendingAction>)
}

/** Atomic JSON file store in app internal storage so mid-write crashes never corrupt the queue. */
class FilePendingActionStore(
    private val file: File,
    private val logger: (String) -> Unit = {}
) : PendingActionStore {
    private val gson = Gson()
    private val listType = object : TypeToken<List<PendingAction>>() {}.type

    override fun read(): List<PendingAction> {
        if (!file.isFile) return emptyList()
        return runCatching {
            val raw = file.readText()
            if (raw.isBlank()) emptyList()
            else gson.fromJson<List<PendingAction>?>(raw, listType).orEmpty().filterNotNull()
        }.onFailure {
            logger("Failed to read pending action queue from ${file.name}: ${it.message}")
        }.getOrDefault(emptyList())
    }

    override fun write(actions: List<PendingAction>) {
        runCatching {
            file.parentFile?.mkdirs()
            if (actions.isEmpty()) {
                if (file.exists()) file.delete()
                return
            }
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(gson.toJson(actions))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }.onFailure {
            logger("Failed to write pending action queue to ${file.name}: ${it.message}")
        }
    }
}

/** Summary of a single [PendingActionQueue.flush] round. */
data class PendingFlushReport(
    val succeeded: Int,
    val deferred: Int,
    val rejected: Int,
    val expired: Int,
    val remaining: Int,
    val nextRetryAtMs: Long?
)

/** Localized service label for user-facing notices. */
fun pendingServiceDisplayName(service: PendingActionService): String = when (service) {
    PendingActionService.SOUNDCLOUD -> "SoundCloud"
    PendingActionService.YANDEX -> tr("Яндекс Музыка")
    PendingActionService.YOUTUBE -> "YouTube Music"
    PendingActionService.SPOTIFY -> "Spotify"
    PendingActionService.SUPABASE -> "YouCloud"
}

/**
 * Classifies exceptions and HTTP/WebView responses into [ActionOutcome.TransientFailure] vs
 * [ActionOutcome.PermanentFailure].
 *
 * IMPORTANT: [SpotifyFailure] and [SupabaseException] both extend [IOException], so they MUST be
 * inspected BEFORE the generic [IOException] network branch!
 */
object ActionErrorClassifier {

    fun classifyHttpStatus(
        status: Int,
        body: String? = null,
        service: PendingActionService,
        allowNotFoundAsSuccess: Boolean = false
    ): ActionOutcome {
        val serviceName = pendingServiceDisplayName(service)
        if (status == 0) {
            return ActionOutcome.TransientFailure(tr("Нет соединения с сетью."))
        }
        if (status in 200..299) return ActionOutcome.Success
        if (status == 404 && allowNotFoundAsSuccess) return ActionOutcome.Success

        if (status == 408 || status == 429 || status in 500..599) {
            return ActionOutcome.TransientFailure(
                reason = tr("Сервер %s временно недоступен (HTTP %s)", serviceName, status),
                httpCode = status
            )
        }

        val captchaUrl = extractCaptchaUrl(status, body)
        if (captchaUrl != null || isAntiBotBody(status, body)) {
            return ActionOutcome.PermanentFailure(
                reason = tr("%s заблокировал действие защитой от ботов", serviceName),
                httpCode = status,
                isAntiBot = true,
                captchaUrl = captchaUrl
            )
        }

        return when (status) {
            401 -> ActionOutcome.PermanentFailure(
                reason = tr("%s отклонил действие: требуется повторный вход", serviceName),
                httpCode = 401,
                isAuthIssue = true
            )
            403, 451 -> ActionOutcome.PermanentFailure(
                reason = tr("%s отклонил действие: нет доступа или ограничение региона", serviceName),
                httpCode = status
            )
            404 -> ActionOutcome.PermanentFailure(
                reason = tr("%s не нашёл объект для этого действия", serviceName),
                httpCode = 404
            )
            else -> ActionOutcome.PermanentFailure(
                reason = tr("%s отклонил действие (HTTP %s)", serviceName, status),
                httpCode = status
            )
        }
    }

    fun classifySoundCloudWebResult(
        result: SoundCloudWebRequests.Result?,
        allowNotFoundAsSuccess: Boolean = false
    ): ActionOutcome {
        if (result == null) {
            return ActionOutcome.TransientFailure(tr("Нет соединения с сетью."))
        }
        if (result.isSuccessful) return ActionOutcome.Success
        if (result.status == 0) {
            return ActionOutcome.TransientFailure(tr("Нет соединения с сетью."))
        }
        val captcha = result.captchaUrl
        if (captcha != null) {
            return ActionOutcome.PermanentFailure(
                reason = tr("%s заблокировал действие защитой от ботов", pendingServiceDisplayName(PendingActionService.SOUNDCLOUD)),
                httpCode = result.status,
                isAntiBot = true,
                captchaUrl = captcha
            )
        }
        return classifyHttpStatus(
            status = result.status,
            body = result.body,
            service = PendingActionService.SOUNDCLOUD,
            allowNotFoundAsSuccess = allowNotFoundAsSuccess
        )
    }

    fun classifyThrowable(
        error: Throwable,
        service: PendingActionService,
        allowNotFoundAsSuccess: Boolean = false
    ): ActionOutcome {
        if (error is CancellationException) throw error
        val serviceName = pendingServiceDisplayName(service)
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 6) {
            when (current) {
                is HttpException -> {
                    val body = runCatching { current.response()?.errorBody()?.string() }.getOrNull()
                    return classifyHttpStatus(current.code(), body, service, allowNotFoundAsSuccess)
                }
                is YtMusicException -> {
                    return classifyHttpStatus(current.code, current.message, service, allowNotFoundAsSuccess)
                }
                is SpotifyFailure -> {
                    val status = current.status
                    if (status != null) {
                        return classifyHttpStatus(status, current.message, service, allowNotFoundAsSuccess)
                    }
                    val cause = current.cause
                    if (cause is IOException && cause !is SpotifyFailure && cause !is SupabaseException) {
                        return classifyNetworkIo(cause)
                    }
                    val msg = current.message.orEmpty().lowercase()
                    val isAuth = "вход" in msg || "sign in" in msg || "token" in msg || "unauthorized" in msg
                    return ActionOutcome.PermanentFailure(
                        reason = current.message?.takeIf { it.isNotBlank() }
                            ?: tr("%s отклонил действие", serviceName),
                        isAuthIssue = isAuth
                    )
                }
                is SupabaseException -> {
                    if (current.status == 0 && (current.code == "network" || current.code == null)) {
                        return ActionOutcome.TransientFailure(tr("Нет соединения с сетью."))
                    }
                    if (current.status > 0) {
                        return classifyHttpStatus(current.status, current.message, service, allowNotFoundAsSuccess)
                    }
                    return ActionOutcome.PermanentFailure(
                        reason = tr("%s отклонил действие", serviceName)
                    )
                }
                is IOException -> {
                    return classifyNetworkIo(current)
                }
            }
            current = current.cause
            depth++
        }
        return ActionOutcome.PermanentFailure(
            reason = tr("%s отклонил действие", serviceName)
        )
    }

    private fun classifyNetworkIo(io: IOException): ActionOutcome.TransientFailure {
        val reason = if (io is SocketTimeoutException) {
            tr("Превышено время ожидания сети")
        } else {
            tr("Нет соединения с сетью.")
        }
        return ActionOutcome.TransientFailure(reason)
    }

    private fun extractCaptchaUrl(status: Int, body: String?): String? {
        if (status != 403 || body.isNullOrBlank() || "captcha-delivery.com" !in body) return null
        return runCatching { JSONObject(body).optString("url") }.getOrNull()
            ?.takeIf { it.startsWith("https://") }
    }

    private fun isAntiBotBody(status: Int, body: String?): Boolean {
        if (status != 403 || body.isNullOrBlank()) return false
        val lower = body.lowercase()
        return "datadome" in lower || "captcha-delivery.com" in lower || "geo.captcha-delivery" in lower
    }
}

/**
 * Persistent, coalescing pending-action queue for outbound user mutations over flaky/offline internet.
 *
 * - Coalesces conflicting intents sharing the same [PendingAction.coalesceKey] (e.g. like -> unlike
 *   collapses to a single unlike, and vice versa).
 * - Retries ONLY [ActionOutcome.TransientFailure] with bounded exponential backoff, immediately
 *   flushing when connectivity returns or the app resumes.
 * - Drops [ActionOutcome.PermanentFailure] immediately and emits [ActionQueueNotice.RejectedByService]
 *   so service rejections never spin in a network retry loop.
 */
class PendingActionQueue(
    private val store: PendingActionStore,
    private val clock: () -> Long = System::currentTimeMillis,
    private val logger: (String) -> Unit = {}
) {
    private val stateLock = Any()
    private val flushMutex = Mutex()
    private val noticeSeq = AtomicLong(0L)

    private val items: MutableList<PendingAction> = store.read().toMutableList()

    private val _pendingActions = MutableStateFlow<List<PendingAction>>(items.toList())
    val pendingActions: StateFlow<List<PendingAction>> = _pendingActions.asStateFlow()

    private val _pendingCount = MutableStateFlow(visibleCountLocked())
    val pendingCount: StateFlow<Int> = _pendingCount.asStateFlow()

    private val _notice = MutableStateFlow<ActionQueueNotice?>(null)
    val notice: StateFlow<ActionQueueNotice?> = _notice.asStateFlow()

    private val _retrying = MutableStateFlow(false)
    val retrying: StateFlow<Boolean> = _retrying.asStateFlow()

    fun dismissNotice() {
        _notice.value = null
    }

    fun pendingForKey(coalesceKey: String): PendingAction? = synchronized(stateLock) {
        items.firstOrNull { it.coalesceKey == coalesceKey }
    }

    fun snapshot(): List<PendingAction> = synchronized(stateLock) { items.toList() }

    /**
     * Runs [executor] immediately; on transient network failure enqueues [action] with coalescing;
     * on permanent service rejection removes any older queued intent for the same key and surfaces
     * [ActionQueueNotice.RejectedByService].
     */
    suspend fun executeOrEnqueue(
        action: PendingAction,
        executor: suspend (PendingAction) -> ActionOutcome
    ): ActionOutcome {
        val outcome = try {
            executor(action)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            ActionErrorClassifier.classifyThrowable(
                error = e,
                service = action.service,
                allowNotFoundAsSuccess = action.kind == PendingActionKind.TRACK_UNLIKE ||
                    action.kind == PendingActionKind.ARTIST_UNFOLLOW
            )
        }
        when (outcome) {
            ActionOutcome.Success -> cancelByKey(action.coalesceKey)
            is ActionOutcome.TransientFailure -> enqueue(action, reason = outcome.reason)
            is ActionOutcome.PermanentFailure -> reportRejected(action, outcome)
        }
        return outcome
    }

    /**
     * Adds [action] to the persistent queue, replacing any earlier entry with the same
     * [PendingAction.coalesceKey] so opposite actions collapse to the latest intent.
     */
    fun enqueue(
        action: PendingAction,
        reason: String? = null,
        emitNotice: Boolean = !action.silent
    ): PendingAction {
        val now = clock()
        val stored: PendingAction
        val visibleCount: Int
        synchronized(stateLock) {
            items.removeAll { it.coalesceKey == action.coalesceKey }
            stored = action.copy(
                updatedAtMs = now,
                attempts = 0,
                nextAttemptAtMs = now + computeBackoffMs(1),
                lastError = reason ?: action.lastError
            )
            items.add(stored)
            trimOverflowLocked()
            persistAndPublishLocked()
            visibleCount = visibleCountLocked()
        }
        logger("Queued pending action ${stored.kind} (${stored.service}:${stored.targetId}), total=$visibleCount")
        if (emitNotice) {
            val serviceName = pendingServiceDisplayName(stored.service)
            val msg = if (visibleCount > 1) {
                tr("Слабая сеть — в очереди действий: %s. Отправятся, когда связь улучшится", visibleCount)
            } else {
                tr("Нет сети — действие для %s сохранено в очередь и отправится позже", serviceName)
            }
            val detailText = stored.label.takeIf { it.isNotBlank() } ?: reason
            _notice.value = ActionQueueNotice.QueuedForNetwork(
                id = noticeSeq.incrementAndGet(),
                service = stored.service,
                kind = stored.kind,
                message = msg,
                pendingCount = visibleCount,
                detail = detailText,
                timestampMs = now
            )
        }
        return stored
    }

    /** Removes any queued entry sharing [coalesceKey] (e.g. after a fresh online success). */
    fun cancelByKey(coalesceKey: String): Boolean {
        val removed: Boolean
        val remainingVisible: Int
        synchronized(stateLock) {
            removed = items.removeAll { it.coalesceKey == coalesceKey }
            if (removed) persistAndPublishLocked()
            remainingVisible = visibleCountLocked()
        }
        if (removed && remainingVisible == 0 && _notice.value is ActionQueueNotice.QueuedForNetwork) {
            _notice.value = null
        }
        return removed
    }

    /**
     * Records a permanent service rejection: removes any stale queued item for the same key
     * (never loops/retries) and emits [ActionQueueNotice.RejectedByService].
     */
    fun reportRejected(
        action: PendingAction,
        failure: ActionOutcome.PermanentFailure,
        emitNotice: Boolean = !action.silent
    ) {
        val now = clock()
        synchronized(stateLock) {
            if (items.removeAll { it.coalesceKey == action.coalesceKey }) {
                persistAndPublishLocked()
            }
        }
        logger("Action ${action.kind} (${action.service}:${action.targetId}) rejected by service: ${failure.reason}")
        if (emitNotice) {
            _notice.value = ActionQueueNotice.RejectedByService(
                id = noticeSeq.incrementAndGet(),
                service = action.service,
                kind = action.kind,
                message = failure.reason,
                detail = action.label.takeIf { it.isNotBlank() },
                httpCode = failure.httpCode,
                isAuthIssue = failure.isAuthIssue,
                isAntiBot = failure.isAntiBot,
                timestampMs = now
            )
        }
    }

    /** Clears backoff timers so the next [flush] immediately retries all pending items. */
    fun resetBackoffForReconnect() {
        synchronized(stateLock) {
            if (items.isEmpty()) return
            var changed = false
            for (i in items.indices) {
                if (items[i].nextAttemptAtMs > 0L) {
                    items[i] = items[i].copy(nextAttemptAtMs = 0L)
                    changed = true
                }
            }
            if (changed) persistAndPublishLocked()
        }
    }

    /**
     * Attempts to send due pending actions in FIFO order.
     *
     * - If an action's [PendingAction.coalesceKey] was superseded by a newer user action while its
     *   network request was in flight, the newer intent is preserved untouched.
     * - If a service fails with a transient error during a flush pass, remaining items for that
     *   same service wait for the next backoff window instead of hammering a dead connection.
     */
    suspend fun flush(
        forceAll: Boolean = false,
        onPermanentRejection: (suspend (PendingAction, ActionOutcome.PermanentFailure) -> Unit)? = null,
        executor: suspend (PendingAction) -> ActionOutcome
    ): PendingFlushReport = flushMutex.withLock {
        val startNow = clock()
        var expired = 0
        val due = synchronized(stateLock) {
            val expiredCount = pruneExpiredLocked(startNow)
            expired = expiredCount
            if (expiredCount > 0) persistAndPublishLocked()
            items.filter { forceAll || it.nextAttemptAtMs <= startNow }
        }

        if (due.isEmpty()) {
            val (rem, nextAt) = synchronized(stateLock) {
                items.size to items.minOfOrNull { it.nextAttemptAtMs }
            }
            return@withLock PendingFlushReport(0, 0, 0, expired, rem, nextAt)
        }

        var succeeded = 0
        var deferred = 0
        var rejected = 0
        val blockedServices = HashSet<PendingActionService>()
        _retrying.value = true
        try {
            for (action in due) {
                if (action.service in blockedServices) {
                    deferred++
                    continue
                }
                // Verify the action wasn't already replaced or cancelled before executing.
                val stillSame = synchronized(stateLock) {
                    items.any { it.id == action.id && it.coalesceKey == action.coalesceKey }
                }
                if (!stillSame) continue

                val outcome = try {
                    executor(action)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    ActionErrorClassifier.classifyThrowable(
                        error = e,
                        service = action.service,
                        allowNotFoundAsSuccess = action.kind == PendingActionKind.TRACK_UNLIKE ||
                            action.kind == PendingActionKind.ARTIST_UNFOLLOW
                    )
                }

                val now = clock()
                when (outcome) {
                    ActionOutcome.Success -> {
                        synchronized(stateLock) {
                            if (items.removeAll { it.id == action.id }) {
                                persistAndPublishLocked()
                            }
                        }
                        succeeded++
                        logger("Flushed pending action ${action.kind} (${action.service}:${action.targetId})")
                    }
                    is ActionOutcome.TransientFailure -> {
                        blockedServices.add(action.service)
                        deferred++
                        synchronized(stateLock) {
                            val idx = items.indexOfFirst { it.id == action.id }
                            if (idx >= 0) {
                                val nextAttempts = items[idx].attempts + 1
                                val maxAttempts = maxAttemptsFor(items[idx].kind)
                                if (nextAttempts >= maxAttempts) {
                                    items.removeAt(idx)
                                    expired++
                                } else {
                                    items[idx] = items[idx].copy(
                                        attempts = nextAttempts,
                                        updatedAtMs = now,
                                        nextAttemptAtMs = now + computeBackoffMs(nextAttempts),
                                        lastError = outcome.reason
                                    )
                                }
                                persistAndPublishLocked()
                            }
                        }
                    }
                    is ActionOutcome.PermanentFailure -> {
                        val wasStillCurrent = synchronized(stateLock) {
                            val removed = items.removeAll { it.id == action.id }
                            if (removed) persistAndPublishLocked()
                            removed
                        }
                        rejected++
                        if (wasStillCurrent) {
                            if (!action.silent) {
                                _notice.value = ActionQueueNotice.RejectedByService(
                                    id = noticeSeq.incrementAndGet(),
                                    service = action.service,
                                    kind = action.kind,
                                    message = outcome.reason,
                                    detail = action.label.takeIf { it.isNotBlank() },
                                    httpCode = outcome.httpCode,
                                    isAuthIssue = outcome.isAuthIssue,
                                    isAntiBot = outcome.isAntiBot,
                                    timestampMs = now
                                )
                            }
                            onPermanentRejection?.invoke(action, outcome)
                        }
                    }
                }
            }
        } finally {
            _retrying.value = false
        }

        val (remaining, visibleRemaining, nextAt) = synchronized(stateLock) {
            Triple(items.size, visibleCountLocked(), items.minOfOrNull { it.nextAttemptAtMs })
        }
        if (visibleRemaining == 0 && _notice.value is ActionQueueNotice.QueuedForNetwork) {
            _notice.value = null
        }
        PendingFlushReport(
            succeeded = succeeded,
            deferred = deferred,
            rejected = rejected,
            expired = expired,
            remaining = remaining,
            nextRetryAtMs = nextAt
        )
    }

    private fun visibleCountLocked(): Int = items.count { !it.silent }

    private fun pruneExpiredLocked(now: Long): Int {
        val before = items.size
        items.removeAll { item ->
            val ttl = if (item.kind == PendingActionKind.RADIO_FEEDBACK) RADIO_FEEDBACK_TTL_MS else MAX_ACTION_AGE_MS
            (now - item.createdAtMs) > ttl || item.attempts >= maxAttemptsFor(item.kind)
        }
        return before - items.size
    }

    private fun trimOverflowLocked() {
        while (items.size > MAX_PENDING_ACTIONS) {
            val dropIdx = items.indexOfFirst { it.silent }.takeIf { it >= 0 } ?: 0
            items.removeAt(dropIdx)
        }
    }

    private fun persistAndPublishLocked() {
        val copy = items.toList()
        store.write(copy)
        _pendingActions.value = copy
        _pendingCount.value = visibleCountLocked()
    }

    companion object {
        const val BASE_BACKOFF_MS = 5_000L
        const val MAX_BACKOFF_MS = 300_000L
        const val MAX_PENDING_ACTIONS = 200
        const val RADIO_FEEDBACK_TTL_MS = 15 * 60_000L
        const val MAX_ACTION_AGE_MS = 7L * 24L * 60L * 60L * 1000L
        const val MAX_USER_ACTION_ATTEMPTS = 30
        const val MAX_FEEDBACK_ATTEMPTS = 5

        fun computeBackoffMs(attempts: Int): Long {
            val exp = (attempts.coerceAtLeast(1) - 1).coerceAtMost(6)
            return (BASE_BACKOFF_MS * (1L shl exp)).coerceAtMost(MAX_BACKOFF_MS)
        }

        private fun maxAttemptsFor(kind: PendingActionKind): Int =
            if (kind == PendingActionKind.RADIO_FEEDBACK) MAX_FEEDBACK_ATTEMPTS else MAX_USER_ACTION_ATTEMPTS
    }
}
