// Copyright 2026 Jason Baker
// SPDX-License-Identifier: Apache-2.0

package com.bluerank.app.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Test

class PrioritySerializerTest {
    @Test
    fun `encode then decode round-trips an arbitrary list`() {
        val list = listOf("AA:AA:AA:AA:AA:AA", "BB:BB:BB:BB:BB:BB", "CC:CC:CC:CC:CC:CC")

        val encoded = PrioritySerializer.encode(list)
        val decoded = PrioritySerializer.decode(encoded)

        assertEquals(list, decoded)
    }

    @Test
    fun `decode of null returns empty list`() {
        assertEquals(emptyList<String>(), PrioritySerializer.decode(null))
    }

    @Test
    fun `decode of empty string returns empty list`() {
        assertEquals(emptyList<String>(), PrioritySerializer.decode(""))
    }

    @Test
    fun `encode of empty list returns empty string`() {
        assertEquals("", PrioritySerializer.encode(emptyList()))
    }

    @Test
    fun `encode of single-element list contains no separator`() {
        assertEquals("AA:AA:AA:AA:AA:AA", PrioritySerializer.encode(listOf("AA:AA:AA:AA:AA:AA")))
    }

    @Test
    fun `decode strips empty entries from accidental double-pipes`() {
        // "AA||BB" can happen if a future caller forgets to filter empties
        // before encoding. The decoder defensively drops them.
        val decoded = PrioritySerializer.decode("AA:AA:AA:AA:AA:AA||BB:BB:BB:BB:BB:BB")

        assertEquals(listOf("AA:AA:AA:AA:AA:AA", "BB:BB:BB:BB:BB:BB"), decoded)
    }

    @Test
    fun `decode strips leading and trailing pipes`() {
        val decoded = PrioritySerializer.decode("|AA:AA:AA:AA:AA:AA|BB:BB:BB:BB:BB:BB|")

        assertEquals(listOf("AA:AA:AA:AA:AA:AA", "BB:BB:BB:BB:BB:BB"), decoded)
    }

    @Test
    fun `decode preserves order across encodings`() {
        val list = listOf("AA:AA:AA:AA:AA:AA", "BB:BB:BB:BB:BB:BB", "CC:CC:CC:CC:CC:CC")

        // Two trips through the encoder shouldn't reorder anything.
        val twiceTransformed =
            PrioritySerializer.decode(
                PrioritySerializer.encode(PrioritySerializer.decode(PrioritySerializer.encode(list))),
            )

        assertEquals(list, twiceTransformed)
    }
}
