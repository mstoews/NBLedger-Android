package com.nobleledger.mobile.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nobleledger.mobile.BuildConfig
import com.nobleledger.mobile.R
import com.nobleledger.mobile.ui.theme.NobleAuthGradient
import com.nobleledger.mobile.ui.theme.NobleEmeraldBright
import com.nobleledger.mobile.ui.theme.NobleEmeraldOnDark
import com.nobleledger.mobile.ui.theme.NobleSlate
import com.nobleledger.mobile.ui.theme.NobleSlateInk
import com.nobleledger.mobile.ui.theme.NobleSlateMuted
import com.nobleledger.mobile.ui.theme.NobleWarnSoft

/**
 * Branded login: emerald/slate gradient, framed crown, and a remembered
 * workspace card.
 *
 * Auth is the server's session contract — POST /v1/auth/login returns an opaque
 * session token plus an HttpOnly refresh cookie.
 */
@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    vm: LoginViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val buttonInteraction = remember { MutableInteractionSource() }

    LaunchedEffect(ui.isSuccess) {
        if (ui.isSuccess) onLoggedIn()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(NobleAuthGradient)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(60.dp))

            CrownLockup()

            Text(
                "Noble Ledger",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(top = 14.dp),
            )
            Text(
                "Accounting for condominium corporations",
                style = MaterialTheme.typography.bodyMedium,
                color = NobleSlateMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 3.dp),
            )

            Column(
                Modifier
                    .padding(top = 28.dp)
                    .widthIn(max = 500.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (ui.isEditingWorkspace) {
                    LoginField(
                        value = ui.workspace,
                        onValueChange = vm::onWorkspace,
                        placeholder = "Workspace",
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next,
                        onImeAction = vm::commitWorkspace,
                    )
                } else {
                    WorkspaceCard(
                        name = ui.rememberedCompany.ifEmpty { ui.workspace },
                        onChange = vm::editWorkspace,
                    )
                }

                LoginField(
                    value = ui.email,
                    onValueChange = vm::onEmail,
                    placeholder = "Email address",
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                )

                LoginField(
                    value = ui.password,
                    onValueChange = vm::onPassword,
                    placeholder = "Password",
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Go,
                    isPassword = true,
                    onImeAction = vm::login,
                )
            }

            ui.error?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = NobleWarnSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 12.dp)
                        .widthIn(max = 500.dp),
                )
            }

            Box(
                Modifier
                    .padding(top = 16.dp)
                    .widthIn(max = 500.dp)
                    .fillMaxWidth()
                    .background(
                        if (ui.canLogIn) NobleEmeraldBright else NobleEmeraldBright.copy(alpha = 0.4f),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable(
                        // No ripple: the button is a painted box over the
                        // gradient rather than a Material surface, and a
                        // ripple there reads as a rendering fault.
                        interactionSource = buttonInteraction,
                        indication = null,
                        enabled = ui.canLogIn && !ui.isLoading,
                        onClick = vm::login,
                    )
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (ui.isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                    )
                } else {
                    Text(
                        "Log In",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                    )
                }
            }

            if (ui.tenant.isEmpty()) {
                Text(
                    "Set your workspace to sign in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.55f),
                    modifier = Modifier.padding(top = 14.dp),
                )
            }

            Spacer(Modifier.height(32.dp))

            Text(
                "v${BuildConfig.VERSION_NAME}.${BuildConfig.VERSION_CODE}",
                style = MaterialTheme.typography.labelSmall,
                color = NobleSlateMuted.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 12.dp),
            )
        }
    }
}

@Composable
internal fun CrownLockup(size: androidx.compose.ui.unit.Dp = 64.dp) {
    Box(
        Modifier
            .size(size)
            .background(NobleSlateInk.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .border(2.dp, NobleSlate, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_noble_crown),
            contentDescription = null,
            tint = NobleEmeraldOnDark,
            modifier = Modifier.size(size * 0.625f),
        )
    }
}

@Composable
private fun WorkspaceCard(name: String, onChange: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.07f), RoundedCornerShape(12.dp))
            .border(1.dp, Color.White.copy(alpha = 0.13f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp)
    ) {
        androidx.compose.foundation.layout.Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                Icons.Filled.Business,
                contentDescription = null,
                tint = NobleEmeraldOnDark,
                modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "Workspace",
                    style = MaterialTheme.typography.labelSmall,
                    color = NobleSlateMuted,
                )
                Text(
                    name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                )
            }
            TextButton(onClick = onChange) {
                Text(
                    "Change",
                    style = MaterialTheme.typography.labelLarge,
                    color = NobleEmeraldOnDark,
                )
            }
        }
    }
}

@Composable
private fun LoginField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    isPassword: Boolean = false,
    onImeAction: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder, color = NobleSlateMuted) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        visualTransformation = if (isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(
            onNext = { onImeAction() },
            onGo = { onImeAction() },
            onDone = { onImeAction() },
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = NobleEmeraldOnDark,
            focusedContainerColor = Color.White.copy(alpha = 0.07f),
            unfocusedContainerColor = Color.White.copy(alpha = 0.07f),
            focusedBorderColor = Color.White.copy(alpha = 0.30f),
            unfocusedBorderColor = Color.White.copy(alpha = 0.13f),
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

