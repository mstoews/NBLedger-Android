package com.nobleledger.mobile.ui.banking

import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.plaid.link.OpenPlaidLink
import com.plaid.link.configuration.LinkTokenConfiguration
import com.plaid.link.result.LinkExit
import com.plaid.link.result.LinkSuccess

/**
 * Plaid Link, the Android counterpart to `PlaidLinkFlow.swift`.
 *
 * The flow is: mint a link token server-side, hand it to Link, and send the
 * `public_token` Link answers with back to the server to exchange. The access
 * token is stored server-side encrypted and never crosses the wire to here.
 */
@Composable
fun rememberPlaidLinkLauncher(
    onSuccess: (publicToken: String) -> Unit,
    onExit: (message: String?) -> Unit,
): ManagedActivityResultLauncher<LinkTokenConfiguration, *> =
    rememberLauncherForActivityResult(OpenPlaidLink()) { result ->
        when (result) {
            is LinkSuccess -> onSuccess(result.publicToken)
            is LinkExit -> onExit(
                // displayMessage is written for the user; errorMessage is for
                // us. A plain cancel carries neither, and says nothing.
                result.error?.displayMessage ?: result.error?.errorMessage
            )
            else -> onExit(null)
        }
    }

/**
 * Launches Link as soon as a token appears, then clears it so a recomposition
 * cannot open the flow a second time.
 */
@Composable
fun LaunchPlaidLinkWhenReady(
    linkToken: String?,
    launcher: ManagedActivityResultLauncher<LinkTokenConfiguration, *>,
    onLaunched: () -> Unit,
) {
    LaunchedEffect(linkToken) {
        val token = linkToken ?: return@LaunchedEffect
        launcher.launch(LinkTokenConfiguration.Builder().token(token).build())
        onLaunched()
    }
}
