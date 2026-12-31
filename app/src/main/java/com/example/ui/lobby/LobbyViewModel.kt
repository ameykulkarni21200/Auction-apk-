package com.example.ui.lobby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuctionMembership
import com.example.data.AuctionRepository
import com.example.data.UiState
import com.example.data.unwrapFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface LobbyEvent {
    data class OpenRoom(val roomCode: String) : LobbyEvent
    data class ShowMessage(val text: String) : LobbyEvent
}

class LobbyViewModel(
    private val repository: AuctionRepository,
    val currentUserId: String,
    val defaultDisplayName: String,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<LobbyEvent>()
    val events: SharedFlow<LobbyEvent> = _events.asSharedFlow()

    val membershipsState: StateFlow<UiState<List<AuctionMembership>>> =
        repository.observeMemberships(currentUserId)
            .map<List<AuctionMembership>, UiState<List<AuctionMembership>>> { UiState.Success(it) }
            .catch { error ->
                val unwrapped = error.unwrapFirestoreException()
                if (unwrapped === error && error is CancellationException) throw error
                emit(UiState.Error(unwrapped.message ?: "Failed to load your auctions"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(defaultDisplayName)
        }
    }

    fun createAuction(title: String, fixedPlayers: Int, hostName: String, startingPurse: Long) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createAuction(
                title = title,
                fixedPlayersPerTeam = fixedPlayers,
                auctioneerName = hostName,
                startingPurse = startingPurse,
            )
            _isBusy.value = false
            result.onSuccess { code ->
                _events.emit(LobbyEvent.OpenRoom(code))
            }.onFailure { err ->
                _events.emit(LobbyEvent.ShowMessage(err.message ?: "Could not create auction"))
            }
        }
    }

    fun joinAuction(roomCode: String, bidderName: String) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.joinAuctionByCode(
                rawCode = roomCode,
                bidderNameInput = bidderName,
            )
            _isBusy.value = false
            result.onSuccess { code ->
                _events.emit(LobbyEvent.OpenRoom(code))
            }.onFailure { err ->
                _events.emit(LobbyEvent.ShowMessage(err.message ?: "Could not join room"))
            }
        }
    }

    fun removeFromList(roomCode: String) {
        viewModelScope.launch {
            repository.leaveMembership(roomCode).onFailure { err ->
                _events.emit(LobbyEvent.ShowMessage(err.message ?: "Could not remove auction"))
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
