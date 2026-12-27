package com.lithub.android.core.model

internal fun Any?.toYamlScalarString(): String? =
    when (this) {
        is String -> this
        is Number -> toString()
        is Boolean -> toString()
        else -> null
    }
