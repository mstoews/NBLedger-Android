package com.nobleledger.mobile

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.nobleledger.mobile.ui.navigation.NBLedgerNavHost
import dagger.hilt.android.AndroidEntryPoint

/**
 * Extends [FragmentActivity] rather than `ComponentActivity` because
 * `BiometricPrompt` requires one — with a plain ComponentActivity the unlock
 * screen can never find a host and biometrics silently never fire.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { NBLedgerNavHost() }
    }
}
