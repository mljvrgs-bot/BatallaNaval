package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

typealias PlacedShipsMap = Map<ShipType, Ship>

class ShipPlacementViewModel(private val session: GameSession = GameSession.preview()) : ViewModel() {
    val state = session.state
    val busy = session.busy
    val error = session.error
    val storageError = session.storageError
    val board = state.map { it?.getBoard(session.playerId) ?: Board() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, state.value?.getBoard(session.playerId) ?: Board())
    val placedShips = board.map { b -> b.ships.associateBy { it.type } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, board.value.ships.associateBy { it.type })
    private val _selectedShipType = MutableStateFlow<ShipType?>(ShipType.CARRIER)
    val selectedShipType = _selectedShipType.asStateFlow()
    private val _currentOrientation = MutableStateFlow(Orientation.HORIZONTAL)
    val currentOrientation = _currentOrientation.asStateFlow()

    fun setOrientation(orientation: Orientation) { _currentOrientation.value = orientation }
    fun selectShipType(type: ShipType) { _selectedShipType.value = type }
    fun startLocal(name: String) = viewModelScope.launch { session.startLocal(name) }
    fun restore(gameId: String) = viewModelScope.launch { session.restore(gameId) }
    fun placeShip(start: Coordinate) {
        if (busy.value) return
        val type = selectedShipType.value ?: return
        val orientation = currentOrientation.value
        viewModelScope.launch {
            if (session.dispatch(GameAction.PlaceShip(session.playerId, type.name.lowercase(), type, start, orientation))) {
                val ships = state.value?.getBoard(session.playerId)?.ships.orEmpty()
                _selectedShipType.value = ShipType.entries.firstOrNull { t -> ships.none { it.type == t } }
            }
        }
    }
    fun removeShip(shipId: String) = viewModelScope.launch { session.dispatch(GameAction.RemoveShip(session.playerId, shipId)) }
    fun isPlacementComplete() = state.value?.getBoard(session.playerId)?.isFleetComplete == true
    fun confirmPlacement() = viewModelScope.launch { session.dispatch(GameAction.ConfirmPlacement(session.playerId)) }
}
