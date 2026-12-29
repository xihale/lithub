package com.lithub.android.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.lithub.android.core.designsystem.R

/**
 * Marks a semantics node as a heading so TalkBack users can navigate directly between
 * screen titles, modal sheet titles, and section headers.
 */
fun Modifier.litHubHeading(): Modifier =
    semantics {
        heading()
    }

/**
 * Applies standard button disclosure semantics (`Role.Button` + localized `Expanded`/`Collapsed`
 * `stateDescription`) and click handling to an expandable disclosure row or header.
 */
@Composable
fun Modifier.litHubDisclosureSemantics(
    expanded: Boolean,
    onToggle: () -> Unit,
): Modifier {
    val disclosureState =
        stringResource(
            if (expanded) {
                R.string.designsystem_disclosure_expanded
            } else {
                R.string.designsystem_disclosure_collapsed
            },
        )
    return semantics {
        stateDescription = disclosureState
    }.clickable(
        role = Role.Button,
        onClick = onToggle,
    )
}

/**
 * Marks a semantics node as a live region so TalkBack announces dynamic updates automatically.
 * Defaults to [LiveRegionMode.Polite] so announcements do not interrupt ongoing speech.
 */
fun Modifier.litHubLiveRegion(mode: LiveRegionMode = LiveRegionMode.Polite): Modifier =
    semantics {
        liveRegion = mode
    }

/**
 * [Text] with built-in [LiveRegionMode.Polite] semantics for dynamic validation errors,
 * authentication feedback, and inline confirmation banners.
 */
@Composable
fun LitHubLiveRegionText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    liveRegionMode: LiveRegionMode = LiveRegionMode.Polite,
) {
    Text(
        text = text,
        modifier = modifier.litHubLiveRegion(liveRegionMode),
        color = color,
        style = style,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
    )
}

/**
 * Wraps rendered Markdown heading content with merged [heading] semantics so TalkBack
 * supports heading-by-heading navigation across H1 through H6 nodes.
 */
@Composable
fun LitHubMarkdownHeading(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.semantics(mergeDescendants = true) { heading() },
    ) {
        content()
    }
}
