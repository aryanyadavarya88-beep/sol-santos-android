package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameRepository(private val db: FirebaseFirestore) : GameDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun sanitizeDisplayName(raw: String?): String {
        val trimmed = raw?.trim().orEmpty().take(60)
        return trimmed.ifEmpty { "Driver" }
    }

    override fun observeProfile(expectedUid: String): Flow<PlayerProfileDoc?> = flow {
        require(expectedUid.isNotBlank()) { "Expected UID must not be blank" }
        val path = "users/$expectedUid"
        emitAll(
            db.collection("users").document(expectedUid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        PlayerProfileDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeMissionProgress(expectedUid: String): Flow<Map<String, MissionProgressDoc>> = flow {
        require(expectedUid.isNotBlank()) { "Expected UID must not be blank" }
        val path = "users/$expectedUid/missionProgress"
        emitAll(
            db.collection("users").document(expectedUid).collection("missionProgress")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        val item = doc.toObject(
                            MissionProgressDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        item?.let { doc.id to it }
                    }.toMap()
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == expectedUid) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureProfileExists(displayNameHint: String?): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizeDisplayName(displayNameHint),
                    "cash" to 15000L,
                    "respectXp" to 0L,
                    "activeCharacter" to CharacterId.MARCUS.name,
                    "armorLevel" to 1,
                    "drivingLevel" to 1,
                    "specialLevel" to 1,
                    "bestWantedEscaped" to 0,
                    "ownedVehicleIds" to listOf("veloce_gt"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateProfileFields(fields: Map<String, Any>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val allowed = setOf(
                "displayName", "cash", "respectXp", "activeCharacter",
                "armorLevel", "drivingLevel", "specialLevel", "bestWantedEscaped",
                "ownedVehicleIds"
            )
            val safeUpdates = fields.filterKeys { it in allowed }.toMutableMap()
            safeUpdates["updatedAt"] = FieldValue.serverTimestamp()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun recordMissionCompletion(
        missionId: String,
        medal: MedalTier,
        elapsedSeconds: Int,
        cashReward: Long,
        respectReward: Long,
        currentProfile: PlayerProfileDoc,
        existingProgress: MissionProgressDoc?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/missionProgress/$missionId"
        return try {
            val uid = requireUserId()
            require(missionId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) { "Invalid missionId" }
            val safeElapsed = elapsedSeconds.coerceIn(1, 99999)
            val safeCash = cashReward.coerceIn(0L, 50_000_000L)
            val newTotalCash = (currentProfile.cash + safeCash).coerceIn(0L, 999_999_999L)
            val newTotalXp = (currentProfile.respectXp + respectReward.coerceAtLeast(0L)).coerceIn(0L, 999_999_999L)

            val missionRef = db.collection("users").document(uid)
                .collection("missionProgress").document(missionId)
            docPath = missionRef.path

            val existingSnap = missionRef.get().await()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "missionId" to missionId,
                    "userId" to uid,
                    "completed" to true,
                    "bestMedal" to medal.name,
                    "bestTimeSeconds" to safeElapsed,
                    "completions" to 1,
                    "earnedCash" to safeCash,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                missionRef.set(payload).await()
            } else {
                val prevMedal = MedalTier.fromRaw(existingProgress?.bestMedal ?: existingSnap.getString("bestMedal"))
                val bestMedal = if (medal.rank >= prevMedal.rank) medal else prevMedal
                val prevTime = (existingSnap.getLong("bestTimeSeconds") ?: safeElapsed.toLong()).toInt()
                val bestTime = if (prevTime <= 0) safeElapsed else minOf(prevTime, safeElapsed)
                val prevCount = (existingSnap.getLong("completions") ?: 0L).toInt()
                val prevEarned = existingSnap.getLong("earnedCash") ?: 0L
                val updates = mapOf(
                    "completed" to true,
                    "bestMedal" to bestMedal.name,
                    "bestTimeSeconds" to bestTime.coerceIn(0, 99999),
                    "completions" to (prevCount + 1).coerceIn(0, 9999),
                    "earnedCash" to (prevEarned + safeCash).coerceIn(0L, 999_999_999L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                missionRef.update(updates).await()
            }

            updateProfileFields(
                mapOf(
                    "cash" to newTotalCash,
                    "respectXp" to newTotalXp
                )
            ).getOrThrow()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
