/*
 * Copyright (C) 2026 The Lunaris Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.libremobileos.freeform.server.ui

import android.content.Context
import android.os.Binder
import android.provider.Settings
import android.util.Slog
import kotlin.math.roundToInt
import java.security.MessageDigest

/** Stores the last user-selected freeform size for each app and Android user. */
internal object FreeformWindowSizeStore {
    private const val TAG = "LMOFreeform/WindowSizeStore"
    private const val SETTING_PREFIX = "lmo_freeform_window_size_"

    data class Size(val width: Int, val height: Int)

    private fun settingName(packageName: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(packageName.toByteArray(Charsets.UTF_8))
        val suffix = digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return SETTING_PREFIX + suffix
    }

    private fun isPortrait(rotation: Int): Boolean =
        rotation == 0 || rotation == 2

    fun load(
        context: Context,
        packageName: String,
        userId: Int,
        densityDpi: Int,
        currentRotation: Int
    ): Size? {
        if (userId < 0 || densityDpi <= 0) return null

        val identity = Binder.clearCallingIdentity()
        return try {
            val stored = Settings.Secure.getStringForUser(
                context.contentResolver,
                settingName(packageName),
                userId
            ) ?: return null
            val values = stored.split(',')
            if (values.size != 3) {
                Slog.w(TAG, "Ignoring malformed saved size for $packageName")
                return null
            }

            val widthDp = values[0].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val heightDp = values[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
            val savedRotation = values[2].toIntOrNull() ?: return null
            val width = (widthDp * densityDpi / 160f).roundToInt()
            val height = (heightDp * densityDpi / 160f).roundToInt()
            val size = if (isPortrait(savedRotation) == isPortrait(currentRotation)) {
                Size(width, height)
            } else {
                Size(height, width)
            }
            Slog.i(TAG, "Restored $packageName size ${size.width}x${size.height} for user $userId")
            size
        } catch (e: Exception) {
            Slog.e(TAG, "Could not restore freeform size for $packageName, user $userId", e)
            null
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
    }

    fun save(
        context: Context,
        packageName: String,
        userId: Int,
        width: Int,
        height: Int,
        densityDpi: Int,
        rotation: Int
    ) {
        if (userId < 0 || width <= 0 || height <= 0 || densityDpi <= 0) return

        val widthDp = (width * 160f / densityDpi).roundToInt()
        val heightDp = (height * 160f / densityDpi).roundToInt()
        val identity = Binder.clearCallingIdentity()
        try {
            val saved = Settings.Secure.putStringForUser(
                context.contentResolver,
                settingName(packageName),
                "$widthDp,$heightDp,$rotation",
                userId
            )
            if (saved) {
                Slog.i(TAG, "Saved $packageName size ${width}x$height for user $userId")
            } else {
                Slog.w(TAG, "Settings provider rejected size for $packageName, user $userId")
            }
        } catch (e: Exception) {
            Slog.e(TAG, "Could not save freeform size for $packageName, user $userId", e)
        } finally {
            Binder.restoreCallingIdentity(identity)
        }
    }
}
