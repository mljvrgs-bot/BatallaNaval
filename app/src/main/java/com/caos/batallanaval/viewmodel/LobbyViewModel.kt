package com.caos.batallanaval.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.caos.batallanaval.data.remote.FirebaseLobbyService
import com.caos.batallanaval.data.remote.OnlineRoom
import com.caos.batallanaval.data.repository.OnlineLobbyRepositoryImpl
import com.caos.batallanaval.domain.repository.OnlineLobbyRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LobbyViewModel(
    private val lobbyRepository: OnlineLobbyRepository = OnlineLobbyRepositoryImpl(),
    private val lobbyService: FirebaseLobbyService = FirebaseLobbyService()
) : ViewModel() {

    private val _roomCode = MutableStateFlow("")
    val roomCode: StateFlow<String> = _roomCode.asStateFlow()

    private val _isWaitingOpponent = MutableStateFlow(false)
    val isWaitingOpponent: StateFlow<Boolean> = _isWaitingOpponent.asStateFlow()

    private val _isMatchReady = MutableStateFlow(false)
    val isMatchReady: StateFlow<Boolean> = _isMatchReady.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _activeRoom = MutableStateFlow<OnlineRoom?>(null)
    val activeRoom: StateFlow<OnlineRoom?> = _activeRoom.asStateFlow()

    private var roomObserverJob: Job? = null

    fun createNewRoom() {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val code = lobbyRepository.createRoom()
                _roomCode.value = code
                _isWaitingOpponent.value = true
                observeRoomState(code)
            } catch (e: Exception) {
                _errorMessage.value = "Error al crear sala: ${e.localizedMessage ?: "Intenta de nuevo"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun joinExistingRoom(code: String) {
        if (code.length != 6) {
            _errorMessage.value = "El código debe tener 6 dígitos"
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                val joined = lobbyRepository.joinRoom(code)
                if (joined) {
                    _roomCode.value = code
                    observeRoomState(code)
                    _isMatchReady.value = true
                } else {
                    _errorMessage.value = "Sala no encontrada, llena o ya iniciada"
                }
            } catch (e: Exception) {
                _errorMessage.value = "Error al unirse: ${e.localizedMessage ?: "Intenta de nuevo"}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun observeRoomState(code: String) {
        roomObserverJob?.cancel()
        roomObserverJob = viewModelScope.launch {
            lobbyService.observeRoom(code).collect { room ->
                _activeRoom.value = room
                if (room != null && room.guestId.isNotBlank() && room.status == "PLACEMENT") {
                    _isWaitingOpponent.value = false
                    _isMatchReady.value = true
                }
            }
        }
    }

    fun resetLobbyState() {
        roomObserverJob?.cancel()
        _roomCode.value = ""
        _isWaitingOpponent.value = false
        _isMatchReady.value = false
        _errorMessage.value = null
        _activeRoom.value = null
    }
}