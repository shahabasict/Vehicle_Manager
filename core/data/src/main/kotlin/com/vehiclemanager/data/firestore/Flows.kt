package com.vehiclemanager.data.firestore

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.transformLatest

/**
 * With nothing cached yet, Firestore first reports "empty / doesn't exist" from the local cache and only then the
 * server's answer. Showing that first result would flash an empty screen (or "no access"), so an empty cached
 * result is held back briefly and dropped if real data arrives. Offline, it is shown after the grace period.
 */
private const val CACHE_EMPTY_GRACE_MS = 1_500L

@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<QuerySnapshot>.settleCachedEmpty(): Flow<QuerySnapshot> = transformLatest { snap ->
    if (snap.metadata.isFromCache && snap.isEmpty) delay(CACHE_EMPTY_GRACE_MS)
    emit(snap)
}

@OptIn(ExperimentalCoroutinesApi::class)
fun Flow<DocumentSnapshot>.settleCachedMissing(): Flow<DocumentSnapshot> = transformLatest { snap ->
    if (snap.metadata.isFromCache && !snap.exists()) delay(CACHE_EMPTY_GRACE_MS)
    emit(snap)
}

/** Live query results. Metadata changes are included so "waiting to sync" icons update when writes land. */
fun Query.asFlow(): Flow<QuerySnapshot> = callbackFlow {
    val registration = addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
        if (error != null) close(error.toDomain()) else if (snapshot != null) trySend(snapshot)
    }
    awaitClose { registration.remove() }
}

fun DocumentReference.asFlow(): Flow<DocumentSnapshot> = callbackFlow {
    val registration = addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
        if (error != null) close(error.toDomain()) else if (snapshot != null) trySend(snapshot)
    }
    awaitClose { registration.remove() }
}
