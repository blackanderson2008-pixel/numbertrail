package com.jchuang1977.numbertrail.data.ads

import android.app.Activity
import kotlinx.coroutines.flow.StateFlow

enum class AdPlacement {
    HINT,
    STREAK_RESCUE
}

enum class RewardedAdLoadState {
    IDLE,
    LOADING,
    READY,
    UNAVAILABLE
}

sealed interface AdShowOutcome {
    data class Rewarded(val amount: Int) : AdShowOutcome
    data object DismissedWithoutReward : AdShowOutcome
    data class Unavailable(val reason: String? = null) : AdShowOutcome
}

interface RewardedAdGateway {
    val loadState: StateFlow<RewardedAdLoadState>
    val isPrivacyOptionsRequired: StateFlow<Boolean>
    fun initializeWithConsent(activity: Activity)
    fun preload(placement: AdPlacement = AdPlacement.HINT, forceRetry: Boolean = false)
    fun showRewardedAd(
        activity: Activity,
        placement: AdPlacement,
        onOutcome: (AdShowOutcome) -> Unit
    )
    fun showPrivacyOptionsForm(activity: Activity, onComplete: () -> Unit)
}
