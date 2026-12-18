package com.lithub.android.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material Rounded 24dp icon registry for LitHub.
 * Contains only the icons actually used across the app, avoiding
 * the 14.5 MB material-icons-extended DEX dependency.
 */
object LitHubIcons {
    private val FillBrush = SolidColor(Color.Black)

    private inline fun materialIcon(
        name: String,
        autoMirror: Boolean = false,
        block: ImageVector.Builder.() -> ImageVector.Builder,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = autoMirror,
    ).block().build()

    private inline fun ImageVector.Builder.iconPath(
        pathBuilder: PathBuilder.() -> Unit,
    ): ImageVector.Builder = path(fill = FillBrush, pathBuilder = pathBuilder)

    private inline fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.9f,
        pathBuilder: PathBuilder.() -> Unit,
    ): ImageVector.Builder = path(
        stroke = FillBrush,
        strokeLineWidth = strokeWidth,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
        pathBuilder = pathBuilder,
    )

    private var _arrowBack: ImageVector? = null
    val ArrowBack: ImageVector
        get() {
            _arrowBack?.let { return it }
            return materialIcon(name = "LitHub.ArrowBack", autoMirror = true) {
                iconPath {
                    moveTo(19.0f, 11.0f)
                    horizontalLineTo(7.83f)
                    lineToRelative(4.88f, -4.88f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.42f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-6.59f, 6.59f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(6.59f, 6.59f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(7.83f, 13.0f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                }
            }.also { _arrowBack = it }
        }

    private var _arrowForward: ImageVector? = null
    val ArrowForward: ImageVector
        get() {
            _arrowForward?.let { return it }
            return materialIcon(name = "LitHub.ArrowForward", autoMirror = true) {
                iconPath {
                    moveTo(5.0f, 13.0f)
                    horizontalLineToRelative(11.17f)
                    lineToRelative(-4.88f, 4.88f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.42f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(6.59f, -6.59f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-6.58f, -6.6f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineTo(16.17f, 11.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                }
            }.also { _arrowForward = it }
        }

    private var _callSplit: ImageVector? = null
    val CallSplit: ImageVector
        get() {
            _callSplit?.let { return it }
            return materialIcon(name = "LitHub.CallSplit", autoMirror = true) {
                iconPath {
                    moveTo(14.85f, 4.85f)
                    lineToRelative(1.44f, 1.44f)
                    lineToRelative(-2.88f, 2.88f)
                    lineToRelative(1.42f, 1.42f)
                    lineToRelative(2.88f, -2.88f)
                    lineToRelative(1.44f, 1.44f)
                    curveToRelative(0.31f, 0.31f, 0.85f, 0.09f, 0.85f, -0.36f)
                    verticalLineTo(4.5f)
                    curveToRelative(0.0f, -0.28f, -0.22f, -0.5f, -0.5f, -0.5f)
                    horizontalLineToRelative(-4.29f)
                    curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.36f, 0.85f)
                    close()
                    moveTo(8.79f, 4.0f)
                    horizontalLineTo(4.5f)
                    curveToRelative(-0.28f, 0.0f, -0.5f, 0.22f, -0.5f, 0.5f)
                    verticalLineToRelative(4.29f)
                    curveToRelative(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f)
                    lineTo(6.29f, 7.7f)
                    lineTo(11.0f, 12.4f)
                    verticalLineTo(19.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-7.0f)
                    curveToRelative(0.0f, -0.26f, -0.11f, -0.52f, -0.29f, -0.71f)
                    lineToRelative(-5.0f, -5.01f)
                    lineToRelative(1.44f, -1.44f)
                    curveToRelative(0.31f, -0.3f, 0.09f, -0.84f, -0.36f, -0.84f)
                    close()
                }
            }.also { _callSplit = it }
        }

    private var _chat: ImageVector? = null
    val Chat: ImageVector
        get() {
            _chat?.let { return it }
            return materialIcon(name = "LitHub.Chat", autoMirror = true) {
                iconPath {
                    moveTo(20.0f, 2.0f)
                    lineTo(4.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
                    lineTo(2.0f, 22.0f)
                    lineToRelative(4.0f, -4.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(22.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(7.0f, 9.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    lineTo(7.0f, 11.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                    moveTo(13.0f, 14.0f)
                    lineTo(7.0f, 14.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(17.0f, 8.0f)
                    lineTo(7.0f, 8.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _chat = it }
        }

    private var _mergeType: ImageVector? = null
    val MergeType: ImageVector
        get() {
            _mergeType?.let { return it }
            return materialIcon(name = "LitHub.MergeType", autoMirror = true) {
                iconPath {
                    moveTo(17.7f, 19.7f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.7f, -2.7f)
                    lineTo(13.59f, 17.0f)
                    lineToRelative(2.7f, 2.7f)
                    curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
                    close()
                    moveTo(8.71f, 8.0f)
                    horizontalLineTo(11.0f)
                    verticalLineToRelative(5.59f)
                    lineToRelative(-4.71f, 4.7f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(4.71f, -4.7f)
                    curveToRelative(0.38f, -0.38f, 0.59f, -0.88f, 0.59f, -1.41f)
                    verticalLineTo(8.0f)
                    horizontalLineToRelative(2.29f)
                    curveToRelative(0.45f, 0.0f, 0.67f, -0.54f, 0.35f, -0.85f)
                    lineToRelative(-3.29f, -3.29f)
                    curveToRelative(-0.2f, -0.2f, -0.51f, -0.2f, -0.71f, 0.0f)
                    lineTo(8.35f, 7.15f)
                    curveToRelative(-0.31f, 0.31f, -0.09f, 0.85f, 0.36f, 0.85f)
                    close()
                }
            }.also { _mergeType = it }
        }

    private var _openInNew: ImageVector? = null
    val OpenInNew: ImageVector
        get() {
            _openInNew?.let { return it }
            return materialIcon(name = "LitHub.OpenInNew", autoMirror = true) {
                iconPath {
                    moveTo(18.0f, 19.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(5.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(5.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(14.0f, 4.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.59f)
                    lineToRelative(-9.13f, 9.13f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(19.0f, 6.41f)
                    verticalLineTo(9.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                }
            }.also { _openInNew = it }
        }

    private var _wrapText: ImageVector? = null
    val WrapText: ImageVector
        get() {
            _wrapText?.let { return it }
            return materialIcon(name = "LitHub.WrapText", autoMirror = true) {
                iconPath {
                    moveTo(5.0f, 7.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    lineTo(5.0f, 5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(16.83f, 11.0f)
                    lineTo(5.0f, 11.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(12.13f)
                    curveToRelative(1.0f, 0.0f, 1.93f, 0.67f, 2.09f, 1.66f)
                    curveToRelative(0.21f, 1.25f, -0.76f, 2.34f, -1.97f, 2.34f)
                    lineTo(15.0f, 17.0f)
                    verticalLineToRelative(-0.79f)
                    curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
                    lineToRelative(-1.79f, 1.79f)
                    curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
                    lineToRelative(1.79f, 1.79f)
                    curveToRelative(0.32f, 0.32f, 0.85f, 0.09f, 0.85f, -0.35f)
                    lineTo(15.0f, 19.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(2.34f, 0.0f, 4.21f, -2.01f, 3.98f, -4.39f)
                    curveToRelative(-0.2f, -2.08f, -2.06f, -3.61f, -4.15f, -3.61f)
                    close()
                    moveTo(9.0f, 17.0f)
                    lineTo(5.0f, 17.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                }
            }.also { _wrapText = it }
        }

    private var _accountTree: ImageVector? = null
    val AccountTree: ImageVector
        get() {
            _accountTree?.let { return it }
            return materialIcon(name = "LitHub.AccountTree") {
                iconPath {
                    moveTo(17.0f, 11.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(1.11f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.11f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineToRelative(-3.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(9.01f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.11f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.9f, 3.0f, 2.0f, 3.9f, 2.0f, 5.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 1.11f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(1.11f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(8.0f)
                    horizontalLineTo(11.0f)
                    verticalLineToRelative(7.01f)
                    curveToRelative(0.0f, 1.65f, 1.34f, 2.99f, 2.99f, 2.99f)
                    horizontalLineTo(15.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 1.11f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(1.11f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-4.0f)
                    curveToRelative(0.0f, -1.11f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineToRelative(-3.0f)
                    curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(-1.01f)
                    curveTo(13.45f, 16.0f, 13.0f, 15.55f, 13.0f, 15.01f)
                    verticalLineTo(8.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(1.0f)
                    curveTo(15.0f, 10.1f, 15.9f, 11.0f, 17.0f, 11.0f)
                    close()
                }
            }.also { _accountTree = it }
        }

    private var _add: ImageVector? = null
    val Add: ImageVector
        get() {
            _add?.let { return it }
            return materialIcon(name = "LitHub.Add") {
                iconPath {
                    moveTo(18.0f, 13.0f)
                    horizontalLineToRelative(-5.0f)
                    verticalLineToRelative(5.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineToRelative(-5.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(5.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineToRelative(5.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _add = it }
        }

    private var _addCircleOutline: ImageVector? = null
    val AddCircleOutline: ImageVector
        get() {
            _addCircleOutline?.let { return it }
            return materialIcon(name = "LitHub.AddCircleOutline") {
                iconPath {
                    moveTo(12.0f, 7.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(3.0f)
                    lineTo(8.0f, 11.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(3.0f)
                    verticalLineToRelative(3.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-3.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-3.0f)
                    lineTo(13.0f, 8.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                }
            }.also { _addCircleOutline = it }
        }

    private var _addComment: ImageVector? = null
    val AddComment: ImageVector
        get() {
            _addComment?.let { return it }
            return materialIcon(name = "LitHub.AddComment") {
                iconPath {
                    moveTo(22.0f, 4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    lineTo(4.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    lineToRelative(4.0f, 4.0f)
                    lineTo(22.0f, 4.0f)
                    close()
                    moveTo(16.0f, 11.0f)
                    horizontalLineToRelative(-3.0f)
                    verticalLineToRelative(3.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineToRelative(-3.0f)
                    lineTo(8.0f, 11.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(3.0f)
                    lineTo(11.0f, 6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(3.0f)
                    horizontalLineToRelative(3.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _addComment = it }
        }

    private var _addReaction: ImageVector? = null
    val AddReaction: ImageVector
        get() {
            _addReaction?.let { return it }
            return materialIcon(name = "LitHub.AddReaction") {
                iconPath {
                    moveTo(24.0f, 4.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(-1.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineToRelative(1.0f)
                    curveTo(23.55f, 3.0f, 24.0f, 3.45f, 24.0f, 4.0f)
                    close()
                    moveTo(21.52f, 8.95f)
                    curveTo(21.83f, 9.91f, 22.0f, 10.94f, 22.0f, 12.0f)
                    curveToRelative(0.0f, 5.52f, -4.48f, 10.0f, -10.0f, 10.0f)
                    reflectiveCurveTo(2.0f, 17.52f, 2.0f, 12.0f)
                    curveTo(2.0f, 6.48f, 6.48f, 2.0f, 12.0f, 2.0f)
                    curveToRelative(1.5f, 0.0f, 2.92f, 0.34f, 4.2f, 0.94f)
                    curveTo(16.08f, 3.27f, 16.0f, 3.62f, 16.0f, 4.0f)
                    curveToRelative(0.0f, 1.35f, 0.9f, 2.5f, 2.13f, 2.87f)
                    curveTo(18.5f, 8.1f, 19.65f, 9.0f, 21.0f, 9.0f)
                    curveTo(21.18f, 9.0f, 21.35f, 8.98f, 21.52f, 8.95f)
                    close()
                    moveTo(7.0f, 9.5f)
                    curveTo(7.0f, 10.33f, 7.67f, 11.0f, 8.5f, 11.0f)
                    reflectiveCurveTo(10.0f, 10.33f, 10.0f, 9.5f)
                    reflectiveCurveTo(9.33f, 8.0f, 8.5f, 8.0f)
                    reflectiveCurveTo(7.0f, 8.67f, 7.0f, 9.5f)
                    close()
                    moveTo(16.31f, 14.0f)
                    horizontalLineTo(7.69f)
                    curveToRelative(-0.38f, 0.0f, -0.63f, 0.42f, -0.44f, 0.75f)
                    curveTo(8.2f, 16.39f, 9.97f, 17.5f, 12.0f, 17.5f)
                    reflectiveCurveToRelative(3.8f, -1.11f, 4.75f, -2.75f)
                    curveTo(16.94f, 14.42f, 16.7f, 14.0f, 16.31f, 14.0f)
                    close()
                    moveTo(17.0f, 9.5f)
                    curveTo(17.0f, 8.67f, 16.33f, 8.0f, 15.5f, 8.0f)
                    reflectiveCurveTo(14.0f, 8.67f, 14.0f, 9.5f)
                    reflectiveCurveToRelative(0.67f, 1.5f, 1.5f, 1.5f)
                    reflectiveCurveTo(17.0f, 10.33f, 17.0f, 9.5f)
                    close()
                }
            }.also { _addReaction = it }
        }

    private var _adjust: ImageVector? = null
    val Adjust: ImageVector
        get() {
            _adjust?.let { return it }
            return materialIcon(name = "LitHub.Adjust") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.49f, 2.0f, 2.0f, 6.49f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.49f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.49f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.51f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(15.0f, 12.0f)
                    curveToRelative(0.0f, 1.66f, -1.34f, 3.0f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(-3.0f, -1.34f, -3.0f, -3.0f)
                    reflectiveCurveToRelative(1.34f, -3.0f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
                    close()
                }
            }.also { _adjust = it }
        }

    private var _chatBubbleOutline: ImageVector? = null
    val ChatBubbleOutline: ImageVector
        get() {
            _chatBubbleOutline?.let { return it }
            return materialIcon(name = "LitHub.ChatBubbleOutline") {
                iconPath {
                    moveTo(20.0f, 4.0f)
                    verticalLineToRelative(12.0f)
                    horizontalLineTo(5.17f)
                    lineTo(4.0f, 17.17f)
                    verticalLineTo(4.0f)
                    horizontalLineTo(20.0f)
                    moveTo(20.0f, 2.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.9f, 2.0f, 2.0f, 2.9f, 2.0f, 4.0f)
                    verticalLineToRelative(15.59f)
                    curveToRelative(0.0f, 0.89f, 1.08f, 1.34f, 1.71f, 0.71f)
                    lineTo(6.0f, 18.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(4.0f)
                    curveTo(22.0f, 2.9f, 21.1f, 2.0f, 20.0f, 2.0f)
                    lineTo(20.0f, 2.0f)
                    close()
                }
            }.also { _chatBubbleOutline = it }
        }

    private var _check: ImageVector? = null
    val Check: ImageVector
        get() {
            _check?.let { return it }
            return materialIcon(name = "LitHub.Check") {
                iconPath {
                    moveTo(9.0f, 16.17f)
                    lineTo(5.53f, 12.7f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(4.18f, 4.18f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(20.29f, 7.71f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineTo(9.0f, 16.17f)
                    close()
                }
            }.also { _check = it }
        }

    private var _checkCircle: ImageVector? = null
    val CheckCircle: ImageVector
        get() {
            _checkCircle?.let { return it }
            return materialIcon(name = "LitHub.CheckCircle") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(9.29f, 16.29f)
                    lineTo(5.7f, 12.7f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    lineTo(10.0f, 14.17f)
                    lineToRelative(6.88f, -6.88f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-7.59f, 7.59f)
                    curveToRelative(-0.38f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
                    close()
                }
            }.also { _checkCircle = it }
        }

    private var _checkCircleOutline: ImageVector? = null
    val CheckCircleOutline: ImageVector
        get() {
            _checkCircleOutline?.let { return it }
            return materialIcon(name = "LitHub.CheckCircleOutline") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.41f, 0.0f, -8.0f, -3.59f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.59f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.59f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.59f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(15.88f, 8.29f)
                    lineTo(10.0f, 14.17f)
                    lineToRelative(-1.88f, -1.88f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(2.59f, 2.59f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(17.3f, 9.7f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.42f, 0.0f)
                    close()
                }
            }.also { _checkCircleOutline = it }
        }

    private var _chevronRight: ImageVector? = null
    val ChevronRight: ImageVector
        get() {
            _chevronRight?.let { return it }
            return materialIcon(name = "LitHub.ChevronRight") {
                iconPath {
                    moveTo(9.29f, 6.71f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineTo(13.17f, 12.0f)
                    lineToRelative(-3.88f, 3.88f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(4.59f, -4.59f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(10.7f, 6.7f)
                    curveToRelative(-0.38f, -0.38f, -1.02f, -0.38f, -1.41f, 0.01f)
                    close()
                }
            }.also { _chevronRight = it }
        }

    private var _close: ImageVector? = null
    val Close: ImageVector
        get() {
            _close?.let { return it }
            return materialIcon(name = "LitHub.Close") {
                iconPath {
                    moveTo(18.3f, 5.71f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineTo(12.0f, 10.59f)
                    lineTo(7.11f, 5.7f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineTo(10.59f, 12.0f)
                    lineTo(5.7f, 16.89f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(12.0f, 13.41f)
                    lineToRelative(4.89f, 4.89f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(13.41f, 12.0f)
                    lineToRelative(4.89f, -4.89f)
                    curveToRelative(0.38f, -0.38f, 0.38f, -1.02f, 0.0f, -1.4f)
                    close()
                }
            }.also { _close = it }
        }

    private var _code: ImageVector? = null
    val Code: ImageVector
        get() {
            _code?.let { return it }
            return materialIcon(name = "LitHub.Code") {
                iconPath {
                    moveTo(8.7f, 15.9f)
                    lineTo(4.8f, 12.0f)
                    lineToRelative(3.9f, -3.9f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.01f, 0.0f, -1.4f)
                    curveToRelative(-0.39f, -0.39f, -1.01f, -0.39f, -1.4f, 0.0f)
                    lineToRelative(-4.59f, 4.59f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(4.59f, 4.6f)
                    curveToRelative(0.39f, 0.39f, 1.01f, 0.39f, 1.4f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.01f, 0.0f, -1.4f)
                    close()
                    moveTo(15.3f, 15.9f)
                    lineToRelative(3.9f, -3.9f)
                    lineToRelative(-3.9f, -3.9f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.01f, 0.0f, -1.4f)
                    curveToRelative(0.39f, -0.39f, 1.01f, -0.39f, 1.4f, 0.0f)
                    lineToRelative(4.59f, 4.59f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-4.59f, 4.6f)
                    curveToRelative(-0.39f, 0.39f, -1.01f, 0.39f, -1.4f, 0.0f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.01f, 0.0f, -1.4f)
                    close()
                }
            }.also { _code = it }
        }

    private var _commit: ImageVector? = null
    val Commit: ImageVector
        get() {
            _commit?.let { return it }
            return materialIcon(name = "LitHub.Commit") {
                iconPath {
                    moveTo(21.0f, 13.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-4.1f)
                    horizontalLineToRelative(0.0f)
                    curveToRelative(-0.46f, -2.28f, -2.48f, -4.0f, -4.9f, -4.0f)
                    reflectiveCurveToRelative(-4.44f, 1.72f, -4.9f, 4.0f)
                    horizontalLineToRelative(0.0f)
                    horizontalLineTo(3.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(4.1f)
                    horizontalLineToRelative(0.0f)
                    curveToRelative(0.46f, 2.28f, 2.48f, 4.0f, 4.9f, 4.0f)
                    reflectiveCurveToRelative(4.44f, -1.72f, 4.9f, -4.0f)
                    horizontalLineToRelative(0.0f)
                    horizontalLineTo(21.0f)
                    close()
                    moveTo(12.0f, 15.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, -1.34f, -3.0f, -3.0f)
                    reflectiveCurveToRelative(1.34f, -3.0f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
                    reflectiveCurveTo(13.66f, 15.0f, 12.0f, 15.0f)
                    close()
                }
            }.also { _commit = it }
        }

    private var _contentCopy: ImageVector? = null
    val ContentCopy: ImageVector
        get() {
            _contentCopy?.let { return it }
            return materialIcon(name = "LitHub.ContentCopy") {
                iconPath {
                    moveTo(15.0f, 20.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(0.0f)
                    curveTo(3.45f, 6.0f, 3.0f, 6.45f, 3.0f, 7.0f)
                    verticalLineToRelative(13.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(0.0f)
                    curveTo(16.0f, 20.45f, 15.55f, 20.0f, 15.0f, 20.0f)
                    close()
                    moveTo(20.0f, 16.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(9.0f)
                    curveTo(7.9f, 2.0f, 7.0f, 2.9f, 7.0f, 4.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(9.0f)
                    curveTo(19.1f, 18.0f, 20.0f, 17.1f, 20.0f, 16.0f)
                    close()
                    moveTo(18.0f, 16.0f)
                    horizontalLineTo(9.0f)
                    verticalLineTo(4.0f)
                    horizontalLineToRelative(9.0f)
                    verticalLineTo(16.0f)
                    close()
                }
            }.also { _contentCopy = it }
        }

    private var _darkMode: ImageVector? = null
    val DarkMode: ImageVector
        get() {
            _darkMode?.let { return it }
            return materialIcon(name = "LitHub.DarkMode") {
                iconPath {
                    moveTo(11.01f, 3.05f)
                    curveTo(6.51f, 3.54f, 3.0f, 7.36f, 3.0f, 12.0f)
                    curveToRelative(0.0f, 4.97f, 4.03f, 9.0f, 9.0f, 9.0f)
                    curveToRelative(4.63f, 0.0f, 8.45f, -3.5f, 8.95f, -8.0f)
                    curveToRelative(0.09f, -0.79f, -0.78f, -1.42f, -1.54f, -0.95f)
                    curveToRelative(-0.84f, 0.54f, -1.84f, 0.85f, -2.91f, 0.85f)
                    curveToRelative(-2.98f, 0.0f, -5.4f, -2.42f, -5.4f, -5.4f)
                    curveToRelative(0.0f, -1.06f, 0.31f, -2.06f, 0.84f, -2.89f)
                    curveTo(12.39f, 3.94f, 11.9f, 2.98f, 11.01f, 3.05f)
                    close()
                }
            }.also { _darkMode = it }
        }

    private var _description: ImageVector? = null
    val Description: ImageVector
        get() {
            _description?.let { return it }
            return materialIcon(name = "LitHub.Description") {
                iconPath {
                    moveTo(14.59f, 2.59f)
                    curveToRelative(-0.38f, -0.38f, -0.89f, -0.59f, -1.42f, -0.59f)
                    lineTo(6.0f, 2.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(16.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 1.99f, 2.0f)
                    lineTo(18.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(20.0f, 8.83f)
                    curveToRelative(0.0f, -0.53f, -0.21f, -1.04f, -0.59f, -1.41f)
                    lineToRelative(-4.82f, -4.83f)
                    close()
                    moveTo(15.0f, 18.0f)
                    lineTo(9.0f, 18.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(15.0f, 14.0f)
                    lineTo(9.0f, 14.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(6.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(13.0f, 8.0f)
                    lineTo(13.0f, 3.5f)
                    lineTo(18.5f, 9.0f)
                    lineTo(14.0f, 9.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    close()
                }
            }.also { _description = it }
        }

    private var _doneAll: ImageVector? = null
    val DoneAll: ImageVector
        get() {
            _doneAll?.let { return it }
            return materialIcon(name = "LitHub.DoneAll") {
                iconPath {
                    moveTo(17.3f, 6.3f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-5.64f, 5.64f)
                    lineToRelative(1.41f, 1.41f)
                    lineTo(17.3f, 7.7f)
                    curveToRelative(0.38f, -0.38f, 0.38f, -1.02f, 0.0f, -1.4f)
                    close()
                    moveTo(21.54f, 6.29f)
                    lineToRelative(-9.88f, 9.88f)
                    lineToRelative(-3.48f, -3.47f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(4.18f, 4.18f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(22.95f, 7.71f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    horizontalLineToRelative(-0.01f)
                    curveToRelative(-0.38f, -0.4f, -1.01f, -0.4f, -1.4f, -0.01f)
                    close()
                    moveTo(1.12f, 14.12f)
                    lineTo(5.3f, 18.3f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(0.7f, -0.7f)
                    lineToRelative(-4.88f, -4.9f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.42f)
                    close()
                }
            }.also { _doneAll = it }
        }

    private var _editNote: ImageVector? = null
    val EditNote: ImageVector
        get() {
            _editNote?.let { return it }
            return materialIcon(name = "LitHub.EditNote") {
                iconPath {
                    moveTo(14.0f, 11.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(9.0f)
                    curveTo(13.55f, 10.0f, 14.0f, 10.45f, 14.0f, 11.0f)
                    close()
                    moveTo(3.0f, 7.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(9.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(4.0f)
                    curveTo(3.45f, 6.0f, 3.0f, 6.45f, 3.0f, 7.0f)
                    close()
                    moveTo(10.0f, 15.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(5.0f)
                    curveTo(9.55f, 16.0f, 10.0f, 15.55f, 10.0f, 15.0f)
                    close()
                    moveTo(18.01f, 12.87f)
                    lineToRelative(0.71f, -0.71f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    lineToRelative(0.71f, 0.71f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-0.71f, 0.71f)
                    lineTo(18.01f, 12.87f)
                    close()
                    moveTo(17.3f, 13.58f)
                    lineToRelative(-5.16f, 5.16f)
                    curveTo(12.05f, 18.83f, 12.0f, 18.95f, 12.0f, 19.09f)
                    verticalLineToRelative(1.41f)
                    curveToRelative(0.0f, 0.28f, 0.22f, 0.5f, 0.5f, 0.5f)
                    horizontalLineToRelative(1.41f)
                    curveToRelative(0.13f, 0.0f, 0.26f, -0.05f, 0.35f, -0.15f)
                    lineToRelative(5.16f, -5.16f)
                    lineTo(17.3f, 13.58f)
                    close()
                }
            }.also { _editNote = it }
        }

    private var _errorOutline: ImageVector? = null
    val ErrorOutline: ImageVector
        get() {
            _errorOutline?.let { return it }
            return materialIcon(name = "LitHub.ErrorOutline") {
                iconPath {
                    moveTo(12.0f, 7.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(4.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(-1.0f, -0.45f, -1.0f, -1.0f)
                    lineTo(11.0f, 8.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(13.0f, 17.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                }
            }.also { _errorOutline = it }
        }

    private var _explore: ImageVector? = null
    val Explore: ImageVector
        get() {
            _explore?.let { return it }
            return materialIcon(name = "LitHub.Explore") {
                iconPath {
                    moveTo(12.0f, 10.9f)
                    curveToRelative(-0.61f, 0.0f, -1.1f, 0.49f, -1.1f, 1.1f)
                    reflectiveCurveToRelative(0.49f, 1.1f, 1.1f, 1.1f)
                    curveToRelative(0.61f, 0.0f, 1.1f, -0.49f, 1.1f, -1.1f)
                    reflectiveCurveToRelative(-0.49f, -1.1f, -1.1f, -1.1f)
                    close()
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(14.19f, 14.19f)
                    lineTo(6.0f, 18.0f)
                    lineToRelative(3.81f, -8.19f)
                    lineTo(18.0f, 6.0f)
                    lineToRelative(-3.81f, 8.19f)
                    close()
                }
            }.also { _explore = it }
        }

    private var _folder: ImageVector? = null
    val Folder: ImageVector
        get() {
            _folder?.let { return it }
            return materialIcon(name = "LitHub.Folder") {
                iconPath {
                    moveTo(10.59f, 4.59f)
                    curveTo(10.21f, 4.21f, 9.7f, 4.0f, 9.17f, 4.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
                    lineTo(2.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(8.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineToRelative(-8.0f)
                    lineToRelative(-1.41f, -1.41f)
                    close()
                }
            }.also { _folder = it }
        }

    private var _folderOpen: ImageVector? = null
    val FolderOpen: ImageVector
        get() {
            _folderOpen?.let { return it }
            return materialIcon(name = "LitHub.FolderOpen") {
                iconPath {
                    moveTo(20.0f, 6.0f)
                    horizontalLineToRelative(-8.0f)
                    lineToRelative(-1.41f, -1.41f)
                    curveTo(10.21f, 4.21f, 9.7f, 4.0f, 9.17f, 4.0f)
                    lineTo(4.0f, 4.0f)
                    curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
                    lineTo(2.0f, 18.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    lineTo(22.0f, 8.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(19.0f, 18.0f)
                    lineTo(5.0f, 18.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    lineTo(4.0f, 9.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _folderOpen = it }
        }

    private var _inbox: ImageVector? = null
    val Inbox: ImageVector
        get() {
            _inbox?.let { return it }
            return materialIcon(name = "LitHub.Inbox") {
                iconPath {
                    moveTo(19.0f, 3.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveTo(21.0f, 3.9f, 20.1f, 3.0f, 19.0f, 3.0f)
                    close()
                    moveTo(19.0f, 5.0f)
                    verticalLineToRelative(9.0f)
                    horizontalLineToRelative(-3.56f)
                    curveToRelative(-0.36f, 0.0f, -0.68f, 0.19f, -0.86f, 0.5f)
                    curveTo(14.06f, 15.4f, 13.11f, 16.0f, 12.0f, 16.0f)
                    reflectiveCurveToRelative(-2.06f, -0.6f, -2.58f, -1.5f)
                    curveTo(9.24f, 14.19f, 8.91f, 14.0f, 8.56f, 14.0f)
                    horizontalLineTo(5.0f)
                    verticalLineTo(5.0f)
                    horizontalLineTo(19.0f)
                    close()
                }
            }.also { _inbox = it }
        }

    private var _key: ImageVector? = null
    val Key: ImageVector
        get() {
            _key?.let { return it }
            return materialIcon(name = "LitHub.Key") {
                iconPath {
                    moveTo(20.59f, 10.0f)
                    horizontalLineToRelative(-7.94f)
                    curveTo(11.7f, 7.31f, 8.89f, 5.5f, 5.77f, 6.12f)
                    curveToRelative(-2.29f, 0.46f, -4.15f, 2.3f, -4.63f, 4.58f)
                    curveTo(0.32f, 14.58f, 3.26f, 18.0f, 7.0f, 18.0f)
                    curveToRelative(2.61f, 0.0f, 4.83f, -1.67f, 5.65f, -4.0f)
                    horizontalLineTo(13.0f)
                    lineToRelative(1.29f, 1.29f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineTo(17.0f, 14.0f)
                    lineToRelative(1.29f, 1.29f)
                    curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.42f, 0.0f)
                    lineToRelative(2.59f, -2.61f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, -0.01f, -1.42f)
                    lineToRelative(-0.99f, -0.97f)
                    curveTo(21.1f, 10.1f, 20.85f, 10.0f, 20.59f, 10.0f)
                    close()
                    moveTo(7.0f, 15.0f)
                    curveToRelative(-1.65f, 0.0f, -3.0f, -1.35f, -3.0f, -3.0f)
                    curveToRelative(0.0f, -1.65f, 1.35f, -3.0f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(3.0f, 1.35f, 3.0f, 3.0f)
                    curveTo(10.0f, 13.65f, 8.65f, 15.0f, 7.0f, 15.0f)
                    close()
                }
            }.also { _key = it }
        }

    private var _keyboardArrowDown: ImageVector? = null
    val KeyboardArrowDown: ImageVector
        get() {
            _keyboardArrowDown?.let { return it }
            return materialIcon(name = "LitHub.KeyboardArrowDown") {
                iconPath {
                    moveTo(8.12f, 9.29f)
                    lineTo(12.0f, 13.17f)
                    lineToRelative(3.88f, -3.88f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-4.59f, 4.59f)
                    curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
                    lineTo(6.7f, 10.7f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(0.39f, -0.38f, 1.03f, -0.39f, 1.42f, 0.0f)
                    close()
                }
            }.also { _keyboardArrowDown = it }
        }

    private var _lightMode: ImageVector? = null
    val LightMode: ImageVector
        get() {
            _lightMode?.let { return it }
            return materialIcon(name = "LitHub.LightMode") {
                iconPath {
                    moveTo(12.0f, 7.0f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 5.0f)
                    reflectiveCurveToRelative(2.24f, 5.0f, 5.0f, 5.0f)
                    reflectiveCurveToRelative(5.0f, -2.24f, 5.0f, -5.0f)
                    reflectiveCurveTo(14.76f, 7.0f, 12.0f, 7.0f)
                    lineTo(12.0f, 7.0f)
                    close()
                    moveTo(2.0f, 13.0f)
                    lineToRelative(2.0f, 0.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    lineToRelative(-2.0f, 0.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveTo(1.45f, 13.0f, 2.0f, 13.0f)
                    close()
                    moveTo(20.0f, 13.0f)
                    lineToRelative(2.0f, 0.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    lineToRelative(-2.0f, 0.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveTo(19.45f, 13.0f, 20.0f, 13.0f)
                    close()
                    moveTo(11.0f, 2.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineTo(2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveTo(11.0f, 1.45f, 11.0f, 2.0f)
                    close()
                    moveTo(11.0f, 20.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    curveTo(11.45f, 19.0f, 11.0f, 19.45f, 11.0f, 20.0f)
                    close()
                    moveTo(5.99f, 4.58f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
                    lineToRelative(1.06f, 1.06f)
                    curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
                    reflectiveCurveToRelative(0.39f, -1.03f, 0.0f, -1.41f)
                    lineTo(5.99f, 4.58f)
                    close()
                    moveTo(18.36f, 16.95f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
                    lineToRelative(1.06f, 1.06f)
                    curveToRelative(0.39f, 0.39f, 1.03f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
                    lineTo(18.36f, 16.95f)
                    close()
                    moveTo(19.42f, 5.99f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.06f, 1.06f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
                    reflectiveCurveToRelative(1.03f, 0.39f, 1.41f, 0.0f)
                    lineTo(19.42f, 5.99f)
                    close()
                    moveTo(7.05f, 18.36f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.03f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.06f, 1.06f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.03f, 0.0f, 1.41f)
                    reflectiveCurveToRelative(1.03f, 0.39f, 1.41f, 0.0f)
                    lineTo(7.05f, 18.36f)
                    close()
                }
            }.also { _lightMode = it }
        }

    private var _merge: ImageVector? = null
    val Merge: ImageVector
        get() {
            _merge?.let { return it }
            return materialIcon(name = "LitHub.Merge") {
                iconPath {
                    moveTo(8.71f, 7.71f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(2.59f, -2.59f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    lineToRelative(2.59f, 2.59f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
                    lineTo(13.0f, 6.83f)
                    verticalLineToRelative(5.1f)
                    curveToRelative(0.0f, 1.06f, 0.42f, 2.08f, 1.17f, 2.83f)
                    lineToRelative(4.12f, 4.12f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    reflectiveCurveToRelative(-1.02f, 0.39f, -1.41f, 0.0f)
                    lineTo(12.0f, 15.41f)
                    lineToRelative(-4.88f, 4.88f)
                    curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(4.12f, -4.12f)
                    curveToRelative(0.75f, -0.75f, 1.17f, -1.77f, 1.17f, -2.83f)
                    verticalLineToRelative(-5.1f)
                    lineToRelative(-0.88f, 0.88f)
                    curveTo(9.73f, 8.1f, 9.1f, 8.1f, 8.71f, 7.71f)
                    close()
                }
            }.also { _merge = it }
        }

    private var _moreVert: ImageVector? = null
    val MoreVert: ImageVector
        get() {
            _moreVert?.let { return it }
            return materialIcon(name = "LitHub.MoreVert") {
                iconPath {
                    moveTo(12.0f, 8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(12.0f, 10.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(12.0f, 16.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    reflectiveCurveToRelative(0.9f, 2.0f, 2.0f, 2.0f)
                    reflectiveCurveToRelative(2.0f, -0.9f, 2.0f, -2.0f)
                    reflectiveCurveToRelative(-0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }.also { _moreVert = it }
        }

    private var _notificationsNone: ImageVector? = null
    val NotificationsNone: ImageVector
        get() {
            _notificationsNone?.let { return it }
            return materialIcon(name = "LitHub.NotificationsNone") {
                iconPath {
                    moveTo(19.29f, 17.29f)
                    lineTo(18.0f, 16.0f)
                    verticalLineToRelative(-5.0f)
                    curveToRelative(0.0f, -3.07f, -1.64f, -5.64f, -4.5f, -6.32f)
                    lineTo(13.5f, 4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveTo(7.63f, 5.36f, 6.0f, 7.92f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-1.29f, 1.29f)
                    curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
                    horizontalLineToRelative(13.17f)
                    curveToRelative(0.9f, 0.0f, 1.34f, -1.08f, 0.71f, -1.71f)
                    close()
                    moveTo(16.0f, 17.0f)
                    lineTo(8.0f, 17.0f)
                    verticalLineToRelative(-6.0f)
                    curveToRelative(0.0f, -2.48f, 1.51f, -4.5f, 4.0f, -4.5f)
                    reflectiveCurveToRelative(4.0f, 2.02f, 4.0f, 4.5f)
                    verticalLineToRelative(6.0f)
                    close()
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    close()
                }
            }.also { _notificationsNone = it }
        }

    private var _person: ImageVector? = null
    val Person: ImageVector
        get() {
            _person?.let { return it }
            return materialIcon(name = "LitHub.Person") {
                iconPath {
                    moveTo(12.0f, 12.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    close()
                    moveTo(12.0f, 14.0f)
                    curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    close()
                }
            }.also { _person = it }
        }

    private var _playCircle: ImageVector? = null
    val PlayCircle: ImageVector
        get() {
            _playCircle?.let { return it }
            return materialIcon(name = "LitHub.PlayCircle") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(9.5f, 14.67f)
                    verticalLineTo(9.33f)
                    curveToRelative(0.0f, -0.79f, 0.88f, -1.27f, 1.54f, -0.84f)
                    lineToRelative(4.15f, 2.67f)
                    curveToRelative(0.61f, 0.39f, 0.61f, 1.29f, 0.0f, 1.68f)
                    lineToRelative(-4.15f, 2.67f)
                    curveTo(10.38f, 15.94f, 9.5f, 15.46f, 9.5f, 14.67f)
                    close()
                }
            }.also { _playCircle = it }
        }

    private var _radioButtonUnchecked: ImageVector? = null
    val RadioButtonUnchecked: ImageVector
        get() {
            _radioButtonUnchecked?.let { return it }
            return materialIcon(name = "LitHub.RadioButtonUnchecked") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
                    reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                }
            }.also { _radioButtonUnchecked = it }
        }

    private var _schedule: ImageVector? = null
    val Schedule: ImageVector
        get() {
            _schedule?.let { return it }
            return materialIcon(name = "LitHub.Schedule") {
                iconPath {
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(12.0f, 20.0f)
                    curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
                    reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
                    reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
                    reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
                    close()
                    moveTo(11.78f, 7.0f)
                    horizontalLineToRelative(-0.06f)
                    curveToRelative(-0.4f, 0.0f, -0.72f, 0.32f, -0.72f, 0.72f)
                    verticalLineToRelative(4.72f)
                    curveToRelative(0.0f, 0.35f, 0.18f, 0.68f, 0.49f, 0.86f)
                    lineToRelative(4.15f, 2.49f)
                    curveToRelative(0.34f, 0.2f, 0.78f, 0.1f, 0.98f, -0.24f)
                    curveToRelative(0.21f, -0.34f, 0.1f, -0.79f, -0.25f, -0.99f)
                    lineToRelative(-3.87f, -2.3f)
                    lineTo(12.5f, 7.72f)
                    curveToRelative(0.0f, -0.4f, -0.32f, -0.72f, -0.72f, -0.72f)
                    close()
                }
            }.also { _schedule = it }
        }

    private var _search: ImageVector? = null
    val Search: ImageVector
        get() {
            _search?.let { return it }
            return materialIcon(name = "LitHub.Search") {
                iconPath {
                    moveTo(15.5f, 14.0f)
                    horizontalLineToRelative(-0.79f)
                    lineToRelative(-0.28f, -0.27f)
                    curveToRelative(1.2f, -1.4f, 1.82f, -3.31f, 1.48f, -5.34f)
                    curveToRelative(-0.47f, -2.78f, -2.79f, -5.0f, -5.59f, -5.34f)
                    curveToRelative(-4.23f, -0.52f, -7.79f, 3.04f, -7.27f, 7.27f)
                    curveToRelative(0.34f, 2.8f, 2.56f, 5.12f, 5.34f, 5.59f)
                    curveToRelative(2.03f, 0.34f, 3.94f, -0.28f, 5.34f, -1.48f)
                    lineToRelative(0.27f, 0.28f)
                    verticalLineToRelative(0.79f)
                    lineToRelative(4.25f, 4.25f)
                    curveToRelative(0.41f, 0.41f, 1.08f, 0.41f, 1.49f, 0.0f)
                    curveToRelative(0.41f, -0.41f, 0.41f, -1.08f, 0.0f, -1.49f)
                    lineTo(15.5f, 14.0f)
                    close()
                    moveTo(9.5f, 14.0f)
                    curveTo(7.01f, 14.0f, 5.0f, 11.99f, 5.0f, 9.5f)
                    reflectiveCurveTo(7.01f, 5.0f, 9.5f, 5.0f)
                    reflectiveCurveTo(14.0f, 7.01f, 14.0f, 9.5f)
                    reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
                    close()
                }
            }.also { _search = it }
        }

    private var _share: ImageVector? = null
    val Share: ImageVector
        get() {
            _share?.let { return it }
            return materialIcon(name = "LitHub.Share") {
                iconPath {
                    moveTo(18.0f, 16.08f)
                    curveToRelative(-0.76f, 0.0f, -1.44f, 0.3f, -1.96f, 0.77f)
                    lineTo(8.91f, 12.7f)
                    curveToRelative(0.05f, -0.23f, 0.09f, -0.46f, 0.09f, -0.7f)
                    reflectiveCurveToRelative(-0.04f, -0.47f, -0.09f, -0.7f)
                    lineToRelative(7.05f, -4.11f)
                    curveToRelative(0.54f, 0.5f, 1.25f, 0.81f, 2.04f, 0.81f)
                    curveToRelative(1.66f, 0.0f, 3.0f, -1.34f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
                    reflectiveCurveToRelative(-3.0f, 1.34f, -3.0f, 3.0f)
                    curveToRelative(0.0f, 0.24f, 0.04f, 0.47f, 0.09f, 0.7f)
                    lineTo(8.04f, 9.81f)
                    curveTo(7.5f, 9.31f, 6.79f, 9.0f, 6.0f, 9.0f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    curveToRelative(0.79f, 0.0f, 1.5f, -0.31f, 2.04f, -0.81f)
                    lineToRelative(7.12f, 4.16f)
                    curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
                    curveToRelative(0.0f, 1.61f, 1.31f, 2.92f, 2.92f, 2.92f)
                    reflectiveCurveToRelative(2.92f, -1.31f, 2.92f, -2.92f)
                    reflectiveCurveToRelative(-1.31f, -2.92f, -2.92f, -2.92f)
                    close()
                }
            }.also { _share = it }
        }

    private var _star: ImageVector? = null
    val Star: ImageVector
        get() {
            _star?.let { return it }
            return materialIcon(name = "LitHub.Star") {
                iconPath {
                    moveTo(12.0f, 17.27f)
                    lineToRelative(4.15f, 2.51f)
                    curveToRelative(0.76f, 0.46f, 1.69f, -0.22f, 1.49f, -1.08f)
                    lineToRelative(-1.1f, -4.72f)
                    lineToRelative(3.67f, -3.18f)
                    curveToRelative(0.67f, -0.58f, 0.31f, -1.68f, -0.57f, -1.75f)
                    lineToRelative(-4.83f, -0.41f)
                    lineToRelative(-1.89f, -4.46f)
                    curveToRelative(-0.34f, -0.81f, -1.5f, -0.81f, -1.84f, 0.0f)
                    lineTo(9.19f, 8.63f)
                    lineTo(4.36f, 9.04f)
                    curveToRelative(-0.88f, 0.07f, -1.24f, 1.17f, -0.57f, 1.75f)
                    lineToRelative(3.67f, 3.18f)
                    lineToRelative(-1.1f, 4.72f)
                    curveToRelative(-0.2f, 0.86f, 0.73f, 1.54f, 1.49f, 1.08f)
                    lineTo(12.0f, 17.27f)
                    close()
                }
            }.also { _star = it }
        }

    private var _starBorder: ImageVector? = null
    val StarBorder: ImageVector
        get() {
            _starBorder?.let { return it }
            return materialIcon(name = "LitHub.StarBorder") {
                iconPath {
                    moveTo(19.65f, 9.04f)
                    lineToRelative(-4.84f, -0.42f)
                    lineToRelative(-1.89f, -4.45f)
                    curveToRelative(-0.34f, -0.81f, -1.5f, -0.81f, -1.84f, 0.0f)
                    lineTo(9.19f, 8.63f)
                    lineToRelative(-4.83f, 0.41f)
                    curveToRelative(-0.88f, 0.07f, -1.24f, 1.17f, -0.57f, 1.75f)
                    lineToRelative(3.67f, 3.18f)
                    lineToRelative(-1.1f, 4.72f)
                    curveToRelative(-0.2f, 0.86f, 0.73f, 1.54f, 1.49f, 1.08f)
                    lineToRelative(4.15f, -2.5f)
                    lineToRelative(4.15f, 2.51f)
                    curveToRelative(0.76f, 0.46f, 1.69f, -0.22f, 1.49f, -1.08f)
                    lineToRelative(-1.1f, -4.73f)
                    lineToRelative(3.67f, -3.18f)
                    curveToRelative(0.67f, -0.58f, 0.32f, -1.68f, -0.56f, -1.75f)
                    close()
                    moveTo(12.0f, 15.4f)
                    lineToRelative(-3.76f, 2.27f)
                    lineToRelative(1.0f, -4.28f)
                    lineToRelative(-3.32f, -2.88f)
                    lineToRelative(4.38f, -0.38f)
                    lineTo(12.0f, 6.1f)
                    lineToRelative(1.71f, 4.04f)
                    lineToRelative(4.38f, 0.38f)
                    lineToRelative(-3.32f, 2.88f)
                    lineToRelative(1.0f, 4.28f)
                    lineTo(12.0f, 15.4f)
                    close()
                }
            }.also { _starBorder = it }
        }

    private var _starOutline: ImageVector? = null
    val StarOutline: ImageVector
        get() {
            _starOutline?.let { return it }
            return materialIcon(name = "LitHub.StarOutline") {
                iconPath {
                    moveTo(19.65f, 9.04f)
                    lineToRelative(-4.84f, -0.42f)
                    lineToRelative(-1.89f, -4.45f)
                    curveToRelative(-0.34f, -0.81f, -1.5f, -0.81f, -1.84f, 0.0f)
                    lineTo(9.19f, 8.63f)
                    lineToRelative(-4.83f, 0.41f)
                    curveToRelative(-0.88f, 0.07f, -1.24f, 1.17f, -0.57f, 1.75f)
                    lineToRelative(3.67f, 3.18f)
                    lineToRelative(-1.1f, 4.72f)
                    curveToRelative(-0.2f, 0.86f, 0.73f, 1.54f, 1.49f, 1.08f)
                    lineToRelative(4.15f, -2.5f)
                    lineToRelative(4.15f, 2.51f)
                    curveToRelative(0.76f, 0.46f, 1.69f, -0.22f, 1.49f, -1.08f)
                    lineToRelative(-1.1f, -4.73f)
                    lineToRelative(3.67f, -3.18f)
                    curveToRelative(0.67f, -0.58f, 0.32f, -1.68f, -0.56f, -1.75f)
                    close()
                    moveTo(12.0f, 15.4f)
                    lineToRelative(-3.76f, 2.27f)
                    lineToRelative(1.0f, -4.28f)
                    lineToRelative(-3.32f, -2.88f)
                    lineToRelative(4.38f, -0.38f)
                    lineTo(12.0f, 6.1f)
                    lineToRelative(1.71f, 4.04f)
                    lineToRelative(4.38f, 0.38f)
                    lineToRelative(-3.32f, 2.88f)
                    lineToRelative(1.0f, 4.28f)
                    lineTo(12.0f, 15.4f)
                    close()
                }
            }.also { _starOutline = it }
        }

    private var _sync: ImageVector? = null
    val Sync: ImageVector
        get() {
            _sync?.let { return it }
            return materialIcon(name = "LitHub.Sync") {
                iconPath {
                    moveTo(12.0f, 4.0f)
                    lineTo(12.0f, 2.21f)
                    curveToRelative(0.0f, -0.45f, -0.54f, -0.67f, -0.85f, -0.35f)
                    lineToRelative(-2.8f, 2.79f)
                    curveToRelative(-0.2f, 0.2f, -0.2f, 0.51f, 0.0f, 0.71f)
                    lineToRelative(2.79f, 2.79f)
                    curveToRelative(0.32f, 0.31f, 0.86f, 0.09f, 0.86f, -0.36f)
                    lineTo(12.0f, 6.0f)
                    curveToRelative(3.31f, 0.0f, 6.0f, 2.69f, 6.0f, 6.0f)
                    curveToRelative(0.0f, 0.79f, -0.15f, 1.56f, -0.44f, 2.25f)
                    curveToRelative(-0.15f, 0.36f, -0.04f, 0.77f, 0.23f, 1.04f)
                    curveToRelative(0.51f, 0.51f, 1.37f, 0.33f, 1.64f, -0.34f)
                    curveToRelative(0.37f, -0.91f, 0.57f, -1.91f, 0.57f, -2.95f)
                    curveToRelative(0.0f, -4.42f, -3.58f, -8.0f, -8.0f, -8.0f)
                    close()
                    moveTo(12.0f, 18.0f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, -2.69f, -6.0f, -6.0f)
                    curveToRelative(0.0f, -0.79f, 0.15f, -1.56f, 0.44f, -2.25f)
                    curveToRelative(0.15f, -0.36f, 0.04f, -0.77f, -0.23f, -1.04f)
                    curveToRelative(-0.51f, -0.51f, -1.37f, -0.33f, -1.64f, 0.34f)
                    curveTo(4.2f, 9.96f, 4.0f, 10.96f, 4.0f, 12.0f)
                    curveToRelative(0.0f, 4.42f, 3.58f, 8.0f, 8.0f, 8.0f)
                    verticalLineToRelative(1.79f)
                    curveToRelative(0.0f, 0.45f, 0.54f, 0.67f, 0.85f, 0.35f)
                    lineToRelative(2.79f, -2.79f)
                    curveToRelative(0.2f, -0.2f, 0.2f, -0.51f, 0.0f, -0.71f)
                    lineToRelative(-2.79f, -2.79f)
                    curveToRelative(-0.31f, -0.31f, -0.85f, -0.09f, -0.85f, 0.36f)
                    lineTo(12.0f, 18.0f)
                    close()
                }
            }.also { _sync = it }
        }

    private var _visibility: ImageVector? = null
    val Visibility: ImageVector
        get() {
            _visibility?.let { return it }
            return materialIcon(name = "LitHub.Visibility") {
                iconPath {
                    moveTo(12.0f, 4.0f)
                    curveTo(7.0f, 4.0f, 2.73f, 7.11f, 1.0f, 11.5f)
                    curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
                    reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
                    curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
                    close()
                    moveTo(12.0f, 16.5f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
                    reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
                    reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
                    close()
                    moveTo(12.0f, 8.5f)
                    curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
                    reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
                    close()
                }
            }.also { _visibility = it }
        }

    private var _visibilityOff: ImageVector? = null
    val VisibilityOff: ImageVector
        get() {
            _visibilityOff?.let { return it }
            return materialIcon(name = "LitHub.VisibilityOff") {
                iconPath {
                    moveTo(12.0f, 6.5f)
                    curveToRelative(2.76f, 0.0f, 5.0f, 2.24f, 5.0f, 5.0f)
                    curveToRelative(0.0f, 0.51f, -0.1f, 1.0f, -0.24f, 1.46f)
                    lineToRelative(3.06f, 3.06f)
                    curveToRelative(1.39f, -1.23f, 2.49f, -2.77f, 3.18f, -4.53f)
                    curveTo(21.27f, 7.11f, 17.0f, 4.0f, 12.0f, 4.0f)
                    curveToRelative(-1.27f, 0.0f, -2.49f, 0.2f, -3.64f, 0.57f)
                    lineToRelative(2.17f, 2.17f)
                    curveToRelative(0.47f, -0.14f, 0.96f, -0.24f, 1.47f, -0.24f)
                    close()
                    moveTo(2.71f, 3.16f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(1.97f, 1.97f)
                    curveTo(3.06f, 7.83f, 1.77f, 9.53f, 1.0f, 11.5f)
                    curveTo(2.73f, 15.89f, 7.0f, 19.0f, 12.0f, 19.0f)
                    curveToRelative(1.52f, 0.0f, 2.97f, -0.3f, 4.31f, -0.82f)
                    lineToRelative(2.72f, 2.72f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineTo(4.13f, 3.16f)
                    curveToRelative(-0.39f, -0.39f, -1.03f, -0.39f, -1.42f, 0.0f)
                    close()
                    moveTo(12.0f, 16.5f)
                    curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
                    curveToRelative(0.0f, -0.77f, 0.18f, -1.5f, 0.49f, -2.14f)
                    lineToRelative(1.57f, 1.57f)
                    curveToRelative(-0.03f, 0.18f, -0.06f, 0.37f, -0.06f, 0.57f)
                    curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
                    curveToRelative(0.2f, 0.0f, 0.38f, -0.03f, 0.57f, -0.07f)
                    lineTo(14.14f, 16.0f)
                    curveToRelative(-0.65f, 0.32f, -1.37f, 0.5f, -2.14f, 0.5f)
                    close()
                    moveTo(14.97f, 11.17f)
                    curveToRelative(-0.15f, -1.4f, -1.25f, -2.49f, -2.64f, -2.64f)
                    lineToRelative(2.64f, 2.64f)
                    close()
                }
            }.also { _visibilityOff = it }
        }

    private var _wbSunny: ImageVector? = null
    val WbSunny: ImageVector
        get() {
            _wbSunny?.let { return it }
            return materialIcon(name = "LitHub.WbSunny") {
                iconPath {
                    moveTo(6.05f, 4.14f)
                    lineToRelative(-0.39f, -0.39f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.38f, -1.4f, 0.0f)
                    lineToRelative(-0.01f, 0.01f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.4f)
                    lineToRelative(0.39f, 0.39f)
                    curveToRelative(0.39f, 0.39f, 1.01f, 0.39f, 1.4f, 0.0f)
                    lineToRelative(0.01f, -0.01f)
                    curveToRelative(0.39f, -0.38f, 0.39f, -1.02f, 0.0f, -1.4f)
                    close()
                    moveTo(3.01f, 10.5f)
                    lineTo(1.99f, 10.5f)
                    curveToRelative(-0.55f, 0.0f, -0.99f, 0.44f, -0.99f, 0.99f)
                    verticalLineToRelative(0.01f)
                    curveToRelative(0.0f, 0.55f, 0.44f, 0.99f, 0.99f, 0.99f)
                    lineTo(3.0f, 12.49f)
                    curveToRelative(0.56f, 0.01f, 1.0f, -0.43f, 1.0f, -0.98f)
                    verticalLineToRelative(-0.01f)
                    curveToRelative(0.0f, -0.56f, -0.44f, -1.0f, -0.99f, -1.0f)
                    close()
                    moveTo(12.01f, 0.55f)
                    lineTo(12.0f, 0.55f)
                    curveToRelative(-0.56f, 0.0f, -1.0f, 0.44f, -1.0f, 0.99f)
                    verticalLineToRelative(0.96f)
                    curveToRelative(0.0f, 0.55f, 0.44f, 0.99f, 0.99f, 0.99f)
                    lineTo(12.0f, 3.49f)
                    curveToRelative(0.56f, 0.01f, 1.0f, -0.43f, 1.0f, -0.98f)
                    verticalLineToRelative(-0.97f)
                    curveToRelative(0.0f, -0.55f, -0.44f, -0.99f, -0.99f, -0.99f)
                    close()
                    moveTo(19.75f, 3.76f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, -0.01f)
                    lineToRelative(-0.39f, 0.39f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.4f)
                    lineToRelative(0.01f, 0.01f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.4f, 0.0f)
                    lineToRelative(0.39f, -0.39f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.01f, 0.0f, -1.4f)
                    close()
                    moveTo(17.94f, 18.86f)
                    lineToRelative(0.39f, 0.39f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-0.39f, -0.39f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.38f, -1.4f, 0.0f)
                    curveToRelative(-0.4f, 0.4f, -0.4f, 1.02f, -0.01f, 1.41f)
                    close()
                    moveTo(20.0f, 11.49f)
                    verticalLineToRelative(0.01f)
                    curveToRelative(0.0f, 0.55f, 0.44f, 0.99f, 0.99f, 0.99f)
                    lineTo(22.0f, 12.49f)
                    curveToRelative(0.55f, 0.0f, 0.99f, -0.44f, 0.99f, -0.99f)
                    verticalLineToRelative(-0.01f)
                    curveToRelative(0.0f, -0.55f, -0.44f, -0.99f, -0.99f, -0.99f)
                    horizontalLineToRelative(-1.01f)
                    curveToRelative(-0.55f, 0.0f, -0.99f, 0.44f, -0.99f, 0.99f)
                    close()
                    moveTo(12.0f, 5.5f)
                    curveToRelative(-3.31f, 0.0f, -6.0f, 2.69f, -6.0f, 6.0f)
                    reflectiveCurveToRelative(2.69f, 6.0f, 6.0f, 6.0f)
                    reflectiveCurveToRelative(6.0f, -2.69f, 6.0f, -6.0f)
                    reflectiveCurveToRelative(-2.69f, -6.0f, -6.0f, -6.0f)
                    close()
                    moveTo(11.99f, 22.45f)
                    lineTo(12.0f, 22.45f)
                    curveToRelative(0.55f, 0.0f, 0.99f, -0.44f, 0.99f, -0.99f)
                    verticalLineToRelative(-0.96f)
                    curveToRelative(0.0f, -0.55f, -0.44f, -0.99f, -0.99f, -0.99f)
                    horizontalLineToRelative(-0.01f)
                    curveToRelative(-0.55f, 0.0f, -0.99f, 0.44f, -0.99f, 0.99f)
                    verticalLineToRelative(0.96f)
                    curveToRelative(0.0f, 0.55f, 0.44f, 0.99f, 0.99f, 0.99f)
                    close()
                    moveTo(4.25f, 19.24f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(0.39f, -0.39f)
                    curveToRelative(0.39f, -0.39f, 0.38f, -1.02f, 0.0f, -1.4f)
                    lineToRelative(-0.01f, -0.01f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-0.39f, 0.39f)
                    curveToRelative(-0.38f, 0.4f, -0.38f, 1.02f, 0.01f, 1.41f)
                    close()
                }
            }.also { _wbSunny = it }
        }

    private var _localOffer: ImageVector? = null
    val LocalOffer: ImageVector
        get() {
            _localOffer?.let { return it }
            return materialIcon(name = "LitHub.LocalOffer") {
                iconPath {
                    moveTo(21.41f, 11.58f)
                    lineToRelative(-9.0f, -9.0f)
                    curveTo(12.05f, 2.22f, 11.55f, 2.0f, 11.0f, 2.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(7.0f)
                    curveToRelative(0.0f, 0.55f, 0.22f, 1.05f, 0.59f, 1.42f)
                    lineToRelative(9.0f, 9.0f)
                    curveToRelative(0.36f, 0.36f, 0.86f, 0.58f, 1.41f, 0.58f)
                    curveToRelative(0.55f, 0.0f, 1.05f, -0.22f, 1.41f, -0.59f)
                    lineToRelative(7.0f, -7.0f)
                    curveToRelative(0.37f, -0.36f, 0.59f, -0.86f, 0.59f, -1.41f)
                    curveToRelative(0.0f, -0.55f, -0.23f, -1.06f, -0.59f, -1.42f)
                    close()
                    moveTo(5.5f, 7.0f)
                    curveTo(4.67f, 7.0f, 4.0f, 6.33f, 4.0f, 5.5f)
                    reflectiveCurveTo(4.67f, 4.0f, 5.5f, 4.0f)
                    reflectiveCurveTo(7.0f, 4.67f, 7.0f, 5.5f)
                    reflectiveCurveTo(6.33f, 7.0f, 5.5f, 7.0f)
                    close()
                }
            }.also { _localOffer = it }
        }

    private var _group: ImageVector? = null
    val Group: ImageVector
        get() {
            _group?.let { return it }
            return materialIcon(name = "LitHub.Group") {
                iconPath {
                    moveTo(16.0f, 11.0f)
                    curveToRelative(1.66f, 0.0f, 2.99f, -1.34f, 2.99f, -3.0f)
                    reflectiveCurveTo(17.66f, 5.0f, 16.0f, 5.0f)
                    reflectiveCurveToRelative(-3.0f, 1.34f, -3.0f, 3.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    close()
                    moveTo(8.0f, 11.0f)
                    curveToRelative(1.66f, 0.0f, 2.99f, -1.34f, 2.99f, -3.0f)
                    reflectiveCurveTo(9.66f, 5.0f, 8.0f, 5.0f)
                    reflectiveCurveTo(5.0f, 6.34f, 5.0f, 8.0f)
                    reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
                    close()
                    moveTo(8.0f, 13.0f)
                    curveToRelative(-2.33f, 0.0f, -7.0f, 1.17f, -7.0f, 3.5f)
                    verticalLineTo(18.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.5f)
                    curveToRelative(0.0f, -2.33f, -4.67f, -3.5f, -7.0f, -3.5f)
                    close()
                    moveTo(16.0f, 13.0f)
                    curveToRelative(-0.29f, 0.0f, -0.62f, 0.02f, -0.97f, 0.05f)
                    curveToRelative(1.16f, 0.84f, 1.97f, 1.97f, 1.97f, 3.45f)
                    verticalLineTo(18.0f)
                    curveToRelative(0.0f, 0.35f, -0.07f, 0.69f, -0.18f, 1.0f)
                    horizontalLineTo(22.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.5f)
                    curveToRelative(0.0f, -2.33f, -4.67f, -3.5f, -7.0f, -3.5f)
                    close()
                }
            }.also { _group = it }
        }

    private var _personAdd: ImageVector? = null
    val PersonAdd: ImageVector
        get() {
            _personAdd?.let { return it }
            return materialIcon(name = "LitHub.PersonAdd") {
                iconPath {
                    moveTo(15.0f, 12.0f)
                    curveToRelative(2.21f, 0.0f, 4.0f, -1.79f, 4.0f, -4.0f)
                    reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveToRelative(-4.0f, 1.79f, -4.0f, 4.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    close()
                    moveTo(6.0f, 10.0f)
                    verticalLineTo(8.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(-1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineTo(2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(6.0f)
                    close()
                    moveTo(15.0f, 14.0f)
                    curveToRelative(-2.67f, 0.0f, -8.0f, 1.34f, -8.0f, 4.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    close()
                }
            }.also { _personAdd = it }
        }

    private var _personRemove: ImageVector? = null
    val PersonRemove: ImageVector
        get() {
            _personRemove?.let { return it }
            return materialIcon(name = "LitHub.PersonRemove") {
                iconPath {
                    moveTo(14.0f, 8.0f)
                    curveToRelative(0.0f, -2.21f, -1.79f, -4.0f, -4.0f, -4.0f)
                    reflectiveCurveTo(6.0f, 5.79f, 6.0f, 8.0f)
                    reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
                    reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
                    close()
                    moveTo(2.0f, 18.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
                    reflectiveCurveToRelative(-8.0f, 1.34f, -8.0f, 4.0f)
                    close()
                    moveTo(18.0f, 10.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    close()
                }
            }.also { _personRemove = it }
        }

    private var _dataObject: ImageVector? = null
    val DataObject: ImageVector
        get() {
            _dataObject?.let { return it }
            return materialIcon(name = "LitHub.DataObject") {
                iconPath {
                    moveTo(4.0f, 7.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    horizontalLineTo(2.5f)
                    curveTo(2.22f, 10.0f, 2.0f, 10.22f, 2.0f, 10.5f)
                    verticalLineToRelative(3.0f)
                    curveToRelative(0.0f, 0.28f, 0.22f, 0.5f, 0.5f, 0.5f)
                    horizontalLineTo(3.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(7.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -1.3f, -0.84f, -2.42f, -2.0f, -2.83f)
                    verticalLineToRelative(-0.34f)
                    curveTo(5.16f, 11.42f, 6.0f, 10.3f, 6.0f, 9.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(7.0f)
                    curveTo(5.34f, 4.0f, 4.0f, 5.34f, 4.0f, 7.0f)
                    close()
                    moveTo(21.5f, 10.0f)
                    horizontalLineTo(21.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(7.0f)
                    curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 1.3f, 0.84f, 2.42f, 2.0f, 2.83f)
                    verticalLineToRelative(0.34f)
                    curveToRelative(-1.16f, 0.41f, -2.0f, 1.53f, -2.0f, 2.83f)
                    verticalLineToRelative(2.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(1.66f, 0.0f, 3.0f, -1.34f, 3.0f, -3.0f)
                    verticalLineToRelative(-2.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(0.5f)
                    curveToRelative(0.28f, 0.0f, 0.5f, -0.22f, 0.5f, -0.5f)
                    verticalLineToRelative(-3.0f)
                    curveToRelative(0.0f, -0.28f, -0.22f, -0.5f, -0.5f, -0.5f)
                    close()
                }
            }.also { _dataObject = it }
        }

    private var _bugReport: ImageVector? = null
    val BugReport: ImageVector
        get() {
            _bugReport?.let { return it }
            return materialIcon(name = "LitHub.BugReport") {
                iconPath {
                    moveTo(19.0f, 8.0f)
                    horizontalLineToRelative(-1.81f)
                    curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
                    lineToRelative(0.93f, -0.93f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.47f, 1.47f)
                    curveTo(12.96f, 5.06f, 12.49f, 5.0f, 12.0f, 5.0f)
                    reflectiveCurveToRelative(-0.96f, 0.06f, -1.41f, 0.17f)
                    lineTo(9.11f, 3.7f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(0.92f, 0.93f)
                    curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.09f)
                    curveTo(6.04f, 10.33f, 6.0f, 10.66f, 6.0f, 11.0f)
                    verticalLineToRelative(1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.0f)
                    verticalLineToRelative(1.0f)
                    curveToRelative(0.0f, 0.34f, 0.04f, 0.67f, 0.09f, 1.0f)
                    horizontalLineTo(5.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(1.81f)
                    curveToRelative(1.04f, 1.79f, 2.97f, 3.0f, 5.19f, 3.0f)
                    reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3.0f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-1.09f)
                    curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1.0f)
                    verticalLineToRelative(-1.0f)
                    horizontalLineToRelative(1.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-1.0f)
                    verticalLineToRelative(-1.0f)
                    curveToRelative(0.0f, -0.34f, -0.04f, -0.67f, -0.09f, -1.0f)
                    horizontalLineTo(19.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    close()
                    moveTo(13.0f, 16.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(13.0f, 12.0f)
                    horizontalLineToRelative(-2.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(2.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                }
            }.also { _bugReport = it }
        }

    private var _language: ImageVector? = null
    val Language: ImageVector
        get() {
            _language?.let { return it }
            return materialIcon(name = "LitHub.Language") {
                iconPath {
                    moveTo(11.99f, 2.0f)
                    curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
                    reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
                    curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
                    reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
                    close()
                    moveTo(18.92f, 8.0f)
                    horizontalLineToRelative(-2.95f)
                    curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
                    curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f)
                    close()
                    moveTo(12.0f, 4.04f)
                    curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
                    horizontalLineToRelative(-3.82f)
                    curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f)
                    close()
                    moveTo(4.26f, 14.0f)
                    curveTo(4.1f, 13.36f, 4.0f, 12.69f, 4.0f, 12.0f)
                    reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2.0f)
                    reflectiveCurveToRelative(0.06f, 1.34f, 0.14f, 2.0f)
                    horizontalLineTo(4.26f)
                    close()
                    moveTo(5.08f, 16.0f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
                    curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f)
                    close()
                    moveTo(8.03f, 8.0f)
                    horizontalLineTo(5.08f)
                    curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
                    curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8.0f)
                    close()
                    moveTo(12.0f, 19.96f)
                    curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
                    horizontalLineToRelative(3.82f)
                    curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f)
                    close()
                    moveTo(14.34f, 14.0f)
                    horizontalLineTo(9.66f)
                    curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2.0f)
                    reflectiveCurveToRelative(0.07f, -1.35f, 0.16f, -2.0f)
                    horizontalLineToRelative(4.68f)
                    curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
                    reflectiveCurveToRelative(-0.07f, 1.34f, -0.16f, 2.0f)
                    close()
                    moveTo(14.59f, 19.56f)
                    curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
                    horizontalLineToRelative(2.95f)
                    curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
                    close()
                    moveTo(16.36f, 14.0f)
                    curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
                    reflectiveCurveToRelative(-0.06f, -1.34f, -0.14f, -2.0f)
                    horizontalLineToRelative(3.38f)
                    curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
                    reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
                    horizontalLineToRelative(-3.38f)
                    close()
                }
            }.also { _language = it }
        }

    private var _business: ImageVector? = null
    val Business: ImageVector
        get() {
            _business?.let { return it }
            return materialIcon(name = "LitHub.Business") {
                iconPath {
                    moveTo(12.0f, 7.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.9f, 3.0f, 2.0f, 3.9f, 2.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(9.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    horizontalLineTo(12.0f)
                    close()
                    moveTo(6.0f, 19.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(6.0f, 15.0f)
                    horizontalLineTo(4.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(6.0f, 11.0f)
                    horizontalLineTo(4.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(6.0f, 7.0f)
                    horizontalLineTo(4.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(10.0f, 19.0f)
                    horizontalLineTo(8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(10.0f, 15.0f)
                    horizontalLineTo(8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(10.0f, 11.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(10.0f, 7.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(5.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(2.0f)
                    close()
                    moveTo(19.0f, 19.0f)
                    horizontalLineToRelative(-7.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineTo(9.0f)
                    horizontalLineToRelative(7.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(18.0f, 11.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                    moveTo(18.0f, 15.0f)
                    horizontalLineToRelative(-2.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(2.0f)
                    verticalLineToRelative(-2.0f)
                    close()
                }
            }.also { _business = it }
        }

    private var _locationOn: ImageVector? = null
    val LocationOn: ImageVector
        get() {
            _locationOn?.let { return it }
            return materialIcon(name = "LitHub.LocationOn") {
                iconPath {
                    moveTo(12.0f, 2.0f)
                    curveTo(8.13f, 2.0f, 5.0f, 5.13f, 5.0f, 9.0f)
                    curveToRelative(0.0f, 4.17f, 4.42f, 9.92f, 6.24f, 12.11f)
                    curveToRelative(0.4f, 0.48f, 1.13f, 0.48f, 1.53f, 0.0f)
                    curveTo(14.58f, 18.92f, 19.0f, 13.17f, 19.0f, 9.0f)
                    curveToRelative(0.0f, -3.87f, -3.13f, -7.0f, -7.0f, -7.0f)
                    close()
                    moveTo(12.0f, 11.5f)
                    curveToRelative(-1.38f, 0.0f, -2.5f, -1.12f, -2.5f, -2.5f)
                    reflectiveCurveToRelative(1.12f, -2.5f, 2.5f, -2.5f)
                    reflectiveCurveToRelative(2.5f, 1.12f, 2.5f, 2.5f)
                    reflectiveCurveToRelative(-1.12f, 2.5f, -2.5f, 2.5f)
                    close()
                }
            }.also { _locationOn = it }
        }

    private var _edit: ImageVector? = null
    val Edit: ImageVector
        get() {
            _edit?.let { return it }
            return materialIcon(name = "LitHub.Edit") {
                iconPath {
                    moveTo(3.0f, 17.46f)
                    verticalLineToRelative(3.04f)
                    curveToRelative(0.0f, 0.28f, 0.22f, 0.5f, 0.5f, 0.5f)
                    horizontalLineToRelative(3.04f)
                    curveToRelative(0.13f, 0.0f, 0.26f, -0.05f, 0.35f, -0.15f)
                    lineTo(17.81f, 9.94f)
                    lineToRelative(-3.75f, -3.75f)
                    lineTo(3.15f, 17.1f)
                    curveToRelative(-0.1f, 0.1f, -0.15f, 0.22f, -0.15f, 0.36f)
                    close()
                    moveTo(20.71f, 7.04f)
                    curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0.0f, -1.41f)
                    lineToRelative(-2.34f, -2.34f)
                    curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0.0f)
                    lineToRelative(-1.83f, 1.83f)
                    lineToRelative(3.75f, 3.75f)
                    lineToRelative(1.83f, -1.83f)
                    close()
                }
            }.also { _edit = it }
        }

    private var _sort: ImageVector? = null
    val Sort: ImageVector
        get() {
            _sort?.let { return it }
            return materialIcon(name = "LitHub.Sort", autoMirror = true) {
                iconPath {
                    moveTo(4.0f, 18.0f)
                    horizontalLineToRelative(4.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                    moveTo(3.0f, 7.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(16.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                    moveTo(4.0f, 13.0f)
                    horizontalLineToRelative(10.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    reflectiveCurveToRelative(0.45f, 1.0f, 1.0f, 1.0f)
                    close()
                }
            }.also { _sort = it }
        }

    private var _thumbUp: ImageVector? = null
    val ThumbUp: ImageVector
        get() {
            _thumbUp?.let { return it }
            return materialIcon(name = "LitHub.ThumbUp") {
                iconPath {
                    moveTo(13.12f, 2.06f)
                    lineTo(7.58f, 7.6f)
                    curveTo(7.21f, 7.97f, 7.0f, 8.48f, 7.0f, 9.01f)
                    verticalLineTo(19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(9.0f)
                    curveToRelative(0.8f, 0.0f, 1.52f, -0.48f, 1.84f, -1.21f)
                    lineToRelative(3.26f, -7.61f)
                    curveTo(23.94f, 10.2f, 22.49f, 8.0f, 20.34f, 8.0f)
                    horizontalLineToRelative(-5.65f)
                    lineToRelative(0.95f, -4.58f)
                    curveToRelative(0.1f, -0.5f, -0.05f, -1.01f, -0.41f, -1.37f)
                    curveToRelative(-0.59f, -0.58f, -1.53f, -0.58f, -2.11f, 0.01f)
                    close()
                    moveTo(3.0f, 21.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineToRelative(-8.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    reflectiveCurveToRelative(-2.0f, 0.9f, -2.0f, 2.0f)
                    verticalLineToRelative(8.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    close()
                }
            }.also { _thumbUp = it }
        }

    private var _download: ImageVector? = null
    val Download: ImageVector
        get() {
            _download?.let { return it }
            return materialIcon(name = "LitHub.Download") {
                iconPath {
                    moveTo(16.59f, 9.0f)
                    horizontalLineTo(15.0f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    verticalLineToRelative(5.0f)
                    horizontalLineTo(7.41f)
                    curveToRelative(-0.89f, 0.0f, -1.34f, 1.08f, -0.71f, 1.71f)
                    lineToRelative(4.59f, 4.59f)
                    curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0.0f)
                    lineToRelative(4.59f, -4.59f)
                    curveToRelative(0.63f, -0.63f, 0.19f, -1.71f, -0.7f, -1.71f)
                    close()
                    moveTo(5.0f, 19.0f)
                    curveToRelative(0.0f, 0.55f, 0.45f, 1.0f, 1.0f, 1.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
                    reflectiveCurveToRelative(-0.45f, -1.0f, -1.0f, -1.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, 0.45f, -1.0f, 1.0f)
                    close()
                }
            }.also { _download = it }
        }

    private var _checkBox: ImageVector? = null
    val CheckBox: ImageVector
        get() {
            _checkBox?.let { return it }
            return materialIcon(name = "LitHub.CheckBox") {
                iconPath {
                    moveTo(19.0f, 3.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(10.71f, 16.29f)
                    curveToRelative(-0.39f, 0.39f, -1.02f, 0.39f, -1.41f, 0.0f)
                    lineTo(5.71f, 12.7f)
                    curveToRelative(-0.39f, -0.39f, -0.39f, -1.02f, 0.0f, -1.41f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    lineTo(10.0f, 14.17f)
                    lineToRelative(6.88f, -6.88f)
                    curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0.0f)
                    curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0.0f, 1.41f)
                    lineToRelative(-7.58f, 7.59f)
                    close()
                }
            }.also { _checkBox = it }
        }

    private var _checkBoxOutlineBlank: ImageVector? = null
    val CheckBoxOutlineBlank: ImageVector
        get() {
            _checkBoxOutlineBlank?.let { return it }
            return materialIcon(name = "LitHub.CheckBoxOutlineBlank") {
                iconPath {
                    moveTo(18.0f, 19.0f)
                    horizontalLineTo(6.0f)
                    curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(12.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(12.0f)
                    curveToRelative(0.0f, 0.55f, -0.45f, 1.0f, -1.0f, 1.0f)
                    close()
                    moveTo(19.0f, 3.0f)
                    horizontalLineTo(5.0f)
                    curveTo(3.9f, 3.0f, 3.0f, 3.9f, 3.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(14.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                }
            }.also { _checkBoxOutlineBlank = it }
        }

    private var _notificationsOff: ImageVector? = null
    val NotificationsOff: ImageVector
        get() {
            _notificationsOff?.let { return it }
            return materialIcon(name = "LitHub.NotificationsOff") {
                iconPath {
                    moveTo(12.0f, 22.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    horizontalLineToRelative(-4.0f)
                    curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
                    close()
                    moveTo(18.0f, 14.68f)
                    verticalLineTo(11.0f)
                    curveToRelative(0.0f, -3.08f, -1.64f, -5.64f, -4.5f, -6.32f)
                    verticalLineTo(4.0f)
                    curveToRelative(0.0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
                    reflectiveCurveToRelative(-1.5f, 0.67f, -1.5f, 1.5f)
                    verticalLineToRelative(0.68f)
                    curveToRelative(-0.24f, 0.06f, -0.47f, 0.15f, -0.69f, 0.23f)
                    lineTo(18.0f, 14.68f)
                    close()
                    moveTo(5.41f, 3.35f)
                    lineTo(4.0f, 4.76f)
                    lineToRelative(2.81f, 2.81f)
                    curveTo(6.29f, 8.57f, 6.0f, 9.74f, 6.0f, 11.0f)
                    verticalLineToRelative(5.0f)
                    lineToRelative(-1.29f, 1.29f)
                    curveToRelative(-0.63f, 0.63f, -0.19f, 1.71f, 0.7f, 1.71f)
                    horizontalLineToRelative(11.83f)
                    lineToRelative(2.0f, 2.0f)
                    lineToRelative(1.41f, -1.41f)
                    lineTo(5.41f, 3.35f)
                    close()
                }
            }.also { _notificationsOff = it }
        }

    private var _history: ImageVector? = null
    val History: ImageVector
        get() {
            _history?.let { return it }
            return materialIcon(name = "LitHub.History") {
                iconPath {
                    moveTo(13.26f, 3.0f)
                    curveTo(8.17f, 2.86f, 4.0f, 6.95f, 4.0f, 12.0f)
                    horizontalLineTo(2.21f)
                    curveToRelative(-0.45f, 0.0f, -0.67f, 0.54f, -0.35f, 0.85f)
                    lineToRelative(2.79f, 2.8f)
                    curveToRelative(0.2f, 0.2f, 0.51f, 0.2f, 0.71f, 0.0f)
                    lineToRelative(2.79f, -2.8f)
                    curveToRelative(0.31f, -0.31f, 0.09f, -0.85f, -0.35f, -0.85f)
                    horizontalLineTo(6.0f)
                    curveToRelative(0.0f, -3.9f, 3.18f, -7.05f, 7.1f, -7.0f)
                    curveToRelative(3.72f, 0.05f, 6.85f, 3.18f, 6.9f, 6.9f)
                    curveToRelative(0.05f, 3.91f, -3.1f, 7.1f, -7.0f, 7.1f)
                    curveToRelative(-1.61f, 0.0f, -3.1f, -0.55f, -4.28f, -1.48f)
                    curveToRelative(-0.4f, -0.31f, -0.96f, -0.28f, -1.32f, 0.08f)
                    curveToRelative(-0.42f, 0.42f, -0.39f, 1.12f, 0.08f, 1.49f)
                    curveTo(9.0f, 20.3f, 10.92f, 21.0f, 13.0f, 21.0f)
                    curveToRelative(5.05f, 0.0f, 9.14f, -4.17f, 9.0f, -9.26f)
                    curveToRelative(-0.13f, -4.69f, -4.05f, -8.61f, -8.74f, -8.74f)
                    close()
                    moveTo(12.5f, 8.0f)
                    curveToRelative(-0.41f, 0.0f, -0.75f, 0.34f, -0.75f, 0.75f)
                    verticalLineToRelative(3.68f)
                    curveToRelative(0.0f, 0.35f, 0.19f, 0.68f, 0.49f, 0.86f)
                    lineToRelative(3.12f, 1.85f)
                    curveToRelative(0.36f, 0.21f, 0.82f, 0.09f, 1.03f, -0.26f)
                    curveToRelative(0.21f, -0.36f, 0.09f, -0.82f, -0.26f, -1.03f)
                    lineToRelative(-2.88f, -1.71f)
                    verticalLineTo(8.75f)
                    curveToRelative(0.0f, -0.41f, -0.34f, -0.75f, -0.75f, -0.75f)
                    close()
                }
            }.also { _history = it }
        }

    private var _bookmarkBorder: ImageVector? = null
    val BookmarkBorder: ImageVector
        get() {
            _bookmarkBorder?.let { return it }
            return materialIcon(name = "LitHub.BookmarkBorder") {
                iconPath {
                    moveTo(17.0f, 3.0f)
                    horizontalLineTo(7.0f)
                    curveTo(5.9f, 3.0f, 5.0f, 3.9f, 5.0f, 5.0f)
                    verticalLineToRelative(16.0f)
                    lineToRelative(7.0f, -3.0f)
                    lineToRelative(7.0f, 3.0f)
                    verticalLineTo(5.0f)
                    curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
                    close()
                    moveTo(17.0f, 18.0f)
                    lineToRelative(-5.0f, -2.18f)
                    lineTo(7.0f, 18.0f)
                    verticalLineTo(6.0f)
                    curveToRelative(0.0f, -0.55f, 0.45f, -1.0f, 1.0f, -1.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(0.55f, 0.0f, 1.0f, 0.45f, 1.0f, 1.0f)
                    verticalLineToRelative(12.0f)
                    close()
                }
            }.also { _bookmarkBorder = it }
        }

    private var _gitPullRequest: ImageVector? = null
    val GitPullRequest: ImageVector
        get() {
            _gitPullRequest?.let { return it }
            return materialIcon(name = "LitHub.GitPullRequest") {
                strokePath {
                    // Top-left node
                    moveTo(8.5f, 6.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 3.5f, 6.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 8.5f, 6.0f)
                    // Bottom-left node
                    moveTo(8.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 3.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 8.5f, 18.0f)
                    // Left vertical stem
                    moveTo(6.0f, 8.5f)
                    verticalLineTo(15.5f)
                    // Bottom-right node
                    moveTo(20.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 15.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 20.5f, 18.0f)
                    // Curved branch from bottom-right node up to top arrow
                    moveTo(18.0f, 15.5f)
                    verticalLineTo(9.0f)
                    curveTo(18.0f, 7.34f, 16.66f, 6.0f, 15.0f, 6.0f)
                    horizontalLineTo(12.5f)
                    // Arrowhead pointing left toward base branch
                    moveTo(14.75f, 3.75f)
                    lineTo(12.5f, 6.0f)
                    lineTo(14.75f, 8.25f)
                }
            }.also { _gitPullRequest = it }
        }

    private var _issueOpened: ImageVector? = null
    val IssueOpened: ImageVector
        get() {
            _issueOpened?.let { return it }
            return materialIcon(name = "LitHub.IssueOpened") {
                strokePath {
                    // Clean outer ring
                    moveTo(21.0f, 12.0f)
                    arcTo(9.0f, 9.0f, 0.0f, true, true, 3.0f, 12.0f)
                    arcTo(9.0f, 9.0f, 0.0f, true, true, 21.0f, 12.0f)
                }
                iconPath {
                    // Centered solid dot
                    moveTo(14.2f, 12.0f)
                    arcTo(2.2f, 2.2f, 0.0f, true, true, 9.8f, 12.0f)
                    arcTo(2.2f, 2.2f, 0.0f, true, true, 14.2f, 12.0f)
                    close()
                }
            }.also { _issueOpened = it }
        }

    private var _gitMerge: ImageVector? = null
    val GitMerge: ImageVector
        get() {
            _gitMerge?.let { return it }
            return materialIcon(name = "LitHub.GitMerge") {
                strokePath {
                    // Top-left node
                    moveTo(8.5f, 6.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 3.5f, 6.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 8.5f, 6.0f)
                    // Bottom-left node
                    moveTo(8.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 3.5f, 18.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 8.5f, 18.0f)
                    // Left vertical stem
                    moveTo(6.0f, 8.5f)
                    verticalLineTo(15.5f)
                    // Right merged node
                    moveTo(20.5f, 12.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 15.5f, 12.0f)
                    arcTo(2.5f, 2.5f, 0.0f, true, true, 20.5f, 12.0f)
                    // Merge curve from top-left stem to right node
                    moveTo(6.0f, 8.5f)
                    curveTo(6.0f, 10.9f, 8.2f, 12.0f, 11.5f, 12.0f)
                    horizontalLineTo(15.5f)
                }
            }.also { _gitMerge = it }
        }

    private var _settings: ImageVector? = null
    val Settings: ImageVector
        get() {
            _settings?.let { return it }
            return materialIcon(name = "LitHub.Settings") {
                iconPath {
                    moveTo(19.14f, 12.94f)
                    curveToRelative(0.04f, -0.3f, 0.06f, -0.61f, 0.06f, -0.94f)
                    curveToRelative(0.0f, -0.32f, -0.02f, -0.64f, -0.07f, -0.94f)
                    lineToRelative(2.03f, -1.58f)
                    curveToRelative(0.18f, -0.14f, 0.23f, -0.41f, 0.12f, -0.61f)
                    lineToRelative(-1.92f, -3.32f)
                    curveToRelative(-0.12f, -0.22f, -0.37f, -0.29f, -0.59f, -0.22f)
                    lineToRelative(-2.39f, 0.96f)
                    curveToRelative(-0.5f, -0.38f, -1.03f, -0.7f, -1.62f, -0.94f)
                    lineTo(14.4f, 2.81f)
                    curveToRelative(-0.04f, -0.24f, -0.24f, -0.41f, -0.48f, -0.41f)
                    horizontalLineToRelative(-3.84f)
                    curveToRelative(-0.24f, 0.0f, -0.43f, 0.17f, -0.47f, 0.41f)
                    lineTo(9.25f, 5.35f)
                    curveTo(8.66f, 5.59f, 8.12f, 5.92f, 7.63f, 6.29f)
                    lineTo(5.24f, 5.33f)
                    curveToRelative(-0.22f, -0.08f, -0.47f, 0.0f, -0.59f, 0.22f)
                    lineTo(2.74f, 8.87f)
                    curveTo(2.62f, 9.08f, 2.66f, 9.34f, 2.86f, 9.48f)
                    lineToRelative(2.03f, 1.58f)
                    curveTo(4.84f, 11.36f, 4.8f, 11.69f, 4.8f, 12.0f)
                    reflectiveCurveToRelative(0.02f, 0.64f, 0.07f, 0.94f)
                    lineToRelative(-2.03f, 1.58f)
                    curveToRelative(-0.18f, 0.14f, -0.23f, 0.41f, -0.12f, 0.61f)
                    lineToRelative(1.92f, 3.32f)
                    curveToRelative(0.12f, 0.22f, 0.37f, 0.29f, 0.59f, 0.22f)
                    lineToRelative(2.39f, -0.96f)
                    curveToRelative(0.5f, 0.38f, 1.03f, 0.7f, 1.62f, 0.94f)
                    lineToRelative(0.36f, 2.54f)
                    curveToRelative(0.05f, 0.24f, 0.24f, 0.41f, 0.48f, 0.41f)
                    horizontalLineToRelative(3.84f)
                    curveToRelative(0.24f, 0.0f, 0.44f, -0.17f, 0.47f, -0.41f)
                    lineToRelative(0.36f, -2.54f)
                    curveToRelative(0.59f, -0.24f, 1.13f, -0.56f, 1.62f, -0.94f)
                    lineToRelative(2.39f, 0.96f)
                    curveToRelative(0.22f, 0.08f, 0.47f, 0.0f, 0.59f, -0.22f)
                    lineToRelative(1.92f, -3.32f)
                    curveToRelative(0.12f, -0.22f, 0.07f, -0.47f, -0.12f, -0.61f)
                    lineTo(19.14f, 12.94f)
                    close()
                    moveTo(12.0f, 15.6f)
                    curveToRelative(-1.98f, 0.0f, -3.6f, -1.62f, -3.6f, -3.6f)
                    reflectiveCurveToRelative(1.62f, -3.6f, 3.6f, -3.6f)
                    reflectiveCurveToRelative(3.6f, 1.62f, 3.6f, 3.6f)
                    reflectiveCurveTo(13.98f, 15.6f, 12.0f, 15.6f)
                    close()
                }
            }.also { _settings = it }
        }

    private var _deleteOutline: ImageVector? = null
    val DeleteOutline: ImageVector
        get() {
            _deleteOutline?.let { return it }
            return materialIcon(name = "LitHub.DeleteOutline") {
                iconPath {
                    moveTo(6.0f, 19.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
                    verticalLineTo(7.0f)
                    horizontalLineTo(6.0f)
                    verticalLineTo(19.0f)
                    close()
                    moveTo(8.0f, 9.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(10.0f)
                    horizontalLineTo(8.0f)
                    verticalLineTo(9.0f)
                    close()
                    moveTo(15.5f, 4.0f)
                    lineToRelative(-1.0f, -1.0f)
                    horizontalLineToRelative(-5.0f)
                    lineToRelative(-1.0f, 1.0f)
                    horizontalLineTo(5.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(14.0f)
                    verticalLineTo(4.0f)
                    horizontalLineTo(15.5f)
                    close()
                }
            }.also { _deleteOutline = it }
        }

    private var _logout: ImageVector? = null
    val Logout: ImageVector
        get() {
            _logout?.let { return it }
            return materialIcon(name = "LitHub.Logout") {
                iconPath {
                    moveTo(17.0f, 7.0f)
                    lineToRelative(-1.41f, 1.41f)
                    lineTo(18.17f, 11.0f)
                    horizontalLineTo(8.0f)
                    verticalLineToRelative(2.0f)
                    horizontalLineToRelative(10.17f)
                    lineToRelative(-2.58f, 2.58f)
                    lineTo(17.0f, 17.0f)
                    lineToRelative(5.0f, -5.0f)
                    lineTo(17.0f, 7.0f)
                    close()
                    moveTo(4.0f, 5.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineTo(3.0f)
                    horizontalLineTo(4.0f)
                    curveTo(2.9f, 3.0f, 2.0f, 3.9f, 2.0f, 5.0f)
                    verticalLineToRelative(14.0f)
                    curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
                    horizontalLineToRelative(8.0f)
                    verticalLineToRelative(-2.0f)
                    horizontalLineTo(4.0f)
                    verticalLineTo(5.0f)
                    close()
                }
            }.also { _logout = it }
        }

}
