package com.vehiclemanager.data.repository

import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.vehiclemanager.data.firestore.COMPLIANCE
import com.vehiclemanager.data.firestore.INVITES
import com.vehiclemanager.data.firestore.LOGS
import com.vehiclemanager.data.firestore.VEHICLES
import com.vehiclemanager.data.firestore.asFlow
import com.vehiclemanager.data.firestore.awaitOnline
import com.vehiclemanager.data.firestore.awaitWrite
import com.vehiclemanager.data.firestore.settleCachedEmpty
import com.vehiclemanager.data.firestore.settleCachedMissing
import com.vehiclemanager.data.mapper.VehicleMapper
import com.vehiclemanager.domain.model.AppUser
import com.vehiclemanager.domain.model.DomainException
import com.vehiclemanager.domain.model.Role
import com.vehiclemanager.domain.model.Vehicle
import com.vehiclemanager.domain.model.VehicleDraft
import com.vehiclemanager.domain.model.WriteOutcome
import com.vehiclemanager.domain.repository.AuthRepository
import com.vehiclemanager.domain.repository.CreatedVehicle
import com.vehiclemanager.domain.repository.VehicleRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class FirestoreVehicleRepository @Inject constructor(
    private val db: FirebaseFirestore,
    private val auth: AuthRepository,
) : VehicleRepository {
    private val vehicles get() = db.collection(VEHICLES)
    private val invites get() = db.collection(INVITES)

    override fun observeMyVehicles(): Flow<List<Vehicle>> = auth.currentUser
        .map { it?.uid }
        .distinctUntilChanged()
        .flatMapLatest { uid ->
            if (uid == null) flowOf(emptyList())
            else vehicles.whereArrayContains("memberIds", uid).asFlow().settleCachedEmpty().map { snap ->
                snap.documents
                    .mapNotNull { doc -> doc.data?.let { VehicleMapper.fromMap(doc.id, it, doc.metadata.hasPendingWrites()) } }
                    .sortedBy { it.name.lowercase() }
            }
        }
        .distinctUntilChanged()

    override fun observeVehicle(vehicleId: String): Flow<Vehicle?> = vehicles.document(vehicleId).asFlow().settleCachedMissing()
        .map { doc -> doc.data?.let { VehicleMapper.fromMap(doc.id, it, doc.metadata.hasPendingWrites()) } }
        .catch { e -> if (e is DomainException.PermissionDenied || e is DomainException.NotFound) emit(null) else throw e }
        .distinctUntilChanged()

    override suspend fun createVehicle(draft: VehicleDraft, inviteCode: String, owner: AppUser): CreatedVehicle {
        val ref = vehicles.document()
        val batch = db.batch()
            .set(ref, VehicleMapper.toCreateMap(draft, inviteCode, owner))
            .set(invites.document(inviteCode), inviteMap(ref.id, owner.uid))
        return CreatedVehicle(ref.id, batch.commit().awaitWrite())
    }

    override suspend fun updateVehicle(vehicleId: String, draft: VehicleDraft): WriteOutcome =
        vehicles.document(vehicleId).update(VehicleMapper.toUpdateMap(draft)).awaitWrite()

    override suspend fun findVehicleIdByInviteCode(code: String): String? {
        val doc = invites.document(code).get(Source.SERVER).awaitOnline()
        return if (doc.exists()) doc.getString("vehicleId") else null
    }

    override suspend fun joinVehicle(vehicleId: String, code: String, user: AppUser) {
        vehicles.document(vehicleId).update(
            FieldPath.of("memberIds"), FieldValue.arrayUnion(user.uid),
            FieldPath.of("roles", user.uid), Role.CONTRIBUTOR.name,
            FieldPath.of("memberNames", user.uid), user.displayName.take(60),
            FieldPath.of("joinCode"), code,
            FieldPath.of("updatedAt"), FieldValue.serverTimestamp(),
        ).awaitOnline()
    }

    override suspend fun regenerateInviteCode(vehicleId: String, oldCode: String, newCode: String): Boolean {
        if (invites.document(newCode).get(Source.SERVER).awaitOnline().exists()) return false
        val uid = auth.currentUser.value?.uid ?: throw DomainException.NotSignedIn
        db.batch()
            .set(invites.document(newCode), inviteMap(vehicleId, uid))
            .delete(invites.document(oldCode))
            .update(vehicles.document(vehicleId), mapOf("inviteCode" to newCode, "updatedAt" to FieldValue.serverTimestamp()))
            .commit()
            .awaitOnline()
        return true
    }

    override suspend fun setMemberRole(vehicleId: String, uid: String, role: Role): WriteOutcome =
        vehicles.document(vehicleId).update(
            FieldPath.of("roles", uid), role.name,
            FieldPath.of("updatedAt"), FieldValue.serverTimestamp(),
        ).awaitWrite()

    override suspend fun removeMember(vehicleId: String, uid: String): WriteOutcome =
        vehicles.document(vehicleId).update(
            FieldPath.of("memberIds"), FieldValue.arrayRemove(uid),
            FieldPath.of("roles", uid), FieldValue.delete(),
            FieldPath.of("memberNames", uid), FieldValue.delete(),
            FieldPath.of("updatedAt"), FieldValue.serverTimestamp(),
        ).awaitWrite()

    override suspend fun deleteVehicle(vehicleId: String, inviteCode: String) {
        val ref = vehicles.document(vehicleId)
        for (sub in listOf(LOGS, COMPLIANCE)) {
            val docs = ref.collection(sub).get(Source.SERVER).awaitOnline().documents
            docs.chunked(400).forEach { chunk ->
                db.batch().apply { chunk.forEach { delete(it.reference) } }.commit().awaitOnline()
            }
        }
        db.batch().delete(invites.document(inviteCode)).delete(ref).commit().awaitOnline()
    }

    private fun inviteMap(vehicleId: String, uid: String) =
        mapOf("vehicleId" to vehicleId, "createdByUid" to uid, "createdAt" to FieldValue.serverTimestamp())
}
