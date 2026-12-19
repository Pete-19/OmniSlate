package com.omnislate.app.ui

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps overlapping operations independent. Match loading takes precedence over deck work. */
internal class LoadingController {
    private val loadingTokensLock = Any()
    private val activeLoadingTokens = LinkedHashMap<Long, AppLoadingState>()
    private var nextLoadingTokenId = 1L

    private val _activeLoadingState = MutableStateFlow<AppLoadingState?>(null)
    val activeLoadingState: StateFlow<AppLoadingState?> = _activeLoadingState.asStateFlow()

    private fun publishActiveLoadingStateLocked() {
        val values = activeLoadingTokens.values
        _activeLoadingState.value = values.lastOrNull { it.kind == AppLoadingKind.MATCH }
            ?: values.lastOrNull()
    }

    fun begin(
        kind: AppLoadingKind,
        title: String,
        subtitle: String? = null,
        blocksInput: Boolean = true
    ): Long = synchronized(loadingTokensLock) {
        val token = nextLoadingTokenId++
        activeLoadingTokens[token] = AppLoadingState(
            kind = kind,
            title = title,
            subtitle = subtitle,
            blocksInput = blocksInput
        )
        publishActiveLoadingStateLocked()
        token
    }

    fun update(
        token: Long,
        title: String? = null,
        subtitle: String? = null
    ) = synchronized(loadingTokensLock) {
        val existing = activeLoadingTokens[token] ?: return
        activeLoadingTokens[token] = existing.copy(
            title = title ?: existing.title,
            subtitle = subtitle ?: existing.subtitle
        )
        publishActiveLoadingStateLocked()
    }

    fun end(token: Long) = synchronized(loadingTokensLock) {
        if (activeLoadingTokens.remove(token) != null) {
            publishActiveLoadingStateLocked()
        }
    }
}
