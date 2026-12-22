package com.example.supervisor

import com.example.data.model.RestartPolicy
import com.example.data.model.SessionStatus
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure, deterministic state transition and exponential backoff policy
 * used by ProcessSupervisor and verified directly by unit tests.
 */
object BackoffPolicy {

    const val BASE_DELAY_MS = 2_000L
    const val MAX_DELAY_MS = 60_000L

    fun calculateDelayMs(attempt: Int): Long {
        val safeAttempt = attempt.coerceAtLeast(1)
        val factor = 2.0.pow((safeAttempt - 1).coerceAtMost(6))
        return min((BASE_DELAY_MS * factor).toLong(), MAX_DELAY_MS)
    }

    fun shouldAutoRestart(
        policy: RestartPolicy,
        userRequestedStop: Boolean,
        exitCode: Int,
        currentRestartCount: Int,
        maxRestarts: Int,
        autoRecoveryEnabled: Boolean
    ): Boolean {
        if (!autoRecoveryEnabled) return false
        if (userRequestedStop) return false
        if (maxRestarts <= 0 || currentRestartCount >= maxRestarts) return false
        return when (policy) {
            RestartPolicy.NEVER -> false
            RestartPolicy.ON_FAILURE -> exitCode != 0
            RestartPolicy.ALWAYS -> true
        }
    }

    fun canStart(status: SessionStatus, hasActiveHandle: Boolean): Boolean {
        if (hasActiveHandle) return false
        return status == SessionStatus.STOPPED ||
            status == SessionStatus.CRASHED ||
            status == SessionStatus.ERROR
    }

    fun isValidTransition(from: SessionStatus, to: SessionStatus): Boolean {
        if (from == to) return true
        return when (from) {
            SessionStatus.STOPPED -> to == SessionStatus.STARTING || to == SessionStatus.ERROR
            SessionStatus.STARTING -> to in setOf(SessionStatus.RUNNING, SessionStatus.STOPPING, SessionStatus.CRASHED, SessionStatus.ERROR, SessionStatus.STOPPED)
            SessionStatus.RUNNING -> to in setOf(SessionStatus.STOPPING, SessionStatus.CRASHED, SessionStatus.ERROR, SessionStatus.RESTARTING)
            SessionStatus.STOPPING -> to in setOf(SessionStatus.STOPPED, SessionStatus.ERROR, SessionStatus.CRASHED)
            SessionStatus.RESTARTING -> to in setOf(SessionStatus.STARTING, SessionStatus.STOPPING, SessionStatus.STOPPED, SessionStatus.CRASHED, SessionStatus.ERROR)
            SessionStatus.CRASHED -> to in setOf(SessionStatus.RESTARTING, SessionStatus.STARTING, SessionStatus.STOPPED, SessionStatus.ERROR)
            SessionStatus.ERROR -> to in setOf(SessionStatus.STARTING, SessionStatus.STOPPED, SessionStatus.RESTARTING)
        }
    }
}
