package com.caos.batallanaval.data.remote

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class RemoteActionEvent(
    val id: String = "",
    val revision: Int = 0,
    val senderId: String = "",
    val actionType: String = "", // ATTACK, MECHANIC, NEW_LIFE, SURRENDER
    val payloadJson: String = "", // Acción o resultado serializado con Gson
    val nextTurnPlayerId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

class FirebaseGameSyncService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val roomsRef = database.reference.child("rooms")

    private val currentUid: String
        get() = auth.currentUser?.uid ?: "guest"

    /**
     * Guarda la flota del jugador en un nodo privado por UID para evitar que el rival
     * lea las posiciones ocultas, y marca al jugador como listo.
     */
    suspend fun submitPrivateBoard(roomCode: String, serializedBoardJson: String, isHost: Boolean) {
        val roomRef = roomsRef.child(roomCode)
        roomRef.child("privateBoards").child(currentUid).setValue(serializedBoardJson).await()

        val readyKey = if (isHost) "hostReady" else "guestReady"
        roomRef.child(readyKey).setValue(true).await()

        val snapshot = roomRef.get().await()
        val hostReady = snapshot.child("hostReady").getValue(Boolean::class.java) ?: false
        val guestReady = snapshot.child("guestReady").getValue(Boolean::class.java) ?: false

        if (hostReady && guestReady) {
            roomRef.child("status").setValue("BATTLE").await()
        }
    }

    /**
     * Publica una acción ejecutada localmente por el motor (ataque, ficha, comodín,
     * mecánica especial o recuperación de Nueva Vida) con control de revisión.
     */
    suspend fun publishAction(
        roomCode: String,
        revision: Int,
        actionType: String,
        payloadJson: String,
        nextTurnPlayerId: String
    ) {
        val roomRef = roomsRef.child(roomCode)
        val actionRef = roomRef.child("actions").push()
        val event = RemoteActionEvent(
            id = actionRef.key.orEmpty(),
            revision = revision,
            senderId = currentUid,
            actionType = actionType,
            payloadJson = payloadJson,
            nextTurnPlayerId = nextTurnPlayerId
        )
        actionRef.setValue(event).await()
        roomRef.child("currentTurnPlayerId").setValue(nextTurnPlayerId).await()
    }

    /**
     * Escucha en tiempo real únicamente las acciones enviadas por el oponente
     * para aplicarlas sobre el GameEngine local.
     */
    fun observeOpponentActions(roomCode: String): Flow<RemoteActionEvent> = callbackFlow {
        val actionsRef = roomsRef.child(roomCode).child("actions")
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                val event = snapshot.getValue(RemoteActionEvent::class.java) ?: return
                if (event.senderId != currentUid) {
                    trySend(event)
                }
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onChildRemoved(snapshot: DataSnapshot) {}
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                close(error.toException())
            }
        }
        actionsRef.addChildEventListener(listener)
        awaitClose { actionsRef.removeEventListener(listener) }
    }

    suspend fun finishOnlineMatch(roomCode: String, winnerId: String) {
        roomsRef.child(roomCode).updateChildren(
            mapOf(
                "status" to "FINISHED",
                "winnerId" to winnerId
            )
        ).await()
    }
}