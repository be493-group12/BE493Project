package com.group12.vela.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.group12.vela.core.AppGraph
import com.group12.vela.data.AuthResult
import com.group12.vela.ui.components.Eyebrow
import com.group12.vela.ui.components.Hairline
import com.group12.vela.ui.components.LinkButton
import com.group12.vela.ui.components.PrimaryButton
import com.group12.vela.ui.components.VIcon
import com.group12.vela.ui.components.VelaCard
import com.group12.vela.ui.components.VelaIcon
import com.group12.vela.ui.components.VelaLogo
import com.group12.vela.ui.components.VelaTextField
import com.group12.vela.ui.theme.VelaColors
import com.group12.vela.ui.theme.VelaType

/**
 * The sign-in card from the Figma design, plus the "create an account" form it links to.
 *
 * @param showDemoAccount show a one-tap demo sign-in. Only on while Developer options are
 *                        unlocked, so testing in the emulator does not need a typed password.
 */
@Composable
fun AuthScreen(showDemoAccount: Boolean) {
    var creating by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = LocalFocusManager.current

    fun submit() {
        focus.clearFocus()
        val result = if (creating) {
            if (password != confirm) {
                AuthResult("The two passwords do not match.")
            } else {
                AppGraph.auth.createAccount(name, email, password)
            }
        } else {
            AppGraph.auth.signIn(email, password)
        }
        error = result.error
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VelaCard(Modifier.widthIn(max = 440.dp).fillMaxWidth(), padding = 36.dp, corner = 26.dp) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                VelaLogo(height = 26.dp)
                Spacer(Modifier.height(22.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(VelaColors.Sage100),
                    contentAlignment = Alignment.Center,
                ) {
                    VelaIcon(VIcon.CHECK, size = 20.dp, tint = VelaColors.Teal700, weight = 2.2f)
                }
                Spacer(Modifier.height(16.dp))
                Eyebrow(if (creating) "New patient account" else "Private patient portal")
                Spacer(Modifier.height(8.dp))
                Text(
                    if (creating) "Create your account" else "Welcome back",
                    style = VelaType.Display,
                    color = VelaColors.Ink,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (creating) {
                        "Set up your login to start your guided scans."
                    } else {
                        "Sign in to access your scans and personal information."
                    },
                    style = VelaType.Body,
                    color = VelaColors.Muted,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(26.dp))

            if (creating) {
                VelaTextField(
                    label = "Your name",
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                )
                Spacer(Modifier.height(16.dp))
            }
            VelaTextField(
                label = "Email address",
                value = email,
                onValueChange = {
                    email = it
                    error = null
                },
                keyboardType = KeyboardType.Email,
            )
            Spacer(Modifier.height(16.dp))
            VelaTextField(
                label = "Password",
                value = password,
                onValueChange = {
                    password = it
                    error = null
                },
                helper = if (creating) "At least 8 characters" else null,
                password = true,
                keyboardType = KeyboardType.Password,
                imeAction = if (creating) ImeAction.Next else ImeAction.Done,
                onDone = { submit() },
            )
            if (creating) {
                Spacer(Modifier.height(16.dp))
                VelaTextField(
                    label = "Confirm password",
                    value = confirm,
                    onValueChange = {
                        confirm = it
                        error = null
                    },
                    password = true,
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done,
                    onDone = { submit() },
                )
            }

            val message = error
            if (message != null) {
                Spacer(Modifier.height(12.dp))
                Text(message, style = VelaType.Small, color = VelaColors.Danger)
            }

            Spacer(Modifier.height(22.dp))
            PrimaryButton(
                text = if (creating) "Create account" else "Sign in securely",
                onClick = { submit() },
                modifier = Modifier.fillMaxWidth(),
                height = 50.dp,
            )
            Spacer(Modifier.height(14.dp))
            LinkButton(
                text = if (creating) "Already have an account? Sign in" else "New to Vela? Create an account",
                onClick = {
                    creating = !creating
                    error = null
                },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            if (showDemoAccount) {
                LinkButton(
                    text = "Developer: continue with the demo account",
                    onClick = { AppGraph.auth.signInAsDemo() },
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    color = VelaColors.TerracottaDark,
                )
            }

            Spacer(Modifier.height(16.dp))
            Hairline()
            Spacer(Modifier.height(14.dp))
            Text(
                "Your patient login is separate from the clinical administration system.",
                modifier = Modifier.fillMaxWidth(),
                style = VelaType.Tiny,
                color = VelaColors.Muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Prototype: accounts are stored on this tablet only.",
                modifier = Modifier.fillMaxWidth(),
                style = VelaType.Tiny,
                color = VelaColors.Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}
