package com.omnislate.app.ui.practice

import com.omnislate.app.game.model.CardInstance
import com.omnislate.app.game.model.GameZone

internal fun CardInstance.practiceControl() = when (instanceId) {
    GRIFFIN -> PracticeMove.GRIFFIN_TAP
    PLAINS -> if (zone == GameZone.HAND) PracticeMove.PLAY else PracticeMove.LAND
    TITHE -> PracticeMove.TITHE_SPELL
    SALVE -> PracticeMove.SALVE_SPELL
    else -> null
}
