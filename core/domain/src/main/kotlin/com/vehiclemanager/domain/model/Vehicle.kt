package com.vehiclemanager.domain.model

data class Member(val uid: String, val name: String, val role: Role)

data class Vehicle(
    val id: String,
    val name: String,
    val regNumber: String,
    val category: VehicleCategory,
    val fuelType: FuelType,
    val odometerKm: Long,
    val status: VehicleStatus,
    val inviteCode: String,
    val members: List<Member>,
    val createdByUid: String,
    val hasPendingWrites: Boolean = false,
) {
    fun roleOf(uid: String): Role? = members.firstOrNull { it.uid == uid }?.role
    val ownerCount: Int get() = members.count { it.role == Role.OWNER }

    fun toDraft(): VehicleDraft = VehicleDraft(name, regNumber, category, fuelType, odometerKm, status)
}

data class VehicleDraft(
    val name: String,
    val regNumber: String,
    val category: VehicleCategory,
    val fuelType: FuelType,
    val odometerKm: Long,
    val status: VehicleStatus = VehicleStatus.ACTIVE,
)
