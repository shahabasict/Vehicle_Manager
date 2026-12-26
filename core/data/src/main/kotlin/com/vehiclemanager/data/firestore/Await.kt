package com.vehiclemanager.data.firestore

import android.util.Log
import com.google.android.gms.tasks.Task
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.WriteOutcome
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.cancellation.CancellationException

/**
 * Offline-first write. Firestore applies writes to the local cache at once, but the Task only completes when the
 * server confirms, which never happens offline. So: SYNCED if confirmed within [timeoutMs], else QUEUED.
 */
suspend fun Task<*>.awaitWrite(timeoutMs: Long = 2_500): WriteOutcome {
    addOnFailureListener { Log.w(TAG, "Write failed", it) }
    return try {
        withTimeout(timeoutMs) { await() }
        WriteOutcome.SYNCED
    } catch (e: TimeoutCancellationException) {
        WriteOutcome.QUEUED
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        throw e.toDomain()
    }
}

/** Online-only call: a timeout means "no network". */
suspend fun <T> Task<T>.awaitOnline(timeoutMs: Long = 10_000): T = try {
    withTimeout(timeoutMs) { await() }
} catch (e: TimeoutCancellationException) {
    throw DomainException.NetworkRequired
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    throw e.toDomain()
}
