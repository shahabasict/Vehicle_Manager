package com.vehiclemanager.domain.logic

import com.vehiclemanager.domain.model.Role

/** Client-side mirror of firestore.rules. A null role means "not a member". */
object Permissions {
    fun canEditVehicle(role: Role?): Boolean = role == Role.OWNER
    fun canManageMembers(role: Role?): Boolean = role == Role.OWNER
    fun canSeeInviteCode(role: Role?): Boolean = role == Role.OWNER
    fun canDelete(role: Role?): Boolean = role == Role.OWNER
    fun canAddEntries(role: Role?): Boolean = role == Role.OWNER || role == Role.CONTRIBUTOR
    fun canEditEntry(role: Role?, authorUid: String, myUid: String): Boolean =
        role == Role.OWNER || (role == Role.CONTRIBUTOR && authorUid == myUid)
}
