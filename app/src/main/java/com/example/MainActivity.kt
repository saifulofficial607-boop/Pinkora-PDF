package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AuthSubscriptionViewModel
import com.example.ui.PinkoraAppRoot
import com.example.ui.PinkoraViewModel

class MainActivity : ComponentActivity() {
    private var incomingPdfUri by mutableStateOf<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        extractIncomingPdf(intent)
        val app = application as PinkoraApplication
        setContent {
            val pinkoraVm: PinkoraViewModel = viewModel(
                factory = PinkoraViewModel.Factory(this, app.container)
            )
            val authVm: AuthSubscriptionViewModel = viewModel(
                factory = AuthSubscriptionViewModel.Factory(this, app.container)
            )
            PinkoraAppRoot(
                viewModel = pinkoraVm,
                authViewModel = authVm,
                incomingPdfUri = incomingPdfUri,
                onIncomingPdfHandled = { incomingPdfUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractIncomingPdf(intent)
    }

    private fun extractIncomingPdf(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                incomingPdfUri = uri
            }
        }
    }
}
