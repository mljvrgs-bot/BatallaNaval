package com.caos.batallanaval.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class OnlineRoom(
    val roomCode: String = "",
    val hostId: String = "",
    val guestId: String = "",
    val status: String = "WAITING", // WAITING, PLACEMENT, BATTLE, FINISHED
    val selectedMechanics: List<String> = emptyList(),
    val hostReady: Boolean = false,
    val guestReady: Boolean = false,
    val currentTurnPlayerId: String = "",
    val winnerId: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

class FirebaseLobbyService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val roomsRef = database.reference.child("rooms")

    private val availableMechanicsPool = listOf(
        "REINFORCEMENT",
        "RADAR",
        "DOUBLE_TURN",
        "REPAIR",
        "NEW_LIFE"
    )

    suspend fun createRoomCode(): String {
        val uid = auth.currentUser?.uid ?: "guest_${(1000..9999).random()}"
        var code: String
        var exists: Boolean

        do {
            code = (100000..999999).random().toString()
            exists = roomsRef.child(code).get().await().exists()
        } while (exists)

        // Seleccionar aleatoriamente 3 mecánicas compartidas para toda la partida
        val sharedMechanics = availableMechanicsPool.shuffled().take(3)

        val room = OnlineRoom(
            roomCode = code,
            hostId = uid,
            status = "WAITING",
            selectedMechanics = sharedMechanics,
            currentTurnPlayerId = uid
        )

        roomsRef.child(code).setValue(room).await()
        return code
    }

    suspend fun validateRoomCode(code: String): Boolean {
        if (code.length != 6) return false
        val uid = auth.currentUser?.uid ?: "guest_${(1000..9999).random()}"
        val roomSnapshot = roomsRef.child(code).get().await()
        val room = roomSnapshot.getValue(OnlineRoom::class.java) ?: return false

        if (room.status != "WAITING") return false
        if (room.hostId == uid) return true
        if (room.guestId.isNotBlank() && room.guestId != uid) return false

        roomsRef.child(code).updateChildren(
            mapOf(
                "guestId" to uid,
                "status" to "PLACEMENT"
            )
        ).await()
        return true
    }

    fun observeRoom(roomCode: String): Flow<OnlineRoom?> = callbackFlow {
        val ref = roomsRef.child(roomCode)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                trySend(snapshot.getValue(OnlineRoom::class.java))
            }
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        ref.addValueEventListener(listener)
        awaitClose { ref.removeEventListener(listener) }
    }

    suspend fun abandonRoom(roomCode: String) {
        val uid = auth.currentUser?.uid ?: return
        val room = roomsRef.child(roomCode).get().await().getValue(OnlineRoom::class.java) ?: return
        val winner = if (room.hostId == uid) room.guestId else room.hostId
        roomsRef.child(roomCode).updateChildren(
            mapOf(
                "status" to "FINISHED",
                "winnerId" to winner
            )
        ).await()
    }
}