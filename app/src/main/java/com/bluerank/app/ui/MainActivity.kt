// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.bluerank.app.ui.theme.BlueRankTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            BlueRankTheme {
                HomeScreen()
            }
        }
    }
}
