// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors =
    lightColorScheme(
        primary = BrandLightPrimary,
        onPrimary = BrandLightOnPrimary,
        primaryContainer = BrandLightPrimaryContainer,
        onPrimaryContainer = BrandLightOnPrimaryContainer,
        secondary = BrandLightSecondary,
        onSecondary = BrandLightOnSecondary,
        secondaryContainer = BrandLightSecondaryContainer,
        onSecondaryContainer = BrandLightOnSecondaryContainer,
        background = BrandLightBackground,
        onBackground = BrandLightOnBackground,
        surface = BrandLightSurface,
        onSurface = BrandLightOnSurface,
        surfaceVariant = BrandLightSurfaceVariant,
        onSurfaceVariant = BrandLightOnSurfaceVariant,
        outline = BrandLightOutline,
    )

private val DarkColors =
    darkColorScheme(
        primary = BrandDarkPrimary,
        onPrimary = BrandDarkOnPrimary,
        primaryContainer = BrandDarkPrimaryContainer,
        onPrimaryContainer = BrandDarkOnPrimaryContainer,
        secondary = BrandDarkSecondary,
        onSecondary = BrandDarkOnSecondary,
        secondaryContainer = BrandDarkSecondaryContainer,
        onSecondaryContainer = BrandDarkOnSecondaryContainer,
        background = BrandDarkBackground,
        onBackground = BrandDarkOnBackground,
        surface = BrandDarkSurface,
        onSurface = BrandDarkOnSurface,
        surfaceVariant = BrandDarkSurfaceVariant,
        onSurfaceVariant = BrandDarkOnSurfaceVariant,
        outline = BrandDarkOutline,
    )

@Composable
fun BlueRankTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Material You wallpaper-tinted palette on devices that support it.
    // Falls back to the brand-derived static palette below API 31.
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> DarkColors
            else -> LightColors
        }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BlueRankTypography,
        content = content,
    )
}
