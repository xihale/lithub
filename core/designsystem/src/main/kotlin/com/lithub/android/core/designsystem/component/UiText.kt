package com.lithub.android.core.designsystem.component

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource

/**
 * Locale-aware UI text representation that ViewModels and coordinators can hold safely
 * without capturing an Android [Context].
 *
 * Resolve via [asString] in Compose UI or [resolve] inside a `LaunchedEffect` / non-composable
 * callback with `LocalContext.current` so live language changes re-evaluate copy cleanly.
 */
@Immutable
sealed interface UiText {
    @Immutable
    data class DynamicString(
        val value: String,
    ) : UiText

    @Immutable
    data class StringResource(
        @param:StringRes val resId: Int,
        val args: List<Any>,
    ) : UiText {
        constructor(
            @StringRes resId: Int,
            vararg args: Any,
        ) : this(resId, args.toList())
    }

    @Immutable
    data class PluralResource(
        @param:PluralsRes val resId: Int,
        val count: Int,
        val args: List<Any>,
    ) : UiText {
        constructor(
            @PluralsRes resId: Int,
            count: Int,
            vararg args: Any,
        ) : this(resId, count, if (args.isEmpty()) listOf(count) else args.toList())
    }

    @Suppress("SpreadOperator")
    @Composable
    fun asString(): String =
        when (this) {
            is DynamicString -> value
            is StringResource ->
                if (args.isEmpty()) {
                    stringResource(resId)
                } else {
                    val resolvedArgs = args.map { arg -> if (arg is UiText) arg.asString() else arg }
                    stringResource(resId, *resolvedArgs.toTypedArray())
                }
            is PluralResource ->
                if (args.isEmpty()) {
                    pluralStringResource(resId, count)
                } else {
                    val resolvedArgs = args.map { arg -> if (arg is UiText) arg.asString() else arg }
                    pluralStringResource(resId, count, *resolvedArgs.toTypedArray())
                }
        }

    @Suppress("SpreadOperator")
    fun resolve(context: Context): String =
        when (this) {
            is DynamicString -> value
            is StringResource ->
                if (args.isEmpty()) {
                    context.getString(resId)
                } else {
                    val resolvedArgs = args.map { arg -> if (arg is UiText) arg.resolve(context) else arg }
                    context.getString(resId, *resolvedArgs.toTypedArray())
                }
            is PluralResource ->
                if (args.isEmpty()) {
                    context.resources.getQuantityString(resId, count)
                } else {
                    val resolvedArgs = args.map { arg -> if (arg is UiText) arg.resolve(context) else arg }
                    context.resources.getQuantityString(resId, count, *resolvedArgs.toTypedArray())
                }
        }
}
