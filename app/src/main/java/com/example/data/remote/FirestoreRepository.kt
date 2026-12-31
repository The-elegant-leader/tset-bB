package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.data.model.CourtRecordEntity
import com.example.data.model.MatchScoreEntity
import com.example.data.model.PlayerEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(context: Context) {
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id),
    )

    private fun requireUserId(): String =
        Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("Google sign-in required for Firestore sync.")

    private fun recordsCol(uid: String) = db.collection("users").document(uid).collection("records")
    private fun playersCol(uid: String) = db.collection("users").document(uid).collection("players")
    private fun matchesCol(uid: String) = db.collection("users").document(uid).collection("matches")

    fun observeRecords(uid: String): Flow<List<CourtRecordEntity>> {
        val path = "users/$uid/records"
        return recordsCol(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        CourtRecordFirestore::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toEntity()
                }
            }
            .catch { cause ->
                val unwrapped = cause as? FirebaseFirestoreException ?: cause
                handleFirestoreError(unwrapped, OperationType.LIST, path)
                throw unwrapped
            }
    }

    fun observePlayers(uid: String): Flow<List<PlayerEntity>> {
        val path = "users/$uid/players"
        return playersCol(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        PlayerProfileFirestore::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toEntity()
                }.sortedWith(compareBy<PlayerEntity> { it.sortOrder }.thenBy { it.name })
            }
            .catch { cause ->
                val unwrapped = cause as? FirebaseFirestoreException ?: cause
                handleFirestoreError(unwrapped, OperationType.LIST, path)
                throw unwrapped
            }
    }

    fun observeMatches(uid: String): Flow<List<MatchScoreEntity>> {
        val path = "users/$uid/matches"
        return matchesCol(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        MatchScoreFirestore::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )?.toEntity()
                }
            }
            .catch { cause ->
                val unwrapped = cause as? FirebaseFirestoreException ?: cause
                handleFirestoreError(unwrapped, OperationType.LIST, path)
                throw unwrapped
            }
    }

    suspend fun hasAnyRemoteData(uid: String): Result<Boolean> {
        val path = "users/$uid"
        return try {
            val recAny = !recordsCol(uid).limit(1).get().await().isEmpty
            val playerAny = !playersCol(uid).limit(1).get().await().isEmpty
            val matchAny = !matchesCol(uid).limit(1).get().await().isEmpty
            Result.success(recAny || playerAny || matchAny)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertRecord(record: CourtRecordEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(record.id)
        val path = "users/$uid/records/$docId"
        return try {
            val ref = recordsCol(uid).document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(record.toFirestoreUpdateMap()).await()
            } else {
                ref.set(record.toFirestoreCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecord(entityId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(entityId)
        val path = "users/$uid/records/$docId"
        return try {
            recordsCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteRecords(entityIds: List<String>): Result<Unit> {
        if (entityIds.isEmpty()) return Result.success(Unit)
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid/records"
        return try {
            entityIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { entityId ->
                    batch.delete(recordsCol(uid).document(firestoreDocId(entityId)))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertPlayer(player: PlayerEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(player.name.trim())
        val path = "users/$uid/players/$docId"
        return try {
            val ref = playersCol(uid).document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(player.toFirestoreUpdateMap()).await()
            } else {
                ref.set(player.toFirestoreCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePlayer(name: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(name.trim())
        val path = "users/$uid/players/$docId"
        return try {
            playersCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMatch(match: MatchScoreEntity): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(match.id)
        val path = "users/$uid/matches/$docId"
        return try {
            val ref = matchesCol(uid).document(docId)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(match.toFirestoreUpdateMap()).await()
            } else {
                ref.set(match.toFirestoreCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(entityId: String): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docId = firestoreDocId(entityId)
        val path = "users/$uid/matches/$docId"
        return try {
            matchesCol(uid).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun pushAllLocal(
        records: List<CourtRecordEntity>,
        players: List<PlayerEntity>,
        matches: List<MatchScoreEntity>,
    ): Result<Int> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val path = "users/$uid"
        return try {
            var count = 0
            players.forEach {
                upsertPlayer(it).getOrThrow()
                count++
            }
            records.forEach {
                upsertRecord(it).getOrThrow()
                count++
            }
            matches.forEach {
                upsertMatch(it).getOrThrow()
                count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAllOnce(uid: String): Result<Triple<List<CourtRecordEntity>, List<PlayerEntity>, List<MatchScoreEntity>>> {
        val path = "users/$uid"
        return try {
            val recDocs = recordsCol(uid).get().await().documents.mapNotNull {
                it.toObject(CourtRecordFirestore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toEntity()
            }
            val playerDocs = playersCol(uid).get().await().documents.mapNotNull {
                it.toObject(PlayerProfileFirestore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toEntity()
            }.sortedWith(compareBy<PlayerEntity> { it.sortOrder }.thenBy { it.name })
            val matchDocs = matchesCol(uid).get().await().documents.mapNotNull {
                it.toObject(MatchScoreFirestore::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toEntity()
            }
            Result.success(Triple(recDocs, playerDocs, matchDocs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }
}
