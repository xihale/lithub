package com.lithub.android.core.designsystem.component

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver

/**
 * Reusable [Saver] for plain `List<String>` state persisted via `rememberSaveable`.
 */
val StringListSaver: Saver<List<String>, Any> =
    listSaver(
        save = { it.toList() },
        restore = { it.toList() },
    )

/**
 * Reusable [Saver] for plain `Map<String, String>` state persisted via `rememberSaveable`.
 */
val StringMapSaver: Saver<Map<String, String>, Any> =
    listSaver(
        save = { map ->
            buildList(map.size * 2) {
                map.forEach { (key, value) ->
                    add(key)
                    add(value)
                }
            }
        },
        restore = { saved ->
            buildMap(saved.size / 2) {
                var index = 0
                while (index + 1 < saved.size) {
                    put(saved[index], saved[index + 1])
                    index += 2
                }
            }
        },
    )
