package com.example.ui.room

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AuctionRepository
import com.example.data.AuctionRoom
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

sealed interface RoomEvent {
    data class Toast(val message: String, val isSuccess: Boolean = false) : RoomEvent
}

class AuctionRoomViewModel(
    private val repository: AuctionRepository,
    val roomCode: String,
    val currentUserId: String,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<RoomEvent>()
    val events: SharedFlow<RoomEvent> = _events.asSharedFlow()

    val roomState: StateFlow<UiState<AuctionRoom>> =
        repository.observeAuction(roomCode)
            .map<AuctionRoom?, UiState<AuctionRoom>> { room ->
                if (room == null) UiState.Error("This auction room no longer exists.")
                else UiState.Success(room)
            }
            .catch { error ->
                val unwrapped = error.unwrapFirestoreException()
                if (unwrapped === error && error is CancellationException) throw error
                emit(UiState.Error(unwrapped.message ?: "Failed to sync auction room"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    private fun runAction(
        successMessage: String? = null,
        block: suspend () -> Result<Unit>,
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = block()
            _isBusy.value = false
            res.onSuccess {
                if (!successMessage.isNullOrBlank()) {
                    _events.emit(RoomEvent.Toast(successMessage, isSuccess = true))
                }
            }.onFailure { err ->
                _events.emit(RoomEvent.Toast(err.message ?: "Action failed", isSuccess = false))
            }
        }
    }

    fun updateFixedPlayers(newFixed: Int) = runAction("Fixed players updated to $newFixed") {
        repository.updateFixedPlayersPerTeam(roomCode, newFixed)
    }

    fun updateStartingPurse(newPurse: Long) = runAction(
        "Total purse updated to ₹$newPurse (base ₹${com.example.data.AuctionConstants.basePriceForPurse(newPurse)})"
    ) {
        repository.updateStartingPurse(roomCode, newPurse)
    }

    fun updateBasePrice(newBasePrice: Long) = runAction(
        "Base price updated to ₹$newBasePrice"
    ) {
        repository.updateBasePrice(roomCode, newBasePrice)
    }

    fun updateBidIncrement(newIncrement: Long) = runAction(
        "Bid increment updated to +₹$newIncrement"
    ) {
        repository.updateBidIncrement(roomCode, newIncrement)
    }

    fun passCounterBid(byAuctioneer: Boolean) = runAction {
        repository.passCounterBidTurn(roomCode, byAuctioneer = byAuctioneer)
    }

    fun addPlayersBatch(rawNames: String, defaultRole: String) {
        if (_isBusy.value) return
        val entries = rawNames
            .split("\n", ",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                if (line.contains("-")) {
                    val parts = line.split("-", limit = 2)
                    parts[0].trim() to parts[1].trim().ifBlank { defaultRole }
                } else {
                    line to defaultRole
                }
            }
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addPlayers(roomCode, entries)
            _isBusy.value = false
            res.onSuccess { count ->
                _events.emit(RoomEvent.Toast("Added $count player${if (count == 1) "" else "s"}", isSuccess = true))
            }.onFailure { err ->
                _events.emit(RoomEvent.Toast(err.message ?: "Could not add players"))
            }
        }
    }

    fun removePlayer(playerId: String) = runAction("Player removed") {
        repository.removePlayer(roomCode, playerId)
    }

    fun addManualBidder(name: String) = runAction("Bidder added") {
        repository.addManualBidder(roomCode, name)
    }

    fun removeBidder(bidderId: String) = runAction("Bidder removed") {
        repository.removeManualBidder(roomCode, bidderId)
    }

    fun bringPlayerLive(playerId: String? = null) = runAction {
        repository.bringPlayerLive(roomCode, playerId)
    }

    fun placeMyBid(amount: Long) = runAction {
        repository.placeBid(
            roomCode = roomCode,
            bidderId = currentUserId,
            bidAmount = amount,
            onBehalfOfManual = false,
        )
    }

    fun placeAuctioneerPaddleBid(bidderId: String, amount: Long) = runAction {
        repository.placeBid(
            roomCode = roomCode,
            bidderId = bidderId,
            bidAmount = amount,
            onBehalfOfManual = true,
        )
    }

    fun sellActivePlayer() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.sellActivePlayer(roomCode)
            _isBusy.value = false
            res.onSuccess { msg ->
                _events.emit(RoomEvent.Toast(msg, isSuccess = true))
            }.onFailure { err ->
                _events.emit(RoomEvent.Toast(err.message ?: "Could not mark player sold"))
            }
        }
    }

    fun markUnsold() = runAction("Player marked unsold") {
        repository.markActivePlayerUnsold(roomCode)
    }

    fun undoLastBid() = runAction("Last bid undone") {
        repository.undoLastBid(roomCode)
    }

    fun requeueUnsold() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.requeueUnsoldPlayers(roomCode)
            _isBusy.value = false
            res.onSuccess { count ->
                _events.emit(
                    RoomEvent.Toast(
                        if (count > 0) "Re-queued $count unsold player${if (count == 1) "" else "s"}" else "No unsold players",
                        isSuccess = count > 0,
                    )
                )
            }.onFailure { err ->
                _events.emit(RoomEvent.Toast(err.message ?: "Failed to re-queue"))
            }
        }
    }

    fun finishAuction() = runAction("Auction finished!") {
        repository.finishAuction(roomCode)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
