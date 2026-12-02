package com.caos.batallanaval.data.remote

import com.caos.batallanaval.domain.model.AppNotification
import com.caos.batallanaval.domain.model.MatchRecord
import com.caos.batallanaval.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirebaseSocialService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val currentUid: String?
        get() = auth.currentUser?.uid

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun observeUserProfile(): Flow<UserProfile?> = callbackFlow {
        val uid = currentUid ?: run { trySend(null); close(); return@callbackFlow }
        val ref = database.reference.child("users").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(UserProfile::class.java))
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeRecentMatches(): Flow<List<MatchRecord>> = callbackFlow {
        val uid = currentUid ?: run { trySend(emptyList()); close(); return@callbackFlow }
        val ref = database.reference.child("match_history").child(uid).limitToLast(10)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val list = snapshot.children.mapNotNull { it.getValue(MatchRecord::class.java) }
                    .sortedByDescending { it.timestamp }
                trySend(list)
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun recordMatchResult(won: Boolean, score: Int) {
        val uid = currentUid ?: return
        val userRef = database.reference.child("users").child(uid)
        val current = userRef.get().await().getValue(UserProfile::class.java) ?: return

        val updatedGames = current.gamesPlayed + 1
        val updatedProfile = current.copy(
            gamesPlayed = updatedGames,
            wins = if (won) current.wins + 1 else current.wins,
            losses = if (!won) current.losses + 1 else current.losses,
            bestScore = maxOf(current.bestScore, score),
            dailyScore = current.dailyScore + score
        )
        userRef.setValue(updatedProfile).await()

        val historyRef = database.reference.child("match_history").child(uid).push()
        historyRef.setValue(
            MatchRecord(
                id = historyRef.key.orEmpty(),
                runNumber = updatedGames,
                won = won,
                score = score
            )
        ).await()

        database.reference.child("daily_leaderboards").child(todayKey()).child(uid)
            .setValue(updatedProfile).await()

        pushNotification(
            uid = uid,
            title = if (won) "Victoria naval" else "Partida finalizada",
            message = "Run #$updatedGames completada con $score pts."
        )
    }

    fun observeGlobalLeaderboard(): Flow<List<UserProfile>> = callbackFlow {
        val ref = database.reference.child("users").orderByChild("bestScore").limitToLast(20)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.children.mapNotNull { it.getValue(UserProfile::class.java) }
                    .sortedByDescending { it.bestScore })
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeDailyLeaderboard(): Flow<List<UserProfile>> = callbackFlow {
        val ref = database.reference.child("daily_leaderboards").child(todayKey())
            .orderByChild("dailyScore").limitToLast(20)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.children.mapNotNull { it.getValue(UserProfile::class.java) }
                    .sortedByDescending { it.dailyScore })
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    fun observeNotifications(): Flow<List<AppNotification>> = callbackFlow {
        val uid = currentUid ?: run { trySend(emptyList()); close(); return@callbackFlow }
        val ref = database.reference.child("notifications").child(uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.children.mapNotNull { it.getValue(AppNotification::class.java) }
                    .sortedByDescending { it.timestamp })
            }
            override fun onCancelled(error: DatabaseError) { close(error.toException()) }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun pushNotification(uid: String, title: String, message: String, roomCode: String? = null) {
        val ref = database.reference.child("notifications").child(uid).push()
        ref.setValue(
            AppNotification(
                id = ref.key.orEmpty(),
                title = title,
                message = message,
                isRead = false,
                roomCode = roomCode
            )
        ).await()
    }

    suspend fun markAllNotificationsAsRead() {
        val uid = currentUid ?: return
        val snapshot = database.reference.child("notifications").child(uid).get().await()
        snapshot.children.forEach { child ->
            child.ref.child("isRead").setValue(true)
        }
    }
}