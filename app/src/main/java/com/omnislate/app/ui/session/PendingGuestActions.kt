package com.omnislate.app.ui.session

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.MatchState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Predict every tap immediately, but only send the head until the host replies.
 * Otherwise a later request arriving first can acknowledge a lost earlier request.
 * Resending must reuse each original ID so the host can ignore duplicates.
 */
internal class PendingGuestActions {
    data class Request(val clientActionId: String, val action: GameAction)

    private val requests = ArrayDeque<Request>()

    private val _inFlight = MutableStateFlow<String?>(null)
    val inFlight = _inFlight.asStateFlow()
    private val _full = MutableStateFlow(false)
    val full = _full.asStateFlow()
    val next get() = requests.firstOrNull()

    fun enqueue(clientActionId: String, action: GameAction): Boolean {
        if (_full.value) return false
        requests.addLast(Request(clientActionId, action))
        updateStatus()
        return true
    }

    fun acknowledge(clientActionId: String?): Boolean {
        if (clientActionId == null || clientActionId != next?.clientActionId) return false
        requests.removeFirst()
        updateStatus()
        return true
    }

    private fun updateStatus() {
        _inFlight.value = next?.clientActionId
        _full.value = requests.size >= MAX_PENDING
    }

    fun replay(authoritative: MatchState): MatchState =
        requests.fold(authoritative) { state, request -> GameReducer.reduce(state, request.action) }

    fun snapshot(): List<Request> = requests.toList()

    fun clear() {
        requests.clear()
        updateStatus()
    }

    private companion object {
        const val MAX_PENDING = 32
    }
}
