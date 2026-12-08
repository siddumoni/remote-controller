package com.siddu.remote.fire

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FireEndpointTest {

    @Test
    fun `plain IPv4 uses the default ADB port`() {
        assertEquals(FireEndpoint("192.168.1.20", 5555), FireEndpoint.parse("192.168.1.20"))
        assertEquals(FireEndpoint("192.168.1.20", 5555), FireEndpoint.parse("  192.168.1.20  "))
    }

    @Test
    fun `explicit port and hostnames are accepted`() {
        assertEquals(FireEndpoint("10.0.0.5", 5556), FireEndpoint.parse("10.0.0.5:5556"))
        assertEquals(FireEndpoint("firestick.local", 5555), FireEndpoint.parse("firestick.local"))
    }

    @Test
    fun `invalid input is rejected`() {
        assertNull(FireEndpoint.parse(null))
        assertNull(FireEndpoint.parse(""))
        assertNull(FireEndpoint.parse("   "))
        assertNull(FireEndpoint.parse("192.168.1"))
        assertNull(FireEndpoint.parse("192.168.1.256"))
        assertNull(FireEndpoint.parse("192.168.1.20:"))
        assertNull(FireEndpoint.parse("192.168.1.20:0"))
        assertNull(FireEndpoint.parse("192.168.1.20:99999"))
        assertNull(FireEndpoint.parse("192.168.1.20:abc"))
        assertNull(FireEndpoint.parse("bad host"))
        assertNull(FireEndpoint.parse("host;reboot"))
        assertNull(FireEndpoint.parse("-bad"))
    }

    @Test
    fun `toString hides the default port and round trips`() {
        assertEquals("192.168.1.20", FireEndpoint("192.168.1.20").toString())
        assertEquals("192.168.1.20:5556", FireEndpoint("192.168.1.20", 5556).toString())
        val parsed = FireEndpoint.parse("192.168.1.20:5556")
        assertEquals(parsed, FireEndpoint.parse(parsed.toString()))
    }
}
