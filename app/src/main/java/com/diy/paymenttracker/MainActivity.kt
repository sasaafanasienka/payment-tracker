package com.diy.paymenttracker

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.diy.paymenttracker.ui.PaymentTrackerApp
import com.diy.paymenttracker.ui.theme.LedgerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // The indigo header runs behind the status bar, so it gets light icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(CanvasArgb, CanvasArgb),
        )
        super.onCreate(savedInstanceState)
        setContent {
            LedgerTheme {
                PaymentTrackerApp()
            }
        }
    }

    private companion object {
        const val CanvasArgb = 0xFFF6F5FA.toInt()
    }
}
