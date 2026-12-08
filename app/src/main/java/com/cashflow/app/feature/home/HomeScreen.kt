package com.cashflow.app.feature.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cashflow.app.core.ui.components.Group
import com.cashflow.app.core.ui.components.GroupDivider
import com.cashflow.app.core.ui.components.GroupHeading
import com.cashflow.app.core.ui.components.GroupRow
import com.cashflow.app.core.ui.components.InitialsBadge
import com.cashflow.app.core.ui.components.LogoMark
import com.cashflow.app.core.ui.components.RowBadge
import com.cashflow.app.core.ui.components.SecondaryButton
import com.cashflow.app.core.ui.theme.Cashflow
import com.cashflow.app.core.ui.theme.Space
import com.cashflow.app.data.auth.Session

/**
 * Phase 2 home: proves the session and the cloud profile work end to end.
 * The real dashboard replaces this in Phase 5.
 */
@Composable
fun HomeScreen(vm: HomeViewModel = hiltViewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val signingOut by vm.signingOut.collectAsStateWithLifecycle()
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    val c = Cashflow.colors

    val signedIn = session as? Session.SignedIn
    val name = (profile as? ProfileStatus.Ready)?.name?.takeIf { it.isNotBlank() } ?: signedIn?.displayName.orEmpty()
    val firstName = friendlyFirstName(name)

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = Space.gutter, vertical = Space.md),
        ) {
            Spacer(Modifier.height(Space.lg))
            LogoMark(size = 36.dp)
            Spacer(Modifier.height(Space.lg))
            Text("Hi, $firstName", style = MaterialTheme.typography.headlineLarge)
            Text(
                "You're signed in. Workplaces arrive in the next phase.",
                style = MaterialTheme.typography.bodyLarge,
                color = c.textSecondary,
            )

            Spacer(Modifier.height(Space.xl))
            GroupHeading("Account")
            Group {
                GroupRow(name.ifBlank { "Your name" }, subtitle = "Name", leading = { InitialsBadge(name.ifBlank { "?" }, c.group, c.brand) })
                GroupDivider()
                GroupRow(signedIn?.email.orEmpty(), subtitle = "Email", leading = { RowBadge(Icons.Rounded.Mail, c.textSecondary, MaterialTheme.colorScheme.background) })
                GroupDivider()
                when (val p = profile) {
                    is ProfileStatus.Ready -> GroupRow("Saved to the cloud", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudDone, c.income, c.incomeTint) })
                    ProfileStatus.Saving -> GroupRow("Saving…", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudOff, c.textSecondary, MaterialTheme.colorScheme.background) })
                    ProfileStatus.Loading -> GroupRow("Checking…", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudOff, c.textSecondary, MaterialTheme.colorScheme.background) })
                    ProfileStatus.Missing -> GroupRow("Not saved yet. Sign in again while online to save it.", subtitle = "Profile", leading = { RowBadge(Icons.Rounded.CloudOff, c.pending, c.pendingTint) })
                    is ProfileStatus.Failed -> GroupRow(
                        p.reason, subtitle = "Profile, tap to try again", onClick = vm::retryProfile,
                        leading = { RowBadge(Icons.Rounded.CloudOff, MaterialTheme.colorScheme.error, c.pendingTint) },
                    )
                }
            }

            Spacer(Modifier.height(Space.xl))
            SecondaryButton(
                "Sign out",
                onClick = { confirmSignOut = true },
                icon = Icons.AutoMirrored.Rounded.Logout,
                loading = signingOut,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text("Sign out of Cashflow?") },
            text = { Text("Your records stay safe in the cloud. Data stored on this phone is cleared, and you'll need your password to sign in again.") },
            confirmButton = {
                TextButton(onClick = { confirmSignOut = false; vm.signOut() }) { Text("Sign out", color = c.brand) }
            },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text("Cancel") } },
        )
    }
}

/** "D. Sathvik" -> "Sathvik"; skips initials so the greeting uses a real name. */
internal fun friendlyFirstName(fullName: String): String {
    val parts = fullName.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    return parts.firstOrNull { it.trimEnd('.').length > 1 }?.trimEnd('.') ?: parts.firstOrNull() ?: "there"
}
