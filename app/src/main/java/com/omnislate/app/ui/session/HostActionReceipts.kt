package com.omnislate.app.ui.session

import com.omnislate.app.game.model.GameAction
import com.omnislate.app.game.model.GameReducer
import com.omnislate.app.game.model.MatchState

/** Accessed on the session's main dispatcher. Retries from one seat cannot evict another's IDs. */
internal class HostActionReceipts {
    private val recent = mutableMapOf<String, LinkedHashSet<String>>()

    fun shouldApply(state: MatchState, seat: String, id: String?, action: GameAction): Boolean {
        if (id != null && recent[seat]?.contains(id) == true) return false
        if (GameReducer.isActionAuthorized(state, seat, action, isMultiplayer = true)) return true

        // A rejected prediction is final, too. Echo its ID without changing the board or undo history.
        record(seat, id)
        return false
    }

    fun record(seat: String, id: String?) {
        if (id == null) return
        val ids = recent.getOrPut(seat) { linkedSetOf() }
        ids.add(id)
        if (ids.size > 128) ids.remove(ids.first())
    }

    fun latest(): Map<String, String> = recent.mapValues { it.value.last() }
    fun clear() = recent.clear()
}
