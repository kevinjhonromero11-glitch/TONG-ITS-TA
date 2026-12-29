package com.example.data

import android.content.Context
import com.example.R
import com.example.game.model.TableConfig
import com.example.game.rules.RulesConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class TongitsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.GET, "users/$userId")
                }
                throw error
            }

    fun observeReferrals(userId: String): Flow<List<ReferralRecord>> =
        db.collection("users").document(userId).collection("referrals")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ReferralRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "users/$userId/referrals")
                }
                throw error
            }

    fun observeMyRooms(userId: String): Flow<List<GameRoom>> =
        db.collection("rooms")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsErr ?: error, OperationType.LIST, "rooms")
                }
                throw error
            }

    suspend fun ensureUserProfile(
        userId: String,
        fallbackName: String,
        rules: RulesConfig,
    ): Result<UserProfile> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val docRef = db.collection("users").document(uid)
        val snap = docRef.get().await()
        val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        if (existing != null) {
            Result.success(existing)
        } else {
            val cleanName = fallbackName.trim().take(16).ifBlank { "Player" }
            val safeName = if (cleanName.length < 2) "Player" else cleanName
            val code = generateReferralCode(uid)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "avatarKey" to "kuya",
                "coins" to rules.economy.startingCoins,
                "referralCode" to code,
                "profileCompleted" to false,
                "gamesPlayed" to 0L,
                "gamesWon" to 0L,
                "tongitsWins" to 0L,
                "invitesCompleted" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val created = docRef.get().await()
                .toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    avatarKey = "kuya",
                    coins = rules.economy.startingCoins,
                    referralCode = code,
                )
            Result.success(created)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun updateProfileSetup(
        userId: String,
        displayName: String,
        avatarKey: String,
        avatarUri: String?,
        referredBy: String?,
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val trimmedName = displayName.trim()
        require(trimmedName.length in 2..16) { "Display name must be 2-16 characters." }
        val updates = mutableMapOf<String, Any>(
            "displayName" to trimmedName,
            "avatarKey" to avatarKey,
            "profileCompleted" to true,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (!avatarUri.isNullOrBlank()) {
            updates["avatarUri"] = avatarUri.take(500)
        }
        val cleanRef = referredBy?.trim()?.uppercase()?.take(12)
        if (!cleanRef.isNullOrBlank()) {
            updates["referredBy"] = cleanRef
        }
        db.collection("users").document(uid).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun recordMatchResult(
        userId: String,
        coinDelta: Long,
        didWin: Boolean,
        wasTongits: Boolean,
        currentCoins: Long,
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val safeBalance = (currentCoins + coinDelta).coerceAtLeast(0L)
        val updates = mutableMapOf<String, Any>(
            "coins" to safeBalance,
            "gamesPlayed" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (didWin) updates["gamesWon"] = FieldValue.increment(1L)
        if (wasTongits) updates["tongitsWins"] = FieldValue.increment(1L)
        db.collection("users").document(uid).update(updates).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
        Result.failure(e)
    }

    suspend fun logReferralInvite(
        userId: String,
        inviteeLabel: String,
        referralCode: String,
        rewardCoins: Long,
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val cleanLabel = inviteeLabel.trim().take(30).ifBlank { "Friend Invite" }
        val docRef = db.collection("users").document(uid).collection("referrals").document()
        val payload = mapOf(
            "inviteeLabel" to cleanLabel,
            "referralCode" to referralCode.uppercase().take(12),
            "status" to "PENDING",
            "rewardCoins" to rewardCoins,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "users/$userId/referrals")
        Result.failure(e)
    }

    suspend fun createOnlineRoom(
        userId: String,
        hostName: String,
        table: TableConfig,
        buyIn: Long,
        maxPlayers: Int,
    ): Result<GameRoom> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val roomCode = generateRoomCode()
        val safeHost = hostName.trim().take(16).let { if (it.length < 2) "Host" else it }
        val payload = mapOf(
            "roomCode" to roomCode,
            "hostUid" to uid,
            "hostName" to safeHost,
            "tableId" to table.tableId,
            "tableName" to table.tableName,
            "status" to "WAITING",
            "maxPlayers" to maxPlayers.coerceIn(2, 4).toLong(),
            "memberUids" to listOf(uid),
            "potCoins" to buyIn.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        db.collection("rooms").document(roomCode).set(payload).await()
        Result.success(
            GameRoom(
                id = roomCode,
                roomCode = roomCode,
                hostUid = uid,
                hostName = safeHost,
                tableId = table.tableId,
                tableName = table.tableName,
                status = "WAITING",
                maxPlayers = maxPlayers.coerceIn(2, 4).toLong(),
                memberUids = listOf(uid),
                potCoins = buyIn,
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "rooms")
        Result.failure(e)
    }

    suspend fun joinOnlineRoom(
        userId: String,
        roomCode: String,
        buyIn: Long,
    ): Result<GameRoom> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val cleanCode = roomCode.trim().uppercase()
        require(cleanCode.matches(Regex("^[A-Z0-9]{6}$"))) { "Room code must be 6 letters or numbers." }
        val docRef = db.collection("rooms").document(cleanCode)
        val snap = docRef.get().await()
        val room = snap.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: return Result.failure(IllegalArgumentException("Room $cleanCode not found."))
        if (uid !in room.memberUids) {
            if (room.status != "WAITING") {
                return Result.failure(IllegalStateException("Room $cleanCode already started."))
            }
            if (room.memberUids.size >= room.maxPlayers.toInt()) {
                return Result.failure(IllegalStateException("Room $cleanCode is full."))
            }
            docRef.update(
                mapOf(
                    "memberUids" to room.memberUids + uid,
                    "potCoins" to (room.potCoins + buyIn),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        val refreshed = docRef.get().await()
            .toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: room
        Result.success(refreshed)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "rooms/$roomCode")
        Result.failure(e)
    }

    suspend fun deleteAccountData(userId: String): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed." }
        val refs = db.collection("users").document(uid).collection("referrals").get().await()
        refs.documents.forEach { it.reference.delete().await() }
        db.collection("users").document(uid).delete().await()
        auth.currentUser?.delete()?.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "users/$userId")
        Result.failure(e)
    }

    companion object {
        private val CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray()

        fun generateRoomCode(random: Random = Random.Default): String =
            buildString { repeat(6) { append(CODE_CHARS[random.nextInt(CODE_CHARS.size)]) } }

        fun generateReferralCode(uid: String): String {
            val seed = uid.filter { it.isLetterOrDigit() }.uppercase()
            val prefix = seed.take(4).padEnd(4, 'T')
            val suffix = (uid.hashCode().toUInt() % 9000u + 1000u).toString()
            return "TA$prefix$suffix".take(10)
        }
    }
}
