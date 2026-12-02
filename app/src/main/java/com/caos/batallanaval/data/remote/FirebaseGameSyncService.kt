package com.caos.batallanaval.data.remote

import com.caos.batallanaval.domain.model.Board
import com.caos.batallanaval.domain.model.Cell
import com.caos.batallanaval.domain.model.CellState
import com.caos.batallanaval.domain.model.Coordinate
import com.caos.batallanaval.domain.model.Orientation
import com.caos.batallanaval.domain.model.Ship
import com.caos.batallanaval.domain.model.ShipType
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

data class RemoteActionEvent(
    val id: String = "",
    val revision: Int = 0,
    val senderId: String = "",
    val actionType: String = "", // ATTACK, ATTACK_RESULT, MECHANIC, NEW_LIFE, SURRENDER
    val row: Int = -1,
    val col: Int = -1,
    val hitResult: String = "", // WATER, HIT, SUNK
    val sunkShipType: String = "",
    val mechanicName: String = "",
    val nextTurnPlayerId: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

class FirebaseGameSyncService(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val roomsRef = database.reference.child("rooms")

    val currentUid: String
        get() = auth.currentUser?.uid ?: "guest"

    /**
     * Guarda la flota del jugador en /rooms/{roomCode}/privateBoards/{uid}
     * (solo legible por su dueño) y marca al jugador como listo.
     */
    suspend fun submitPrivateBoard(roomCode: String, board: Board, isHost: Boolean) {
        val roomRef = roomsRef.child(roomCode)
        val serialized = serializeBoard(board)
        roomRef.child("privateBoards").child(currentUid).setValue(serialized).await()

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
     * Escucha cambios en el estado de la sala (WAITING -> PLACEMENT -> BATTLE -> FINISHED)
     */
    fun observeRoomStatus(roomCode: String): Flow<OnlineRoom?> = callbackFlow {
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

    /**
     * Publica una acción de juego con revisión secuencial.
     */
    suspend fun publishAction(roomCode: String, event: RemoteActionEvent) {
        val roomRef = roomsRef.child(roomCode)
        val actionRef = roomRef.child("actions").push()
        val finalEvent = event.copy(
            id = actionRef.key.orEmpty(),
            senderId = currentUid,
            timestamp = System.currentTimeMillis()
        )
        actionRef.setValue(finalEvent).await()
        if (finalEvent.nextTurnPlayerId.isNotBlank()) {
            roomRef.child("currentTurnPlayerId").setValue(finalEvent.nextTurnPlayerId).await()
        }
    }

    /**
     * Escucha únicamente las acciones enviadas por el oponente.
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

    private fun serializeBoard(board: Board): String {
        val root = JSONObject()
        root.put("size", board.size)
        val shipsArr = JSONArray()
        board.ships.forEach { ship ->
            val sObj = JSONObject()
            sObj.put("id", ship.id)
            sObj.put("type", ship.type.name)
            sObj.put("orientation", ship.orientation.name)
            val posArr = JSONArray()
            ship.positions.forEach { c ->
                posArr.put(JSONObject().put("r", c.row).put("c", c.col))
            }
            sObj.put("positions", posArr)
            shipsArr.put(sObj)
        }
        root.put("ships", shipsArr)
        return root.toString()
    }
}