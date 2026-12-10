/*
 * Copyright (C) 2026 The Lunaris Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.libremobileos.freeform.server.ui

import android.content.Context
import android.content.SharedPreferences
import kotlin.math.roundToInt

/** Stores the last user-selected freeform size for each app and Android user. */
internal object FreeformWindowSizeStore {
    private const val PREFS_NAME = "lmo_freeform_window_sizes"

    data class Size(val width: Int, val height: Int)

    private fun preferences(context: Context): SharedPreferences =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun key(packageName: String, userId: Int): String = "user_${userId}_$packageName"

    fun load(context: Context, packageName: String, userId: Int, densityDpi: Int): Size? {
        if (userId < 0 || densityDpi <= 0) return null

        return runCatching {
            val prefs = preferences(context)
            val key = key(packageName, userId)
            val widthDp = prefs.getInt("${key}_width_dp", 0)
            val heightDp = prefs.getInt("${key}_height_dp", 0)
            if (widthDp <= 0 || heightDp <= 0) return null

            Size(
                (widthDp * densityDpi / 160f).roundToInt(),
                (heightDp * densityDpi / 160f).roundToInt()
            )
        }.getOrNull()
    }

    fun save(
        context: Context,
        packageName: String,
        userId: Int,
        width: Int,
        height: Int,
        densityDpi: Int
    ) {
        if (userId < 0 || width <= 0 || height <= 0 || densityDpi <= 0) return

        runCatching {
            val key = key(packageName, userId)
            preferences(context).edit()
                .putInt("${key}_width_dp", (width * 160f / densityDpi).roundToInt())
                .putInt("${key}_height_dp", (height * 160f / densityDpi).roundToInt())
                .apply()
        }
    }
}
