package com.jchuang1977.numbertrail.data.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.jchuang1977.numbertrail.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class AdMobRewardedAdGateway(
    private val appContext: Context,
    private val hintUnitId: String = BuildConfig.ADMOB_REWARDED_HINT_UNIT_ID,
    private val rescueUnitId: String = BuildConfig.ADMOB_REWARDED_RESCUE_UNIT_ID
) : RewardedAdGateway {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val isMobileAdsInitialized = AtomicBoolean(false)

    private val cachedAds = ConcurrentHashMap<String, RewardedAd>()
    private val loadingUnits = ConcurrentHashMap.newKeySet<String>()
    private val retryCounts = ConcurrentHashMap<String, Int>()
    private val retryJobs = ConcurrentHashMap<String, Job>()

    private val _loadState = MutableStateFlow(RewardedAdLoadState.IDLE)
    override val loadState: StateFlow<RewardedAdLoadState> = _loadState.asStateFlow()

    private val _isPrivacyOptionsRequired = MutableStateFlow(false)
    override val isPrivacyOptionsRequired: StateFlow<Boolean> = _isPrivacyOptionsRequired.asStateFlow()

    override fun initializeWithConsent(activity: Activity) {
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()

        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { formError ->
                    if (formError != null) {
                        Log.w(TAG, "UMP consent form error ${formError.errorCode}: ${formError.message}")
                    }
                    updatePrivacyStatus(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAdsOnce()
                    }
                }
            },
            { requestError ->
                Log.w(TAG, "UMP consent update error ${requestError.errorCode}: ${requestError.message}")
                updatePrivacyStatus(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAdsOnce()
                }
            }
        )

        updatePrivacyStatus(consentInfo)
        if (consentInfo.canRequestAds()) {
            initializeMobileAdsOnce()
        }
    }

    override fun showPrivacyOptionsForm(activity: Activity, onComplete: () -> Unit) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { formError ->
            if (formError != null) {
                Log.w(TAG, "Privacy options form error ${formError.errorCode}: ${formError.message}")
            }
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            updatePrivacyStatus(consentInfo)
            if (consentInfo.canRequestAds()) {
                initializeMobileAdsOnce()
            }
            onComplete()
        }
    }

    override fun preload(placement: AdPlacement, forceRetry: Boolean) {
        val unitId = unitIdFor(placement)
        if (forceRetry) {
            retryCounts[unitId] = 0
            retryJobs.remove(unitId)?.cancel()
        }
        scope.launch {
            loadUnitOnMain(unitId)
        }
    }

    override fun showRewardedAd(
        activity: Activity,
        placement: AdPlacement,
        onOutcome: (AdShowOutcome) -> Unit
    ) {
        scope.launch {
            val unitId = unitIdFor(placement)
            val ad = cachedAds.remove(unitId)
            if (ad == null) {
                Log.d(TAG, "Rewarded ad not ready for $placement; triggering preload.")
                _loadState.value = if (unitId in loadingUnits) {
                    RewardedAdLoadState.LOADING
                } else {
                    RewardedAdLoadState.UNAVAILABLE
                }
                preload(placement, forceRetry = true)
                onOutcome(AdShowOutcome.Unavailable("Ad not loaded"))
                return@launch
            }

            refreshAggregateState()
            var earnedAmount = 0
            var outcomeDispatched = false

            fun dispatchOnce(outcome: AdShowOutcome) {
                if (!outcomeDispatched) {
                    outcomeDispatched = true
                    onOutcome(outcome)
                }
            }

            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Rewarded ad dismissed ($placement), earned=$earnedAmount")
                    preload(placement, forceRetry = true)
                    if (earnedAmount > 0) {
                        dispatchOnce(AdShowOutcome.Rewarded(earnedAmount))
                    } else {
                        dispatchOnce(AdShowOutcome.DismissedWithoutReward)
                    }
                }

                override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                    Log.w(TAG, "Rewarded ad failed to show ($placement): ${adError.message}")
                    preload(placement, forceRetry = true)
                    dispatchOnce(AdShowOutcome.Unavailable(adError.message))
                }
            }

            ad.show(activity) { rewardItem ->
                earnedAmount = rewardItem.amount.coerceAtLeast(1)
                Log.d(TAG, "User earned reward ($placement): ${rewardItem.type} x $earnedAmount")
            }
        }
    }

    private fun initializeMobileAdsOnce() {
        if (!isMobileAdsInitialized.compareAndSet(false, true)) return
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MobileAds.initialize(appContext) {
                    Log.d(TAG, "Google Mobile Ads SDK initialized.")
                    preload(AdPlacement.HINT, forceRetry = true)
                    if (rescueUnitId != hintUnitId) {
                        preload(AdPlacement.STREAK_RESCUE, forceRetry = true)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize MobileAds", e)
                isMobileAdsInitialized.set(false)
            }
        }
    }

    private fun loadUnitOnMain(unitId: String) {
        if (!isMobileAdsInitialized.get()) return
        if (cachedAds.containsKey(unitId)) {
            refreshAggregateState()
            return
        }
        if (!loadingUnits.add(unitId)) return

        _loadState.value = RewardedAdLoadState.LOADING
        val request = AdRequest.Builder().build()

        RewardedAd.load(
            appContext,
            unitId,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    loadingUnits.remove(unitId)
                    retryCounts[unitId] = 0
                    cachedAds[unitId] = ad
                    Log.d(TAG, "RewardedAd preloaded successfully for unit=$unitId")
                    refreshAggregateState()
                }

                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    loadingUnits.remove(unitId)
                    Log.w(TAG, "RewardedAd failed to load ($unitId): ${loadAdError.message}")
                    refreshAggregateState()
                    scheduleBackoffRetry(unitId)
                }
            }
        )
    }

    private fun scheduleBackoffRetry(unitId: String) {
        val attempt = (retryCounts[unitId] ?: 0) + 1
        if (attempt > BACKOFF_DELAYS_MS.size) return
        retryCounts[unitId] = attempt
        val delayMs = BACKOFF_DELAYS_MS[attempt - 1]
        retryJobs.remove(unitId)?.cancel()
        retryJobs[unitId] = scope.launch {
            delay(delayMs)
            loadUnitOnMain(unitId)
        }
    }

    private fun refreshAggregateState() {
        _loadState.value = when {
            cachedAds.isNotEmpty() -> RewardedAdLoadState.READY
            loadingUnits.isNotEmpty() -> RewardedAdLoadState.LOADING
            else -> RewardedAdLoadState.UNAVAILABLE
        }
    }

    private fun updatePrivacyStatus(consentInfo: ConsentInformation) {
        _isPrivacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus ==
                ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun unitIdFor(placement: AdPlacement): String = when (placement) {
        AdPlacement.HINT -> hintUnitId
        AdPlacement.STREAK_RESCUE -> rescueUnitId
    }

    companion object {
        private const val TAG = "AdMobRewardedGateway"
        private val BACKOFF_DELAYS_MS = longArrayOf(5_000L, 15_000L, 45_000L)
    }
}
