package com.omnislate.app.ads

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.provider.Settings
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentDebugSettings
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.omnislate.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

private const val GOOGLE_TEST_BANNER_AD_UNIT_ID =
    "ca-app-pub-3940256099942544/6300978111"

/**
 * Play Store distribution ads & UMP consent manager.
 *
 * - Runs Google UMP consent check on app startup (GDPR / EEA / UK / US state privacy compliance).
 * - Initializes MobileAds on a background dispatcher once consent allows ad requests.
 * - Always forces Google's test banner unit ID in debug builds to protect against invalid traffic.
 */
object OmniSlateAdsManager {
    private val isMobileAdsInitStarted = AtomicBoolean(false)
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    fun initializeAndGatherConsent(activity: ComponentActivity) {
        val appContext = activity.applicationContext
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        updateConsentState(consentInformation, appContext)

        val params = ConsentRequestParameters.Builder().build()
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    updateConsentState(consentInformation, appContext)
                }
            },
            { _ ->
                // Even if UMP lookup fails offline, honor previously gathered consent status.
                updateConsentState(consentInformation, appContext)
            }
        )
    }

    /**
     * Debug-only helper to simulate a first-time EU/EEA user and preview the published AdMob
     * GDPR consent dialog on both emulators and physical devices. Never executes in release builds.
     */
    fun previewEeaConsentForDebug(activity: Activity, onStatus: (String) -> Unit = {}) {
        if (!BuildConfig.DEBUG) return

        val appContext = activity.applicationContext
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        consentInformation.reset()

        val debugBuilder = ConsentDebugSettings.Builder(activity)
            .setDebugGeography(ConsentDebugSettings.DebugGeography.DEBUG_GEOGRAPHY_EEA)
        computeDebugDeviceHashedId(activity)?.let { hashedId ->
            debugBuilder.addTestDeviceHashedId(hashedId)
        }

        val params = ConsentRequestParameters.Builder()
            .setConsentDebugSettings(debugBuilder.build())
            .build()

        onStatus("Requesting EU/EEA GDPR form...")
        consentInformation.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    updateConsentState(consentInformation, appContext)
                    if (formError != null) {
                        onStatus("UMP form error (${formError.errorCode}): ${formError.message}")
                    } else {
                        onStatus(
                            "GDPR preview finished • canRequestAds=${consentInformation.canRequestAds()}"
                        )
                    }
                }
            },
            { requestError ->
                updateConsentState(consentInformation, appContext)
                onStatus(
                    "UMP update failed (${requestError.errorCode}): ${requestError.message}"
                )
            }
        )
    }

    fun showPrivacyOptionsForm(activity: Activity, onDismissed: (String?) -> Unit = {}) {
        val appContext = activity.applicationContext
        val consentInformation = UserMessagingPlatform.getConsentInformation(activity)
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            updateConsentState(consentInformation, appContext)
            onDismissed(formError?.message)
        }
    }

    private fun updateConsentState(
        consentInformation: ConsentInformation,
        appContext: Context
    ) {
        val canRequest = consentInformation.canRequestAds()
        _canRequestAds.value = canRequest
        _isPrivacyOptionsRequired.value =
            consentInformation.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

        if (canRequest && isMobileAdsInitStarted.compareAndSet(false, true)) {
            initScope.launch {
                MobileAds.initialize(appContext) {}
            }
        }
    }

    @SuppressLint("HardwareIds")
    private fun computeDebugDeviceHashedId(context: Context): String? {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        )?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            val digest = MessageDigest.getInstance("MD5").digest(androidId.toByteArray())
            digest.joinToString(separator = "") { byte ->
                "%02X".format(Locale.US, byte)
            }
        }.getOrNull()
    }
}

@Composable
fun OmniSlateBannerAdSlot(modifier: Modifier = Modifier) {
    val canRequestAds by OmniSlateAdsManager.canRequestAds.collectAsStateWithLifecycle()
    if (!canRequestAds) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val isTabletWidth = with(density) { containerWidthPx.toDp() >= 728.dp }
    // Use slim fixed banner (320×50 dp) on phones and standard leaderboard (728×90 dp) on tablets.
    val adSize = remember(isTabletWidth) {
        if (isTabletWidth) AdSize.LEADERBOARD else AdSize.BANNER
    }
    val adUnitId = remember {
        if (BuildConfig.DEBUG) {
            GOOGLE_TEST_BANNER_AD_UNIT_ID
        } else {
            BuildConfig.ADMOB_BANNER_AD_UNIT_ID
        }
    }
    var isAdLoaded by remember(adUnitId, adSize) { mutableStateOf(false) }

    val adView = remember(adUnitId, adSize) {
        AdView(context).apply {
            this.adUnitId = adUnitId
            setAdSize(adSize)
            visibility = View.GONE
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    visibility = View.VISIBLE
                    isAdLoaded = true
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    // Stay collapsed on initial no-fill / offline; preserve any already-loaded creative on refresh failure.
                    if (!isAdLoaded) {
                        visibility = View.GONE
                    }
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> adView.resume()
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            adView.adListener = object : AdListener() {}
            adView.destroy()
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (isAdLoaded) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
                    .then(
                        if (isAdLoaded) {
                            Modifier.padding(top = 4.dp, bottom = 6.dp)
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                key(adView) {
                    AndroidView(
                        factory = { adView },
                        update = { view ->
                            view.visibility = if (isAdLoaded) View.VISIBLE else View.GONE
                        },
                        modifier = Modifier.wrapContentSize()
                    )
                }
            }
            if (isAdLoaded) {
                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }
    }
}

@Composable
fun OmniSlateAdPrivacySettingsRow(modifier: Modifier = Modifier) {
    val isPrivacyOptionsRequired by OmniSlateAdsManager.isPrivacyOptionsRequired
        .collectAsStateWithLifecycle()
    if (!isPrivacyOptionsRequired && !BuildConfig.DEBUG) return

    val context = LocalContext.current
    var statusMessage by remember { mutableStateOf<String?>(null) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Ad Privacy Preferences",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = if (isPrivacyOptionsRequired) {
                    "Review or update your consent choices for ads shown in the Play Store edition."
                } else {
                    "Debug preview tool for testing your AdMob EU/EEA GDPR consent popup (hidden in release builds)."
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            if (isPrivacyOptionsRequired) {
                OutlinedButton(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            OmniSlateAdsManager.showPrivacyOptionsForm(activity) { errorMsg ->
                                statusMessage = errorMsg ?: "Privacy preferences updated."
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text(
                        text = "Manage Ad Privacy Options",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (BuildConfig.DEBUG) {
                OutlinedButton(
                    onClick = {
                        val activity = context.findActivity()
                        if (activity != null) {
                            OmniSlateAdsManager.previewEeaConsentForDebug(activity) { msg ->
                                statusMessage = msg
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Text(
                        text = "Preview EU GDPR Consent (Debug)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
