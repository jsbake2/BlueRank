// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {
    // --- Test fixtures ---

    private companion object {
        const val HEADSET_ADDR = "AA:AA:AA:AA:AA:AA"
        const val CAR_ADDR = "BB:BB:BB:BB:BB:BB"
        const val EARBUDS_ADDR = "CC:CC:CC:CC:CC:CC"
        const val UNRANKED_ADDR = "DD:DD:DD:DD:DD:DD"
    }

    private fun priority(vararg addresses: String): PriorityList = PriorityList(addresses.toList())

    private fun snapshot(vararg devices: DeviceState): BluetoothSnapshot = BluetoothSnapshot(devices.toList())

    private fun device(
        address: String,
        vararg profiles: Pair<Profile, ConnectionState>,
    ): DeviceState = DeviceState(address, profiles.toMap())

    private fun connectedOn(profile: Profile): Pair<Profile, ConnectionState> = profile to ConnectionState.CONNECTED

    private fun connectingOn(profile: Profile): Pair<Profile, ConnectionState> = profile to ConnectionState.CONNECTING

    private fun List<DesiredPolicy>.targetFor(
        address: String,
        profile: Profile,
    ): PolicyTarget? = firstOrNull { it.deviceAddress == address && it.profile == profile }?.target

    // --- Tests ---

    @Test
    fun `empty priority list returns no actions even when devices are connected`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(HEADSET_ADDR, connectedOn(Profile.A2DP))),
                priority(),
            )

        assertTrue(actions.isEmpty())
    }

    @Test
    fun `single priority device with no connections is allowed on both profiles`() {
        val actions = RuleEngine.evaluate(snapshot(), priority(HEADSET_ADDR))

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.HEADSET))
    }

    @Test
    fun `single priority device connected on A2DP is allowed on both profiles`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(HEADSET_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR),
            )

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.HEADSET))
    }

    @Test
    fun `two devices both connected on A2DP — higher-priority wins lower is forbidden`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(CAR_ADDR, Profile.A2DP))
    }

    @Test
    fun `two devices only lower-priority connected on A2DP — lower is allowed`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(CAR_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // Headset (rank 0) is not connected, so car (rank 1) is the winner
        // on A2DP and should be allowed.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
    }

    @Test
    fun `two devices on different profiles — each wins its own profile`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.HEADSET)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // A2DP: headset is connected (rank 0), car is not — car (rank 1) is
        // not the winner because it isn't connected on A2DP at all, so the
        // winner is headset; car is allowed (no higher-ranked connected
        // device beating it on A2DP that car would be losing to: in fact
        // car isn't even relevant on A2DP since it's not connected).
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))

        // HEADSET: only car is connected, so car (rank 1) is the winner.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.HEADSET))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.HEADSET))
    }

    @Test
    fun `three devices all connected on A2DP — winner allowed two lower forbidden`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                    device(EARBUDS_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(EARBUDS_ADDR, Profile.A2DP))
    }

    @Test
    fun `three devices only middle connected on A2DP — middle wins all allowed`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(CAR_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        // EARBUDS is lower-ranked than the winner (CAR) but isn't currently
        // connected on A2DP, so we don't pre-emptively forbid it — leave it
        // ALLOWED so it can fall in if CAR drops.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(EARBUDS_ADDR, Profile.A2DP))
    }

    @Test
    fun `three devices winner connected and lower-ranked also connected — only connected lower forbidden`() {
        // HEADSET (winner) and EARBUDS both connected; CAR is paired-but-disconnected.
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(EARBUDS_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        // HEADSET wins. CAR isn't on the air, stays ALLOWED. EARBUDS is on
        // the air AND lower-ranked than the connected winner → FORBIDDEN.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(EARBUDS_ADDR, Profile.A2DP))
    }

    @Test
    fun `three devices only lowest-rank connected on A2DP — all allowed`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(EARBUDS_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(EARBUDS_ADDR, Profile.A2DP))
    }

    @Test
    fun `non-priority device is ignored entirely`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(UNRANKED_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR),
            )

        // Per SPEC §2.4, we never emit an action for a device we don't manage.
        assertNull(actions.targetFor(UNRANKED_ADDR, Profile.A2DP))
        assertNull(actions.targetFor(UNRANKED_ADDR, Profile.HEADSET))
    }

    @Test
    fun `CONNECTING state does not count as CONNECTED for winner-selection`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectingOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // Headset is mid-connect, not connected. Car wins on A2DP.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
    }

    @Test
    fun `disconnect of winner releases lower-ranked from FORBIDDEN`() {
        val before =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )
        // Sanity: car is forbidden while headset is connected.
        assertEquals(PolicyTarget.FORBIDDEN, before.targetFor(CAR_ADDR, Profile.A2DP))

        // Headset disconnects; snapshot now only has car.
        val after =
            RuleEngine.evaluate(
                snapshot(device(CAR_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR),
            )
        assertEquals(PolicyTarget.ALLOWED, after.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, after.targetFor(CAR_ADDR, Profile.A2DP))
    }

    @Test
    fun `device absent from snapshot is treated as disconnected`() {
        // Priority list has both devices, but only one shows up in the snapshot.
        val actions =
            RuleEngine.evaluate(
                snapshot(device(CAR_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // Headset isn't connected, so it doesn't displace car; car wins on A2DP.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
    }

    @Test
    fun `empty snapshot with non-empty priority — every device allowed on every profile`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        // 3 devices × 2 profiles = 6 actions, all ALLOWED. This is the
        // "service shut down, restore everything" path.
        assertEquals(6, actions.size)
        assertTrue(actions.all { it.target == PolicyTarget.ALLOWED })
    }

    @Test
    fun `device with empty profileStates contributes no winner`() {
        // HEADSET intentionally has no profile state at all — it's not
        // connected anywhere.
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // Headset has no profile state — it's not connected anywhere.
        // Car wins A2DP, no winner on HEADSET.
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.HEADSET))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(CAR_ADDR, Profile.HEADSET))
    }

    @Test
    fun `winners differ across profiles when devices connect on only one each`() {
        // Headset is on A2DP only; car is on HEADSET only.
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.HEADSET)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        // No conflicts on either profile, so no FORBIDDENs.
        assertTrue(actions.none { it.target == PolicyTarget.FORBIDDEN })
    }

    @Test
    fun `forbidden action carries an informative rationale`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(HEADSET_ADDR, connectedOn(Profile.A2DP)),
                    device(CAR_ADDR, connectedOn(Profile.A2DP)),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        val car = actions.first { it.deviceAddress == CAR_ADDR && it.profile == Profile.A2DP }
        assertEquals(PolicyTarget.FORBIDDEN, car.target)
        assertTrue(
            "rationale should mention the winning device: ${car.rationale}",
            car.rationale.contains(HEADSET_ADDR),
        )
        assertTrue(
            "rationale should mention the forbidden device: ${car.rationale}",
            car.rationale.contains(CAR_ADDR),
        )
    }

    @Test
    fun `every priority device gets exactly one action per profile`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(device(CAR_ADDR, connectedOn(Profile.A2DP))),
                priority(HEADSET_ADDR, CAR_ADDR, EARBUDS_ADDR),
            )

        // 3 devices × 2 profiles = 6 actions exactly.
        assertEquals(6, actions.size)

        // Each (device, profile) appears exactly once.
        val seen = mutableSetOf<Pair<String, Profile>>()
        actions.forEach {
            val key = it.deviceAddress to it.profile
            assertTrue("duplicate (device, profile) entry: $key", seen.add(key))
        }
    }

    @Test
    fun `device connected on both profiles is the winner on both`() {
        val actions =
            RuleEngine.evaluate(
                snapshot(
                    device(
                        HEADSET_ADDR,
                        connectedOn(Profile.A2DP),
                        connectedOn(Profile.HEADSET),
                    ),
                    device(
                        CAR_ADDR,
                        connectedOn(Profile.A2DP),
                        connectedOn(Profile.HEADSET),
                    ),
                ),
                priority(HEADSET_ADDR, CAR_ADDR),
            )

        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.ALLOWED, actions.targetFor(HEADSET_ADDR, Profile.HEADSET))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(CAR_ADDR, Profile.A2DP))
        assertEquals(PolicyTarget.FORBIDDEN, actions.targetFor(CAR_ADDR, Profile.HEADSET))
    }
}
