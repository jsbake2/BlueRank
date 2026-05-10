// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.service

import com.bluerank.app.engine.DesiredPolicy
import com.bluerank.app.engine.PolicyTarget
import com.bluerank.app.engine.Profile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComputeChangesTest {
    private fun policy(
        address: String,
        profile: Profile,
        target: PolicyTarget,
    ): DesiredPolicy = DesiredPolicy(address, profile, target, rationale = "test")

    @Test
    fun `first evaluation with all-ALLOWED emits nothing`() {
        val current =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.ALLOWED),
            )

        // Empty `previous` represents the first evaluation. ALLOWED is the
        // BT subsystem default, so emitting POLICY_APPLIED for it on the
        // first run would be misleading noise.
        assertTrue(computeChanges(previous = emptyList(), current = current).isEmpty())
    }

    @Test
    fun `first evaluation with FORBIDDEN entries emits only those`() {
        val current =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.FORBIDDEN),
                policy("CC", Profile.A2DP, PolicyTarget.FORBIDDEN),
            )

        val out = computeChanges(previous = emptyList(), current = current)

        assertEquals(2, out.size)
        assertTrue(out.all { it.target == PolicyTarget.FORBIDDEN })
    }

    @Test
    fun `subsequent eval with no change emits nothing`() {
        val list =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.FORBIDDEN),
            )

        assertTrue(computeChanges(previous = list, current = list).isEmpty())
    }

    @Test
    fun `subsequent eval emits both ALLOWED-to-FORBIDDEN and FORBIDDEN-to-ALLOWED transitions`() {
        val before =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.FORBIDDEN),
            )
        val after =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.FORBIDDEN),
                policy("BB", Profile.A2DP, PolicyTarget.ALLOWED),
            )

        val out = computeChanges(before, after)

        assertEquals(2, out.size)
        assertEquals(PolicyTarget.FORBIDDEN, out.first { it.deviceAddress == "AA" }.target)
        assertEquals(PolicyTarget.ALLOWED, out.first { it.deviceAddress == "BB" }.target)
    }

    @Test
    fun `device added to priority list mid-flight is treated as first-sight`() {
        val before = listOf(policy("AA", Profile.A2DP, PolicyTarget.ALLOWED))
        // BB just appeared in the priority list. ALLOWED on first sight is
        // not surfaced (it's the BT default).
        val after =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.ALLOWED),
            )

        assertTrue(computeChanges(before, after).isEmpty())
    }

    @Test
    fun `device with FORBIDDEN on first sight is emitted`() {
        val before = listOf(policy("AA", Profile.A2DP, PolicyTarget.ALLOWED))
        val after =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("BB", Profile.A2DP, PolicyTarget.FORBIDDEN),
            )

        val out = computeChanges(before, after)

        assertEquals(1, out.size)
        assertEquals("BB", out.single().deviceAddress)
    }

    @Test
    fun `cross-profile changes are tracked independently per profile`() {
        val before =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.ALLOWED),
                policy("AA", Profile.HEADSET, PolicyTarget.ALLOWED),
            )
        val after =
            listOf(
                policy("AA", Profile.A2DP, PolicyTarget.FORBIDDEN),
                policy("AA", Profile.HEADSET, PolicyTarget.ALLOWED),
            )

        val out = computeChanges(before, after)

        assertEquals(1, out.size)
        assertEquals(Profile.A2DP, out.single().profile)
    }
}
