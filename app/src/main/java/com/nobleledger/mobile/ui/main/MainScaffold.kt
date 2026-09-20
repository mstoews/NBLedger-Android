package com.nobleledger.mobile.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.rememberNavController
import com.nobleledger.mobile.ui.activity.ActivityScreen
import com.nobleledger.mobile.ui.capture.CaptureScreen
import com.nobleledger.mobile.ui.dashboard.DashboardScreen

/**
 * The four primary tabs, matching `AppTab` in MainView.swift.
 *
 * Capture is a slot rather than a destination: selecting it opens the capture
 * flow full-screen and leaves the previously selected tab in place underneath.
 */
private enum class AppTab(val label: String, val icon: ImageVector) {
    Home("Home", Icons.Filled.Home),
    Activity("Activity", Icons.AutoMirrored.Filled.ShowChart),
    Capture("Capture", Icons.Filled.DocumentScanner),
    More("More", Icons.Filled.MoreHoriz),
}

@Composable
fun MainScaffold(onLogout: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showCapture by rememberSaveable { mutableStateOf(false) }
    var captureBanner by rememberSaveable { mutableStateOf<String?>(null) }
    val moreNav = rememberNavController()

    /** Routes the assistant's and the capture loop's jumps into the More stack. */
    val openInMore: (MoreDestination) -> Unit = remember(moreNav) {
        { destination ->
            selected = AppTab.More
            moreNav.navigate(destination.route) {
                launchSingleTop = true
            }
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab && tab != AppTab.Capture,
                        onClick = {
                            if (tab == AppTab.Capture) showCapture = true else selected = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selected) {
                AppTab.Home -> DashboardScreen(onOpenDestination = openInMore)
                AppTab.Activity -> ActivityScreen()
                AppTab.More, AppTab.Capture -> MoreNavHost(
                    navController = moreNav,
                    captureBanner = captureBanner,
                    onCaptureBannerShown = { captureBanner = null },
                    onLogout = onLogout,
                )
            }
        }
    }

    if (showCapture) {
        // Full-screen, over the tab bar, matching the Swift `fullScreenCover`.
        BackHandler { showCapture = false }
        CaptureScreen(
            onClose = { showCapture = false },
            onDraftSaved = {
                // Close the loop: create_bill writes an OPEN unbooked AP
                // journal, so the draft's home is the Journal Booking queue —
                // land there with a banner.
                showCapture = false
                captureBanner = "Draft bill created — review and book it."
                openInMore(MoreDestination.JournalBooking)
            },
        )
    }
}
