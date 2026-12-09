package com.example.ads

/**
 * Central Google AdMob Configuration.
 *
 * All IDs below are Google's OFFICIAL AdMob Test IDs.
 * Before publishing to Google Play production, replace:
 * 1) AndroidManifest.xml -> com.google.android.gms.ads.APPLICATION_ID with your real AdMob App ID.
 * 2) All 4 Ad Unit IDs below with your real AdMob Ad Unit IDs from the AdMob console.
 */
object AdConfig {
    // Official Google AdMob Test App ID (also set in AndroidManifest.xml)
    const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"

    // Official Google AdMob Test Banner Ad Unit ID
    const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"

    // Official Google AdMob Test Interstitial Ad Unit ID
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"

    // Official Google AdMob Test Rewarded Ad Unit ID
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // Official Google AdMob Test Native Advanced Ad Unit ID
    const val NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
}
