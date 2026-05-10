// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.service

import android.util.Log
import com.bluerank.app.bluetooth.ProfileEnforcer
import com.bluerank.app.data.prefs.PriorityListRepository
import com.bluerank.app.engine.BluetoothSnapshot
import com.bluerank.app.engine.DesiredPolicy
import com.bluerank.app.engine.PolicyTarget
import com.bluerank.app.engine.PriorityList
import com.bluerank.app.engine.RuleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

// Owns the snapshot → debounce → engine → diff → enforce pipeline.
// Extracted from PriorityEnforcerService so the service stays focused
// on Android lifecycle concerns and so the apply step is swappable
// (in tests, in dry-run modes, etc.).
//
// The actual `setConnectionPolicy` calls + POLICY_APPLIED /
// POLICY_FAILED logging live in ProfileEnforcer; this class only
// orchestrates the flow.
class EnginePipeline(
    private val priorityListRepository: PriorityListRepository,
    private val profileEnforcer: ProfileEnforcer,
    private val scope: CoroutineScope,
) {
    private var lastDesired: List<DesiredPolicy> = emptyList()

    @OptIn(FlowPreview::class)
    fun start(snapshotFlow: StateFlow<BluetoothSnapshot>) {
        scope.launch {
            snapshotFlow
                .debounce(EVALUATION_DEBOUNCE_MS)
                .combine(priorityListRepository.priority) { snap, addrs ->
                    snap to PriorityList(addrs)
                }
                .collect { (snap, priority) -> evaluateAndApply(snap, priority) }
        }
    }

    private suspend fun evaluateAndApply(
        snapshot: BluetoothSnapshot,
        priority: PriorityList,
    ) {
        val desired = RuleEngine.evaluate(snapshot, priority)
        val changes = computeChanges(lastDesired, desired)
        lastDesired = desired
        if (changes.isEmpty()) return

        Log.i(
            TAG,
            "Engine produced ${changes.size} change(s): " +
                changes.joinToString { "${it.deviceAddress}/${it.profile}=${it.target}" },
        )
        changes.forEach { policy -> profileEnforcer.apply(policy) }
    }

    private companion object {
        const val TAG = "BlueRank/Engine"

        // SPEC §2.3: trailing-edge debounce so overlapping ACL/profile
        // events from a multi-device handshake settle before the engine
        // fires. 500 ms is the SPEC-mandated value.
        const val EVALUATION_DEBOUNCE_MS = 500L
    }
}

// On the very first evaluation (`previous` is empty) we only emit
// FORBIDDEN entries — POLICY_APPLIED rows logging "ALLOWED" against the
// BT subsystem's already-default state would be misleading noise. On
// subsequent evaluations we emit any (deviceAddress, profile) whose
// target changed.
internal fun computeChanges(
    previous: List<DesiredPolicy>,
    current: List<DesiredPolicy>,
): List<DesiredPolicy> {
    val previousByKey = previous.associateBy { it.deviceAddress to it.profile }
    return current.filter { c ->
        val p = previousByKey[c.deviceAddress to c.profile]
        when {
            p == null -> c.target == PolicyTarget.FORBIDDEN
            else -> p.target != c.target
        }
    }
}
