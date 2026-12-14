package cz.linka.lightdeck.dmx

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Sends one DMX universe as Art-Net ArtDmx packets (UDP port 6454).
 */
class ArtNetSender {
    private var socket: DatagramSocket? = null
    private var sequence = 1
    private var cachedIp: String? = null
    private var cachedAddress: InetAddress? = null
    private val packet = ByteArray(HEADER_SIZE + 512)

    init {
        val id = "Art-Net".toByteArray(Charsets.US_ASCII)
        System.arraycopy(id, 0, packet, 0, id.size)
        packet[7] = 0
        packet[8] = 0x00          // OpCode ArtDmx 0x5000, little endian
        packet[9] = 0x50
        packet[10] = 0            // Protocol version 14
        packet[11] = 14
        packet[13] = 0            // Physical
        packet[16] = 0x02         // Length 512, big endian
        packet[17] = 0x00
    }

    fun send(ip: String, universe: Int, dmx: ByteArray): Boolean {
        return try {
            val s = socket ?: DatagramSocket().also {
                it.broadcast = true
                socket = it
            }
            if (ip != cachedIp || cachedAddress == null) {
                cachedAddress = InetAddress.getByName(ip.trim())
                cachedIp = ip
            }
            packet[12] = sequence.toByte()
            sequence = if (sequence >= 255) 1 else sequence + 1
            packet[14] = (universe and 0xFF).toByte()
            packet[15] = ((universe shr 8) and 0x7F).toByte()
            System.arraycopy(dmx, 0, packet, HEADER_SIZE, 512)
            s.send(DatagramPacket(packet, packet.size, cachedAddress, PORT))
            true
        } catch (e: Exception) {
            cachedAddress = null
            false
        }
    }

    fun close() {
        socket?.close()
        socket = null
    }

    companion object {
        const val PORT = 6454
        const val HEADER_SIZE = 18
    }
}
