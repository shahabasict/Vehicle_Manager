package com.vehiclemanager.data.firestore

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.vehiclemanager.domain.model.DomainException

/** Maps Firebase errors to the domain's error types. */
fun Throwable.toDomain(): DomainException = when (this) {
    is DomainException -> this
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> DomainException.PermissionDenied
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> DomainException.NetworkRequired
        FirebaseFirestoreException.Code.NOT_FOUND -> DomainException.NotFound
        else -> DomainException.Unknown(message ?: code.name)
    }
    is FirebaseNetworkException -> DomainException.NetworkRequired
    else -> DomainException.Unknown(message ?: "Unexpected error")
}
