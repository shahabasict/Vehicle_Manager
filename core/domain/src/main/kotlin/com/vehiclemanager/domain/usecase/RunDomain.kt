package com.vehiclemanager.domain.usecase

import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.VehicleRepository
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException

/** Runs [block] and turns failures into Result.failure(DomainException). Cancellation is never swallowed. */
inline fun <T> runDomain(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: DomainException) {
    Result.failure(e)
} catch (e: Exception) {
    Result.failure(DomainException.Unknown(e.message ?: "Something went wrong"))
}

fun AuthRepository.requireUser(): AppUser = currentUser.value ?: throw DomainException.NotSignedIn

suspend fun VehicleRepository.requireVehicle(vehicleId: String): Vehicle =
    observeVehicle(vehicleId).first() ?: throw DomainException.NotFound
