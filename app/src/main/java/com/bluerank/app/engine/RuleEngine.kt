// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.engine

// Pure-function rule engine implementing SPEC §2.1 (single-rank model).
//
// For every (priority device × profile) pair, the desired policy is:
//
//   FORBIDDEN  iff this device is currently CONNECTED on the profile
//              AND some higher-ranked priority device is also currently
//              CONNECTED on the same profile.
//   ALLOWED    otherwise.
//
// In particular, a device that is NOT currently connected stays ALLOWED.
// We do not pre-emptively forbid devices that haven't tried to connect —
// that would prevent fall-back when the winner goes out of range, and
// would make the engine actively interfere with normal Android behaviour
// rather than just resolving in-flight conflicts.
//
// Devices NOT in the priority list are not represented in the output
// at all (SPEC §2.4: "we never touch policies for devices the user
// hasn't ranked"). The caller is responsible for never calling
// `setConnectionPolicy` on a device this engine didn't return.
//
// The engine is event-agnostic. The service maintains a
// BluetoothSnapshot reflecting the current state of all paired devices
// across both profiles; this engine then evaluates the snapshot every
// time it changes (after the 500ms debounce).
object RuleEngine {
    fun evaluate(
        snapshot: BluetoothSnapshot,
        priority: PriorityList,
    ): List<DesiredPolicy> {
        if (priority.orderedAddresses.isEmpty()) return emptyList()

        return Profile.entries.flatMap { profile ->
            evaluateProfile(snapshot, priority, profile)
        }
    }

    private fun evaluateProfile(
        snapshot: BluetoothSnapshot,
        priority: PriorityList,
        profile: Profile,
    ): List<DesiredPolicy> {
        // Find the lowest-index (highest-priority) priority device that is
        // currently CONNECTED on this profile. That is the winner.
        val winnerRank: Int? =
            priority.orderedAddresses.indexOfFirst { addr ->
                snapshot.device(addr)?.isConnected(profile) == true
            }.takeIf { it >= 0 }

        return priority.orderedAddresses.mapIndexed { rank, address ->
            val isConnected = snapshot.device(address)?.isConnected(profile) == true
            val target =
                when {
                    winnerRank == null -> PolicyTarget.ALLOWED
                    rank <= winnerRank -> PolicyTarget.ALLOWED
                    isConnected -> PolicyTarget.FORBIDDEN
                    // rank > winnerRank but not currently connected: leave
                    // ALLOWED so the device can fall back into the slot if
                    // the winner goes out of range.
                    else -> PolicyTarget.ALLOWED
                }
            DesiredPolicy(
                deviceAddress = address,
                profile = profile,
                target = target,
                rationale = buildRationale(address, rank, profile, winnerRank, isConnected, priority),
            )
        }
    }

    private fun buildRationale(
        address: String,
        rank: Int,
        profile: Profile,
        winnerRank: Int?,
        isConnected: Boolean,
        priority: PriorityList,
    ): String =
        when {
            winnerRank == null ->
                "$profile: no priority device connected; $address (rank $rank) allowed"
            rank == winnerRank ->
                "$profile: $address (rank $rank) is the highest-ranked connected device; allowed"
            rank < winnerRank -> {
                val winnerAddr = priority.orderedAddresses[winnerRank]
                "$profile: $address (rank $rank) outranks the current winner $winnerAddr " +
                    "(rank $winnerRank) but is not connected; allowed"
            }
            isConnected -> {
                val winnerAddr = priority.orderedAddresses[winnerRank]
                "$profile: $winnerAddr (rank $winnerRank) outranks connected $address " +
                    "(rank $rank); forbidden"
            }
            else ->
                "$profile: $address (rank $rank) is lower-ranked than the current winner " +
                    "but not connected; allowed (so it can fall back into the slot)"
        }
}
