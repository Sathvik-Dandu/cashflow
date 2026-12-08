package com.cashflow.app.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.BannerTone
import com.cashflow.app.core.ui.components.CashflowTextField
import com.cashflow.app.core.ui.components.GoogleButton
import com.cashflow.app.core.ui.components.OrDivider
import com.cashflow.app.core.ui.components.LogoMark
import com.cashflow.app.core.ui.components.MessageBanner
import com.cashflow.app.core.ui.components.PrimaryButton
import com.cashflow.app.core.ui.components.QuietButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space

/** Shared frame for the three auth screens: mark, title, short line, then the form. */
@Composable
private fun AuthFrame(
    title: String,
    subtitle: String,
    onBack: (() -> Unit)? = null,
    footer: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter, vertical = Space.md),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
            Spacer(Modifier.height(Space.xl))
            LogoMark(size = 44.dp)
            Spacer(Modifier.height(Space.lg))
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(Space.xs))
            Text(subtitle, style = MaterialTheme.typography.bodyLarge, color = Cashflow.colors.textSecondary)
            Spacer(Modifier.height(Space.xl))
            Column(verticalArrangement = Arrangement.spacedBy(Space.sm), content = content)
            Spacer(Modifier.height(Space.lg))
            footer()
            Spacer(Modifier.height(Space.lg))
        }
    }
}

@Composable
private fun EmailField(value: String, onChange: (String) -> Unit, error: String?, enabled: Boolean, imeAction: ImeAction, onIme: () -> Unit) {
    val focus = LocalFocusManager.current
    CashflowTextField(
        value = value,
        onValueChange = onChange,
        label = "Email",
        error = error,
        enabled = enabled,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = imeAction, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onNext = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }, onDone = { onIme() }),
        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress },
    )
}

@Composable
private fun PasswordField(
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    enabled: Boolean,
    isNew: Boolean,
    onDone: () -> Unit,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    CashflowTextField(
        value = value,
        onValueChange = onChange,
        label = "Password",
        error = error,
        enabled = enabled,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password",
                )
            }
        },
        modifier = Modifier.fillMaxWidth().semantics {
            contentType = if (isNew) ContentType.NewPassword else ContentType.Password
        },
    )
}

@Composable
private fun FooterLink(prompt: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Text(prompt, style = MaterialTheme.typography.bodyMedium, color = Cashflow.colors.textSecondary)
        QuietButton(action, onClick)
    }
}

@Composable
private fun GoogleSection(otherBusy: Boolean, vm: GoogleSignInViewModel = hiltViewModel()) {
    val g by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Spacer(Modifier.height(Space.xs))
    OrDivider()
    Spacer(Modifier.height(Space.xs))
    g.message?.let { MessageBanner(it, BannerTone.ERROR) }
    GoogleButton(onClick = { vm.start(context) }, loading = g.busy, enabled = !otherBusy, modifier = Modifier.fillMaxWidth())
}

@Composable
fun SignInScreen(
    onCreateAccount: () -> Unit,
    onForgotPassword: (email: String) -> Unit,
    vm: SignInViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    AuthFrame(
        title = "Sign in",
        subtitle = "Your accounts, workplaces and records are waiting.",
        footer = { FooterLink("New to Cashflow?", "Create account", onCreateAccount) },
    ) {
        EmailField(s.email, vm::onEmail, s.emailError, !s.busy, ImeAction.Next) {}
        PasswordField(s.password, vm::onPassword, s.passwordError, !s.busy, isNew = false, onDone = vm::submit)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            QuietButton("Forgot password?", onClick = { onForgotPassword(s.email) })
        }
        s.message?.let { MessageBanner(it, BannerTone.ERROR) }
        PrimaryButton("Sign in", onClick = vm::submit, loading = s.busy, modifier = Modifier.fillMaxWidth())
        GoogleSection(otherBusy = s.busy)
    }
}

@Composable
fun SignUpScreen(onBack: () -> Unit, vm: SignUpViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    AuthFrame(
        title = "Create your account",
        subtitle = "One account keeps every workplace in sync across your phones.",
        onBack = onBack,
        footer = { FooterLink("Already have an account?", "Sign in", onBack) },
    ) {
        CashflowTextField(
            value = s.name,
            onValueChange = vm::onName,
            label = "Your name",
            error = s.nameError,
            enabled = !s.busy,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { focus.moveFocus(androidx.compose.ui.focus.FocusDirection.Down) }),
            modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.PersonFullName },
        )
        EmailField(s.email, vm::onEmail, s.emailError, !s.busy, ImeAction.Next) {}
        PasswordField(s.password, vm::onPassword, s.passwordError ?: null, !s.busy, isNew = true, onDone = vm::submit)
        if (s.passwordError == null) {
            Text("At least 8 characters.", style = MaterialTheme.typography.bodySmall, color = Cashflow.colors.textSecondary, modifier = Modifier.padding(start = Space.md))
        }
        s.message?.let { MessageBanner(it, BannerTone.ERROR) }
        PrimaryButton("Create account", onClick = vm::submit, loading = s.busy, modifier = Modifier.fillMaxWidth())
        GoogleSection(otherBusy = s.busy)
    }
}

@Composable
fun ResetPasswordScreen(initialEmail: String, onBack: () -> Unit, vm: ResetPasswordViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(initialEmail) { vm.prefill(initialEmail) }
    AuthFrame(
        title = "Reset password",
        subtitle = "We'll email you a link to set a new password.",
        onBack = onBack,
    ) {
        if (s.sentTo != null) {
            MessageBanner("Check your inbox. If an account exists for ${s.sentTo}, a reset link is on its way.", BannerTone.SUCCESS)
            PrimaryButton("Back to sign in", onClick = onBack, modifier = Modifier.fillMaxWidth())
        } else {
            EmailField(s.email, vm::onEmail, s.emailError, !s.busy, ImeAction.Done, vm::submit)
            s.message?.let { MessageBanner(it, BannerTone.ERROR) }
            PrimaryButton("Send reset link", onClick = vm::submit, loading = s.busy, modifier = Modifier.fillMaxWidth())
        }
    }
}
