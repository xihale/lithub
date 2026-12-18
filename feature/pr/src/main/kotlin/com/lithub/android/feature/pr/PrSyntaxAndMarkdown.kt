package com.lithub.android.feature.pr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.lithub.android.core.designsystem.component.LitHubStatusTone
import com.lithub.android.core.designsystem.component.LitHubSyntaxHighlighter
import com.lithub.android.core.designsystem.theme.LitHubTheme
import com.lithub.android.core.model.CodeTheme

internal fun highlightCodeSnippet(
    code: String,
    languageOrFileName: String? = null,
    isDark: Boolean,
    codeTheme: CodeTheme = CodeTheme.VITESSE,
): AnnotatedString = LitHubSyntaxHighlighter.highlightCode(
    code = code,
    language = LitHubSyntaxHighlighter.inferLanguage(languageOrFileName),
    isDark = isDark,
    codeTheme = codeTheme,
)

@Composable
internal fun FlatStatusTag(
    label: String,
    tone: LitHubStatusTone,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val extended = LitHubTheme.extendedColors
    val (container, content) = when (tone) {
        LitHubStatusTone.OPEN -> extended.emeraldContainer to extended.emerald
        LitHubStatusTone.MERGED -> extended.purpleContainer to extended.purple
        LitHubStatusTone.CLOSED -> extended.coralContainer to extended.coral
        LitHubStatusTone.DRAFT -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
        LitHubStatusTone.WARNING -> extended.amberContainer to extended.amber
        LitHubStatusTone.INFO -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        LitHubStatusTone.NEUTRAL -> extended.subtlePill to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(container)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FlatInlineTag(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = LitHubTheme.extendedColors.surfaceInset,
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle = MaterialTheme.typography.labelMedium,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = textStyle,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FlatDetailSkeleton(
    sectionCount: Int = 4,
    modifier: Modifier = Modifier,
) {
    val extended = LitHubTheme.extendedColors
    val blockColor = extended.surfaceInset

    Column(modifier = modifier.fillMaxWidth()) {
        repeat(sectionCount) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (index == 0) 0.72f else 0.45f)
                        .height(if (index == 0) 20.dp else 14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.64f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(blockColor),
                )
            }
            if (index < sectionCount - 1) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = extended.hairline,
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
    }
}
