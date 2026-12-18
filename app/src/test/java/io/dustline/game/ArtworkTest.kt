package io.dustline.game

import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.DataInputStream

class ArtworkTest {
    @Test fun fleetHasCompleteMeshRecords() {
        val data = ByteBuffer.wrap(File("src/main/assets/fleet.bin").readBytes())
            .order(ByteOrder.LITTLE_ENDIAN)
        val parts = listOf("Axle", "Rover", "Barrel", "Pods", "Tanker", "Raider", "Mantlet",
            "Drone", "Tracks", "Infantry", "Boot", "Carrier", "Scout")
        for (part in parts) {
            val bytes = data.int
            assertTrue(part, bytes in 60..data.remaining() && bytes % 60 == 0)
            repeat(bytes / 20) {
                repeat(3) { assertTrue(part, data.float in -5f..5f) }
                repeat(3) { data.get() }
                assertTrue(part, data.get().toInt() in 0..127)
                repeat(3) { data.get() }
                assertTrue(part, data.get().toInt() in 0..5)
            }
        }
        assertEquals(0, data.remaining())
    }

    @Test fun sceneryIsSquareRgbaPng() {
        val file = File("src/main/res/drawable-nodpi/wilderness.png")
        DataInputStream(file.inputStream().buffered()).use { input ->
            assertEquals(0x89504e47.toInt(), input.readInt())
            assertEquals(0x0d0a1a0a, input.readInt())
            assertEquals(13, input.readInt())
            assertEquals(0x49484452, input.readInt()) // IHDR
            val width = input.readInt()
            assertTrue(width >= 1024)
            assertEquals(width, input.readInt())
            assertEquals(8, input.readUnsignedByte())
            assertEquals(6, input.readUnsignedByte()) // Truecolor with alpha
        }
    }
}
