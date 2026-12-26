package com.vehiclemanager.domain.model

/** Every failure the UI needs to understand. Repositories throw these; use cases return them in Result. */
sealed class DomainException(message: String) : Exception(message) {
    data object NotSignedIn : DomainException("Not signed in")
    data object PermissionDenied : DomainException("You don't have permission to do this")
    data object InvalidInviteCode : DomainException("No vehicle found for this code")
    data object LastOwnerCannotLeave :
        DomainException("You're the only owner. Make someone else an owner first, or delete the vehicle.")
    data object NetworkRequired : DomainException("You need to be online for this")
    data object NotFound : DomainException("This item no longer exists")
    data class Validation(val errors: List<ValidationError>) : DomainException("Please fix the highlighted fields")
    data class Unknown(val reason: String) : DomainException(reason)
}

data class ValidationError(val field: Field, val message: String)

enum class Field {
    NAME, REG_NUMBER, ODOMETER, TITLE, DATE, AMOUNT, VENDOR, NOTES,
    REFERENCE, PROVIDER, VALID_FROM, VALID_UNTIL, DOC_TYPE, INVITE_CODE,
}
