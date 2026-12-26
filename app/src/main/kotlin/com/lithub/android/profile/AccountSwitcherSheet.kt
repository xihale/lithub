package com.lithub.android.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.R
import com.lithub.android.core.database.StoredAccount
import com.lithub.android.core.designsystem.component.LitHubAvatar
import com.lithub.android.core.designsystem.component.LitHubDestructiveConfirmDialog
import com.lithub.android.core.designsystem.component.LitHubModalBottomSheet
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
    accounts: List<StoredAccount>,
    activeAccountLogin: String?,
    activeAccountKey: String? = null,
    onSelectAccount: (login: String, host: String) -> Unit,
    onRemoveAccount: (login: String, host: String) -> Unit,
    onAddAccount: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(
            SheetValue.Hidden,
            setOf(SheetValue.Hidden, SheetValue.Expanded),
        )
    val extended = LitHubTheme.extendedColors
    var pendingRemovalAccountKey by rememberSaveable { mutableStateOf<String?>(null) }

    val targetRemovalAccount =
        pendingRemovalAccountKey?.let { key ->
            accounts.firstOrNull { it.accountKey == key }
        }
    if (targetRemovalAccount != null) {
        val isTargetActive =
            if (!activeAccountKey.isNullOrBlank()) {
                targetRemovalAccount.accountKey == activeAccountKey
            } else {
                targetRemovalAccount.login.equals(activeAccountLogin, ignoreCase = true)
            }
        val context = LocalContext.current
        val copy =
            accountRemovalConfirmationContent(
                context = context,
                login = targetRemovalAccount.login,
                isActive = isTargetActive,
                totalAccountCount = accounts.size,
            )
        LitHubDestructiveConfirmDialog(
            title = copy.title,
            message = copy.message,
            confirmLabel = copy.confirmLabel,
            onConfirm = {
                pendingRemovalAccountKey = null
                if (accounts.size <= 1) {
                    onDismiss()
                }
                onRemoveAccount(targetRemovalAccount.login, targetRemovalAccount.host)
            },
            onDismiss = { pendingRemovalAccountKey = null },
        )
    }

    LitHubModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { WindowInsets.navigationBars.union(WindowInsets.ime) },
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.accounts_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text =
                        if (accounts.size == 1) {
                            stringResource(R.string.accounts_signed_in_one)
                        } else {
                            stringResource(R.string.accounts_signed_in_other, accounts.size)
                        },
                    style = LitHubMetaTextStyle,
                    color = extended.textTertiary,
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            accounts.forEach { account ->
                val isActive =
                    if (!activeAccountKey.isNullOrBlank()) {
                        account.accountKey == activeAccountKey
                    } else {
                        account.login.equals(activeAccountLogin, ignoreCase = true)
                    }
                val displayName = account.displayName?.takeIf { it.isNotBlank() } ?: account.login

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clickable {
                                onDismiss()
                                if (!isActive) {
                                    onSelectAccount(account.login, account.host)
                                }
                            }.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LitHubAvatar(
                        avatarUrl = account.avatarUrl,
                        fallbackName = account.login,
                        size = 36.dp,
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val isEnterpriseHost =
                            account.host.isNotBlank() &&
                                !account.host.equals(StoredAccount.DEFAULT_HOST, ignoreCase = true)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = displayName,
                                style =
                                    MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (isEnterpriseHost) {
                                Surface(
                                    shape = RoundedCornerShape(0.dp),
                                    color = extended.surfaceInset,
                                ) {
                                    Text(
                                        text = account.host,
                                        style = LitHubMetaTextStyle,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                            }
                        }
                        Text(
                            text =
                                if (isActive) {
                                    stringResource(R.string.accounts_active_suffix, account.login)
                                } else {
                                    "@${account.login}"
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isActive) MaterialTheme.colorScheme.primary else extended.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isActive) {
                        Icon(
                            imageVector = LitHubIcons.Check,
                            contentDescription = stringResource(R.string.accounts_active_cd),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier =
                                Modifier
                                    .padding(horizontal = 6.dp)
                                    .size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = { pendingRemovalAccountKey = account.accountKey },
                    ) {
                        Icon(
                            imageVector = LitHubIcons.Logout,
                            contentDescription = stringResource(R.string.accounts_remove_cd, account.login),
                            tint = extended.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (accounts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clickable {
                            onDismiss()
                            onAddAccount()
                        }.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = LitHubIcons.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = stringResource(R.string.accounts_add_github),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
    }
}
