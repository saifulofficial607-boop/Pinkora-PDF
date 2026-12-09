package com.example.ads

import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Ad composables are completely hidden when `enabled == false` (default & for all Premium users).
 */
@Composable
fun PinkoraBannerAd(
    enabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val context = LocalContext.current
    var adLoaded by remember { mutableStateOf(false) }

    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = AdConfig.BANNER_AD_UNIT_ID
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    adLoaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    adLoaded = false
                }
            }
            runCatching { loadAd(AdRequest.Builder().build()) }
        }
    }

    DisposableEffect(Unit) {
        onDispose { adView.destroy() }
    }

    if (adLoaded) {
        Column(modifier = modifier.fillMaxWidth()) {
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth().height(52.dp)
            )
        }
    }
}

@Composable
fun PinkoraNativeAdCard(
    enabled: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!enabled) return

    val context = LocalContext.current
    var nativeAd by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(Unit) {
        val loader = AdLoader.Builder(context, AdConfig.NATIVE_AD_UNIT_ID)
            .forNativeAd { ad ->
                nativeAd?.destroy()
                nativeAd = ad
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {}
            })
            .build()

        runCatching { loader.loadAd(AdRequest.Builder().build()) }

        onDispose {
            nativeAd?.destroy()
            nativeAd = null
        }
    }

    val loaded = nativeAd ?: return

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Sponsored",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { ctx ->
                    val root = NativeAdView(ctx)
                    val row = LinearLayout(ctx).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(8, 8, 8, 8)
                    }
                    val iconView = ImageView(ctx).apply {
                        id = View.generateViewId()
                        layoutParams = LinearLayout.LayoutParams(96, 96).apply { marginEnd = 16 }
                    }
                    val textCol = LinearLayout(ctx).apply {
                        orientation = LinearLayout.VERTICAL
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val headlineView = TextView(ctx).apply {
                        id = View.generateViewId()
                        textSize = 14f
                    }
                    val bodyView = TextView(ctx).apply {
                        id = View.generateViewId()
                        textSize = 12f
                    }
                    val ctaBtn = Button(ctx).apply {
                        id = View.generateViewId()
                    }
                    textCol.addView(headlineView)
                    textCol.addView(bodyView)
                    textCol.addView(ctaBtn)
                    row.addView(iconView)
                    row.addView(textCol)
                    root.addView(row)
                    root.iconView = iconView
                    root.headlineView = headlineView
                    root.bodyView = bodyView
                    root.callToActionView = ctaBtn
                    root
                },
                update = { adView ->
                    val headlineView = adView.headlineView as? TextView
                    val bodyView = adView.bodyView as? TextView
                    val ctaView = adView.callToActionView as? Button
                    val iconView = adView.iconView as? ImageView

                    headlineView?.text = loaded.headline
                    if (loaded.body != null) {
                        bodyView?.text = loaded.body
                        bodyView?.visibility = View.VISIBLE
                    } else {
                        bodyView?.visibility = View.GONE
                    }
                    if (loaded.callToAction != null) {
                        ctaView?.text = loaded.callToAction
                        ctaView?.visibility = View.VISIBLE
                    } else {
                        ctaView?.visibility = View.GONE
                    }
                    if (loaded.icon != null) {
                        iconView?.setImageDrawable(loaded.icon?.drawable)
                        iconView?.visibility = View.VISIBLE
                    } else {
                        iconView?.visibility = View.GONE
                    }
                    adView.setNativeAd(loaded)
                }
            )
        }
    }
}
