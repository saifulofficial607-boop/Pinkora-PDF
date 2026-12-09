package com.example.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AdManager gated behind remote Firestore feature flag (`adsEnabled`) and user subscription status.
 * Ads are DISABLED by default (`adsEnabled = false`) and NEVER shown to Premium users.
 */
class AdManager(private val context: Context) {

    @Volatile
    private var adsEnabledFlag: Boolean = false

    @Volatile
    private var isPremiumUser: Boolean = false

    private val sdkInitialized = AtomicBoolean(false)

    private val _shouldShowAds = MutableStateFlow(false)
    val shouldShowAds: StateFlow<Boolean> = _shouldShowAds.asStateFlow()

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var isLoadingInterstitial = false

    @Volatile
    private var isLoadingRewarded = false

    private var completedTasksCounter = 0

    fun updatePolicy(adsEnabled: Boolean, isPremium: Boolean) {
        adsEnabledFlag = adsEnabled
        isPremiumUser = isPremium
        val active = adsEnabled && !isPremium
        _shouldShowAds.value = active
        if (active && sdkInitialized.compareAndSet(false, true)) {
            runCatching { MobileAds.initialize(context) {} }
            preloadInterstitial()
            preloadRewarded()
        } else if (!active) {
            interstitialAd = null
            rewardedAd = null
        }
    }

    fun isAdsActive(): Boolean = adsEnabledFlag && !isPremiumUser

    fun preloadInterstitial() {
        if (!isAdsActive() || interstitialAd != null || isLoadingInterstitial) return
        isLoadingInterstitial = true
        runCatching {
            InterstitialAd.load(
                context,
                AdConfig.INTERSTITIAL_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        isLoadingInterstitial = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        isLoadingInterstitial = false
                    }
                }
            )
        }.onFailure { isLoadingInterstitial = false }
    }

    fun preloadRewarded(onResult: ((Boolean) -> Unit)? = null) {
        if (!isAdsActive()) {
            onResult?.invoke(false)
            return
        }
        if (rewardedAd != null) {
            onResult?.invoke(true)
            return
        }
        if (isLoadingRewarded) return
        isLoadingRewarded = true
        runCatching {
            RewardedAd.load(
                context,
                AdConfig.REWARDED_AD_UNIT_ID,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        isLoadingRewarded = false
                        onResult?.invoke(true)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        isLoadingRewarded = false
                        onResult?.invoke(false)
                    }
                }
            )
        }.onFailure {
            isLoadingRewarded = false
            onResult?.invoke(false)
        }
    }

    fun isRewardedReady(): Boolean = isAdsActive() && rewardedAd != null

    fun recordTaskCompletedAndMaybeShowInterstitial(
        activity: Activity?,
        onContinue: () -> Unit
    ) {
        if (!isAdsActive()) {
            onContinue()
            return
        }
        completedTasksCounter++
        val shouldShow = completedTasksCounter % 3 == 0
        val ad = interstitialAd
        if (!shouldShow || activity == null || ad == null) {
            if (ad == null) preloadInterstitial()
            onContinue()
            return
        }
        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadInterstitial()
                onContinue()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                preloadInterstitial()
                onContinue()
            }
        }
        ad.show(activity)
    }

    fun showRewardedOrProceed(
        activity: Activity?,
        onProceed: () -> Unit,
        onDismissedEarly: () -> Unit
    ) {
        if (!isAdsActive() || activity == null) {
            onProceed()
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded()
            onProceed()
            return
        }
        var rewardEarned = false
        rewardedAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                preloadRewarded()
                if (rewardEarned) onProceed() else onDismissedEarly()
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                preloadRewarded()
                onProceed()
            }
        }
        ad.show(activity) { rewardEarned = true }
    }
}
