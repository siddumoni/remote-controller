package com.siddu.remote.ir.protocol

import com.siddu.remote.ir.profiles.SharpProfiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IrCodeSerializerTest {

    @Test
    fun `serialized form is compact and stable`() {
        assertEquals("NECX:007F:5A", IrCodeSerializer.serialize(NecCode(0x007F, 0x5A, extended = true)))
        assertEquals("NEC:04:08", IrCodeSerializer.serialize(NecCode(0x04, 0x08, extended = false)))
        assertEquals("SHARP:01:16", IrCodeSerializer.serialize(SharpCode(1, 22)))
    }

    @Test
    fun `every built-in code survives a round trip`() {
        for (profile in SharpProfiles.all) {
            for ((command, code) in profile.codes) {
                assertEquals(
                    "${profile.id}/$command",
                    code,
                    IrCodeSerializer.deserialize(IrCodeSerializer.serialize(code)),
                )
            }
        }
    }

    @Test
    fun `malformed or out of range input deserializes to null`() {
        assertNull(IrCodeSerializer.deserialize(null))
        assertNull(IrCodeSerializer.deserialize(""))
        assertNull(IrCodeSerializer.deserialize("NEC:1"))
        assertNull(IrCodeSerializer.deserialize("FOO:00:00"))
        assertNull(IrCodeSerializer.deserialize("NEC:100:00"))
        assertNull(IrCodeSerializer.deserialize("SHARP:20:00"))
        assertNull(IrCodeSerializer.deserialize("NEC:00:100"))
        assertNull(IrCodeSerializer.deserialize("NEC:zz:00"))
        assertNull(IrCodeSerializer.deserialize("NEC:00:00:00"))
    }
}
