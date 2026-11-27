package com.omnislate.app.ads

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Ad-free GitHub distribution implementation.
 * Contains no Google Mobile Ads SDK, UMP SDK, or AD_ID dependencies.
 */
object OmniSlateAdsManager {
    fun initializeAndGatherConsent(activity: ComponentActivity) = Unit
}

@Composable
fun OmniSlateBannerAdSlot(modifier: Modifier = Modifier) = Unit

@Composable
fun OmniSlateAdPrivacySettingsRow(modifier: Modifier = Modifier) = Unit
