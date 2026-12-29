package com.lithub.android.profile.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lithub.android.R
import com.lithub.android.core.designsystem.component.LitHubOutlinedTextField
import com.lithub.android.core.designsystem.component.LitHubSnackbarHost
import com.lithub.android.core.designsystem.component.LitHubTopAppBar
import com.lithub.android.core.designsystem.component.rememberLitHubUnsavedDraftGuard
import com.lithub.android.core.designsystem.icon.LitHubIcons
import com.lithub.android.core.designsystem.theme.LitHubMetaTextStyle
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.designsystem.theme.tabularNumbers
import com.lithub.android.core.model.SavedReply

@Composable
fun SavedRepliesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SavedRepliesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message.resolve(context))
        viewModel.clearStatusMessage()
    }

    LaunchedEffect(uiState.pendingUndoSavedReply) {
        val deleted = uiState.pendingUndoSavedReply ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result =
            snackbarHostState.showSnackbar(
                message = resources.getString(R.string.saved_replies_deleted_snackbar, deleted.title),
                actionLabel = resources.getString(R.string.saved_replies_undo),
                duration = SnackbarDuration.Short,
            )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.undoDeleteSavedReply()
        } else {
            viewModel.clearPendingUndoSavedReply()
        }
    }

    SavedRepliesContent(
        savedReplies = uiState.savedReplies,
        snackbarHostState = snackbarHostState,
        onSaveReply = { title, body ->
            viewModel.saveSavedReply(title = title, body = body)
        },
        onDeleteReply = viewModel::deleteSavedReply,
        onBack = {
            viewModel.clearPendingUndoSavedReply()
            onBack()
        },
        modifier = modifier,
    )
}

@Composable
fun SavedRepliesContent(
    savedReplies: List<SavedReply>,
    snackbarHostState: SnackbarHostState,
    onSaveReply: (title: String, body: String) -> Unit,
    onDeleteReply: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    var title by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    val draftGuard =
        rememberLitHubUnsavedDraftGuard(
            hasUnsavedChanges = title.isNotBlank() || body.isNotBlank(),
            onConfirmExit = onBack,
            interceptSystemBack = true,
            alwaysInterceptSystemBack = true,
        )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            LitHubSnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.imePadding(),
            )
        },
        topBar = {
            LitHubTopAppBar(
                title = stringResource(R.string.saved_replies_title),
                subtitle = stringResource(R.string.saved_replies_subtitle),
                onBack = draftGuard::requestExit,
                actions = {
                    Text(
                        text =
                            pluralStringResource(
                                R.plurals.saved_replies_count,
                                savedReplies.size,
                                savedReplies.size,
                            ),
                        style = LitHubMetaTextStyle.tabularNumbers(),
                        color = extended.textTertiary,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding()
                    .imePadding(),
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
            ) {
                if (savedReplies.isEmpty()) {
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                        shape = RoundedCornerShape(0.dp),
                        color = extended.segmentedTrack,
                    ) {
                        Text(
                            text = stringResource(R.string.saved_replies_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(
                            count = savedReplies.size,
                            key = { index -> savedReplies[index].id },
                            contentType = { "saved_reply" },
                        ) { index ->
                            val reply = savedReplies[index]
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(0.dp),
                                color = extended.cardSurface,
                            ) {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = reply.title,
                                            style =
                                                MaterialTheme.typography.titleSmall.copy(
                                                    fontWeight = FontWeight.SemiBold,
                                                ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = reply.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onDeleteReply(reply.id) }) {
                                        Icon(
                                            imageVector = LitHubIcons.DeleteOutline,
                                            contentDescription =
                                                stringResource(
                                                    R.string.saved_replies_delete_cd,
                                                    reply.title,
                                                ),
                                            tint = extended.textTertiary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(extended.cardSurface)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LitHubOutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.saved_replies_field_title)) },
                    placeholder = { Text(stringResource(R.string.saved_replies_field_title_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LitHubOutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text(stringResource(R.string.saved_replies_field_body)) },
                    placeholder = { Text(stringResource(R.string.saved_replies_field_body_placeholder)) },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = {
                        onSaveReply(title.trim(), body.trim())
                        title = ""
                        body = ""
                    },
                    enabled = title.isNotBlank() && body.isNotBlank(),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    shape = RoundedCornerShape(0.dp),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Text(
                        text = stringResource(R.string.saved_replies_add_action),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}
