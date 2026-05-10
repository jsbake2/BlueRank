// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.bluerank.app.R
import com.bluerank.app.data.db.EventLogEntry
import com.bluerank.app.ui.theme.BlueRankTheme
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val enabled by viewModel.serviceEnabled.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    HomeScreenContent(
        enabled = enabled,
        events = events,
        onSetEnabled = viewModel::setServiceEnabled,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreenContent(
    enabled: Boolean,
    events: List<EventLogEntry>,
    onSetEnabled: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val permissionDeniedMessage = stringResource(R.string.home_permission_denied)

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions(),
        ) { results ->
            // POST_NOTIFICATIONS denial just means the persistent notification
            // is hidden; the service still runs. Bluetooth denial means the
            // receiver gets no broadcasts. We require at least one grant before
            // flipping the toggle on so the user sees the snackbar instead of
            // an inert "on" state.
            val anyGranted = results.values.any { it }
            if (anyGranted) {
                onSetEnabled(true)
            } else {
                coroutineScope.launch { snackbarHostState.showSnackbar(permissionDeniedMessage) }
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding),
        ) {
            MasterSwitchRow(
                enabled = enabled,
                onToggle = { newValue ->
                    if (newValue) {
                        val needed = requiredRuntimePermissions()
                        val missing =
                            needed.filter { perm ->
                                ContextCompat.checkSelfPermission(context, perm) !=
                                    PackageManager.PERMISSION_GRANTED
                            }
                        if (missing.isEmpty()) {
                            onSetEnabled(true)
                        } else {
                            permissionLauncher.launch(missing.toTypedArray())
                        }
                    } else {
                        onSetEnabled(false)
                    }
                },
            )
            HorizontalDivider()
            EventLogHeader()
            HorizontalDivider()
            EventLogList(events)
        }
    }
}

@Composable
private fun MasterSwitchRow(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val supporting =
        stringResource(
            if (enabled) {
                R.string.home_master_switch_supporting_on
            } else {
                R.string.home_master_switch_supporting_off
            },
        )
    ListItem(
        headlineContent = { Text(stringResource(R.string.home_master_switch_label)) },
        supportingContent = { Text(supporting) },
        trailingContent = {
            Switch(checked = enabled, onCheckedChange = onToggle)
        },
    )
}

@Composable
private fun EventLogHeader() {
    Text(
        text = stringResource(R.string.home_event_log_header),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun EventLogList(events: List<EventLogEntry>) {
    if (events.isEmpty()) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.home_event_log_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(events, key = { it.id }) { entry ->
            EventRow(entry)
        }
    }
}

@Composable
private fun EventRow(entry: EventLogEntry) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = formatTimestamp(entry.timestampMs),
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = entry.eventType,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            val device = entry.deviceName ?: entry.deviceAddress
            if (device != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = device,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            entry.details?.let {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private val timestampFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm:ss")

private fun formatTimestamp(millis: Long): String =
    timestampFormatter.format(
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()),
    )

private fun requiredRuntimePermissions(): List<String> =
    buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(Manifest.permission.BLUETOOTH_CONNECT)
            add(Manifest.permission.BLUETOOTH_SCAN)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

@Preview(showBackground = true, name = "Empty event log")
@Composable
private fun HomeScreenEmptyPreview() {
    BlueRankTheme(dynamicColor = false) {
        HomeScreenContent(
            enabled = false,
            events = emptyList(),
            onSetEnabled = {},
        )
    }
}

@Preview(showBackground = true, name = "Active with events")
@Composable
private fun HomeScreenActivePreview() {
    BlueRankTheme(dynamicColor = false) {
        HomeScreenContent(
            enabled = true,
            events =
                listOf(
                    EventLogEntry(
                        id = 3,
                        timestampMs = 1_715_295_131_000L,
                        eventType = "A2DP_STATE",
                        deviceAddress = "04:11:E1:33:AA:BB",
                        deviceName = "Pixel Buds Pro 2",
                        details = "DISCONNECTED -> CONNECTED",
                    ),
                    EventLogEntry(
                        id = 2,
                        timestampMs = 1_715_295_125_000L,
                        eventType = "ACL_CONNECTED",
                        deviceAddress = "04:11:E1:33:AA:BB",
                        deviceName = "Pixel Buds Pro 2",
                        details = null,
                    ),
                    EventLogEntry(
                        id = 1,
                        timestampMs = 1_715_294_900_000L,
                        eventType = "ACL_DISCONNECTED",
                        deviceAddress = "FC:58:FA:11:22:33",
                        deviceName = "Mazda CX-5",
                        details = null,
                    ),
                ),
            onSetEnabled = {},
        )
    }
}
