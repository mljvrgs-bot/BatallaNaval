package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class NewLifeViewModel(private val session: GameSession = GameSession.preview()) : ViewModel() {
    val state = session.state
    val busy = session.busy
    val error = session.error
    val storageError = session.storageError
    val pending = state.map { it?.pendingRecovery }
        .stateIn(viewModelScope, SharingStarted.Eagerly, state.value?.pendingRecovery)
    private val _orientation = MutableStateFlow(Orientation.HORIZONTAL)
    val orientation = _orientation.asStateFlow()
    fun setOrientation(value: Orientation) { _orientation.value = value }
    fun accept() = viewModelScope.launch {
        session.dispatch(GameAction.ActivateMechanic(session.playerId, SpecialMechanicType.NEW_LIFE))
    }
    fun recover(coordinate: Coordinate) = viewModelScope.launch {
        session.dispatch(GameAction.RecoverShip(session.playerId, coordinate, orientation.value))
    }
    fun decline() = viewModelScope.launch { session.dispatch(GameAction.DeclineNewLife(session.playerId)) }
}
