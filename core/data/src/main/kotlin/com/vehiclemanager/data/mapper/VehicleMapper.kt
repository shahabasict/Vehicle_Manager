package com.vehiclemanager.data.mapper

import android.util.Log
import com.google.firebase.firestore.FieldValue
import com.vehiclemanager.data.firestore.TAG
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.FuelType
import com.vehiclemanager.domain.model.Member
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleCategory
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.VehicleStatus

/** Firestore map <-> Vehicle. Pure functions on Maps so they can be unit-tested on the JVM. */
object VehicleMapper {
    fun fromMap(id: String, d: Map<String, Any?>, hasPendingWrites: Boolean): Vehicle? {
        val name = d["name"] as? String
        val regNumber = d["regNumber"] as? String
        val category = enumOrNull<VehicleCategory>(d["category"])
        val fuelType = enumOrNull<FuelType>(d["fuelType"])
        val status = enumOrNull<VehicleStatus>(d["status"])
        val inviteCode = d["inviteCode"] as? String
        if (name == null || regNumber == null || category == null || fuelType == null || status == null || inviteCode == null) {
            Log.w(TAG, "Skipping malformed vehicle $id")
            return null
        }
        val roles = d["roles"] as? Map<*, *> ?: emptyMap<String, Any>()
        val names = d["memberNames"] as? Map<*, *> ?: emptyMap<String, Any>()
        val members = (d["memberIds"] as? List<*>).orEmpty().filterIsInstance<String>().mapNotNull { uid ->
            val role = enumOrNull<Role>(roles[uid]) ?: return@mapNotNull null
            Member(uid, (names[uid] as? String)?.takeIf { it.isNotBlank() } ?: "Member", role)
        }.sortedWith(compareBy<Member> { it.role.ordinal }.thenBy { it.name.lowercase() })
        return Vehicle(
            id = id,
            name = name,
            regNumber = regNumber,
            category = category,
            fuelType = fuelType,
            odometerKm = d["odometerKm"].asLong() ?: 0L,
            status = status,
            inviteCode = inviteCode,
            members = members,
            createdByUid = d["createdByUid"].asString(),
            hasPendingWrites = hasPendingWrites,
        )
    }

    fun toCreateMap(draft: VehicleDraft, inviteCode: String, owner: AppUser): Map<String, Any?> =
        toUpdateMap(draft) + mapOf(
            "inviteCode" to inviteCode,
            "memberIds" to listOf(owner.uid),
            "roles" to mapOf(owner.uid to Role.OWNER.name),
            "memberNames" to mapOf(owner.uid to owner.displayName.take(60)),
            "createdByUid" to owner.uid,
            "createdAt" to FieldValue.serverTimestamp(),
        )

    fun toUpdateMap(draft: VehicleDraft): Map<String, Any?> = mapOf(
        "name" to draft.name,
        "regNumber" to draft.regNumber,
        "category" to draft.category.name,
        "fuelType" to draft.fuelType.name,
        "odometerKm" to draft.odometerKm,
        "status" to draft.status.name,
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}
