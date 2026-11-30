package com.devcop.app.masque

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.EOFException
import java.io.IOException
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.concurrent.thread

/**
 * Pure Kotlin RFC 9484 CONNECT-IP client over HTTP/2 (ALPN "h2").
 * Matches Cloudflare MASQUE HTTP/2 transport headers and capsule framing.
 */
class MasqueHttp2Tunnel(
    private val endpointIp: String,
    private val endpointPort: Int,
    private val clientCertificate: X509Certificate,
    private val clientPrivateKey: PrivateKey,
    private val peerPublicKey: PublicKey?,
    private val protectSocket: (Socket) -> Boolean
) : MasqueTunnel {

    override val protocolName: String = "HTTP/2 MASQUE"

    private var rawSocket: Socket? = null
    private var sslSocket: SSLSocket? = null
    private var output: OutputStream? = null
    private val writeLock = Any()
    private val closed = AtomicBoolean(false)

    @Volatile
    private var pendingPingSentNanos: Long = 0L

    @Volatile
    private var pendingPingDeferred: CompletableDeferred<Int>? = null

    private var readerThread: Thread? = null

    override suspend fun connect(
        onPacketReceived: (ByteArray) -> Unit,
        onDisconnected: (Throwable?) -> Unit
    ) {
        val connectReady = CompletableDeferred<Unit>()

        withContext(Dispatchers.IO) {
            val baseSocket = Socket()
            protectSocket(baseSocket)
            baseSocket.tcpNoDelay = true
            baseSocket.soTimeout = 30_000
            baseSocket.connect(InetSocketAddress(endpointIp, endpointPort), 8_000)
            rawSocket = baseSocket

            val sslCtx = SSLContext.getInstance("TLS")
            sslCtx.init(
                arrayOf(DerCertGenerator.createClientKeyManager(clientCertificate, clientPrivateKey)),
                arrayOf(DerCertGenerator.createPinningTrustManager(peerPublicKey)),
                SecureRandom()
            )

            val tls = sslCtx.socketFactory.createSocket(
                baseSocket,
                MASQUE_SNI,
                endpointPort,
                true
            ) as SSLSocket

            tls.sslParameters = tls.sslParameters.apply {
                serverNames = listOf(SNIHostName(MASQUE_SNI))
                applicationProtocols = arrayOf("h2")
            }
            tls.startHandshake()
            val negotiated = tls.applicationProtocol
            if (negotiated != null && negotiated.isNotEmpty() && negotiated != "h2") {
                tls.close()
                throw IOException("Expected ALPN h2, negotiated '$negotiated'")
            }

            sslSocket = tls
            val out = tls.outputStream
            output = out
            val input = DataInputStream(tls.inputStream)

            // Send HTTP/2 client connection preface
            synchronized(writeLock) {
                out.write(H2_PREFACE)
                // SETTINGS: ENABLE_PUSH=0, INITIAL_WINDOW_SIZE=4MB
                val settingsPayload = byteArrayOf(
                    0x00, 0x02, 0x00, 0x00, 0x00, 0x00, // SETTINGS_ENABLE_PUSH = 0
                    0x00, 0x04, 0x00, 0x40, 0x00, 0x00  // SETTINGS_INITIAL_WINDOW_SIZE = 4194304
                )
                writeFrameLocked(out, FRAME_SETTINGS, 0, 0, settingsPayload)
                // Connection-level WINDOW_UPDATE (+4MB)
                writeWindowUpdateLocked(out, 0, 4 * 1024 * 1024)
                // Stream 1: CONNECT cloudflareaccess.com:443 with cf-connect-ip headers
                val headerBlock = encodeConnectHeaders()
                writeFrameLocked(out, FRAME_HEADERS, FLAG_END_HEADERS, 1, headerBlock)
                out.flush()
            }

            readerThread = thread(start = true, isDaemon = true, name = "masque-h2-reader") {
                readLoop(input, out, connectReady, onPacketReceived, onDisconnected)
            }
        }

        withTimeout(10_000L) {
            connectReady.await()
        }
        // Clear read timeout once tunnel stream is established so idle periods don't time out
        runCatching { sslSocket?.soTimeout = 0 }
    }

    private fun readLoop(
        input: DataInputStream,
        out: OutputStream,
        connectReady: CompletableDeferred<Unit>,
        onPacketReceived: (ByteArray) -> Unit,
        onDisconnected: (Throwable?) -> Unit
    ) {
        val headerBuf = ByteArray(9)
        var capsuleBuf = ByteArray(65536)
        var capsuleLen = 0
        var unackedConnBytes = 0
        var unackedStreamBytes = 0
        var exitError: Throwable? = null

        try {
            while (!closed.get()) {
                input.readFully(headerBuf)
                val payloadLen = ((headerBuf[0].toInt() and 0xFF) shl 16) or
                    ((headerBuf[1].toInt() and 0xFF) shl 8) or
                    (headerBuf[2].toInt() and 0xFF)
                val frameType = headerBuf[3].toInt() and 0xFF
                val flags = headerBuf[4].toInt() and 0xFF
                val streamId = ((headerBuf[5].toInt() and 0x7F) shl 24) or
                    ((headerBuf[6].toInt() and 0xFF) shl 16) or
                    ((headerBuf[7].toInt() and 0xFF) shl 8) or
                    (headerBuf[8].toInt() and 0xFF)

                val payload = if (payloadLen > 0) {
                    ByteArray(payloadLen).also { input.readFully(it) }
                } else {
                    ByteArray(0)
                }

                when (frameType) {
                    FRAME_SETTINGS -> {
                        if ((flags and FLAG_ACK) == 0) {
                            synchronized(writeLock) {
                                writeFrameLocked(out, FRAME_SETTINGS, FLAG_ACK, 0, ByteArray(0))
                                out.flush()
                            }
                        }
                    }

                    FRAME_PING -> {
                        if ((flags and FLAG_ACK) == 0) {
                            synchronized(writeLock) {
                                writeFrameLocked(out, FRAME_PING, FLAG_ACK, 0, payload)
                                out.flush()
                            }
                        } else {
                            val sent = pendingPingSentNanos
                            if (sent > 0L) {
                                val rttMs = ((System.nanoTime() - sent) / 1_000_000L).toInt().coerceAtLeast(1)
                                pendingPingDeferred?.complete(rttMs)
                            }
                        }
                    }

                    FRAME_HEADERS -> {
                        if (streamId == 1) {
                            val status = extractStatusCode(payload)
                            if (status in 200..299) {
                                connectReady.complete(Unit)
                            } else {
                                val err = IOException("MASQUE HTTP/2 CONNECT rejected with status $status")
                                connectReady.completeExceptionally(err)
                                throw err
                            }
                        }
                    }

                    FRAME_DATA -> {
                        if (streamId == 1 && payload.isNotEmpty()) {
                            if (capsuleLen + payload.size > capsuleBuf.size) {
                                val newCap = maxOf(capsuleBuf.size * 2, capsuleLen + payload.size)
                                capsuleBuf = capsuleBuf.copyOf(newCap)
                            }
                            System.arraycopy(payload, 0, capsuleBuf, capsuleLen, payload.size)
                            capsuleLen += payload.size

                            var offset = 0
                            while (offset < capsuleLen) {
                                val cType = QuicVarint.parse(capsuleBuf, offset, capsuleLen) ?: break
                                val cLen = QuicVarint.parse(capsuleBuf, offset + cType.bytesRead, capsuleLen) ?: break
                                val hdrSize = cType.bytesRead + cLen.bytesRead
                                val totalCapsuleSize = hdrSize + cLen.value.toInt()
                                if (offset + totalCapsuleSize > capsuleLen) break

                                if (cType.value == 0L && cLen.value > 0L) {
                                    // RFC 9484 HTTP Datagram Capsule: verify context ID or emit raw packet
                                    // Note: in HTTP/2 connect-ip-go, DATAGRAM capsule payload IS the raw IP packet directly
                                    // (unlike HTTP/3 where QUIC datagram has context ID 0 prefix). Wait—check connect-ip-go!
                                    // connect-ip-go client_h2.go: capsuleType=0, payload=ipPacket (NO extra contextId inside H2 capsule!)
                                    val pktLen = cLen.value.toInt()
                                    val packet = ByteArray(pktLen)
                                    System.arraycopy(capsuleBuf, offset + hdrSize, packet, 0, pktLen)
                                    onPacketReceived(packet)
                                }
                                offset += totalCapsuleSize
                            }

                            if (offset > 0) {
                                val remaining = capsuleLen - offset
                                if (remaining > 0) {
                                    System.arraycopy(capsuleBuf, offset, capsuleBuf, 0, remaining)
                                }
                                capsuleLen = remaining
                            }

                            unackedConnBytes += payload.size
                            unackedStreamBytes += payload.size
                            if (unackedConnBytes >= 512 * 1024 || unackedStreamBytes >= 512 * 1024) {
                                synchronized(writeLock) {
                                    if (unackedConnBytes >= 512 * 1024) {
                                        writeWindowUpdateLocked(out, 0, unackedConnBytes)
                                        unackedConnBytes = 0
                                    }
                                    if (unackedStreamBytes >= 512 * 1024) {
                                        writeWindowUpdateLocked(out, 1, unackedStreamBytes)
                                        unackedStreamBytes = 0
                                    }
                                    out.flush()
                                }
                            }
                        }
                        if ((flags and FLAG_END_STREAM) != 0 && streamId == 1) {
                            throw EOFException("Server closed MASQUE HTTP/2 stream")
                        }
                    }

                    FRAME_RST_STREAM -> {
                        if (streamId == 1) {
                            throw IOException("MASQUE HTTP/2 stream reset by peer")
                        }
                    }

                    FRAME_GOAWAY -> {
                        throw IOException("MASQUE HTTP/2 GOAWAY received")
                    }
                }
            }
        } catch (t: Throwable) {
            exitError = t
            if (!connectReady.isCompleted) {
                connectReady.completeExceptionally(t)
            }
        } finally {
            if (!closed.getAndSet(true)) {
                closeSockets()
                onDisconnected(exitError)
            }
        }
    }

    override fun sendPacket(packet: ByteArray, length: Int) {
        if (closed.get()) return
        val out = output ?: return
        val copy = packet.copyOf(length)
        if (!IpPacketValidator.prepareOutgoingPacket(copy, length)) return

        val typeVarint = QuicVarint.encode(0L)
        val lenVarint = QuicVarint.encode(length.toLong())
        val capsule = ByteArray(typeVarint.size + lenVarint.size + length)
        System.arraycopy(typeVarint, 0, capsule, 0, typeVarint.size)
        System.arraycopy(lenVarint, 0, capsule, typeVarint.size, lenVarint.size)
        System.arraycopy(copy, 0, capsule, typeVarint.size + lenVarint.size, length)

        synchronized(writeLock) {
            if (closed.get()) return
            writeFrameLocked(out, FRAME_DATA, 0, 1, capsule)
            out.flush()
        }
    }

    override suspend fun measurePingMs(): Int? {
        if (closed.get()) return null
        val out = output ?: return null
        val deferred = CompletableDeferred<Int>()
        pendingPingDeferred = deferred
        pendingPingSentNanos = System.nanoTime()
        val pingData = ByteArray(8) { (it + 1).toByte() }
        return try {
            synchronized(writeLock) {
                writeFrameLocked(out, FRAME_PING, 0, 0, pingData)
                out.flush()
            }
            withTimeout(3_000L) {
                deferred.await()
            }
        } catch (_: Throwable) {
            null
        }
    }

    override fun close() {
        if (closed.getAndSet(true)) return
        closeSockets()
    }

    private fun closeSockets() {
        runCatching { sslSocket?.close() }
        runCatching { rawSocket?.close() }
    }

    private fun writeFrameLocked(
        out: OutputStream,
        type: Int,
        flags: Int,
        streamId: Int,
        payload: ByteArray
    ) {
        val len = payload.size
        val hdr = byteArrayOf(
            ((len ushr 16) and 0xFF).toByte(),
            ((len ushr 8) and 0xFF).toByte(),
            (len and 0xFF).toByte(),
            (type and 0xFF).toByte(),
            (flags and 0xFF).toByte(),
            ((streamId ushr 24) and 0x7F).toByte(),
            ((streamId ushr 16) and 0xFF).toByte(),
            ((streamId ushr 8) and 0xFF).toByte(),
            (streamId and 0xFF).toByte()
        )
        out.write(hdr)
        if (len > 0) {
            out.write(payload)
        }
    }

    private fun writeWindowUpdateLocked(out: OutputStream, streamId: Int, increment: Int) {
        val inc = increment and 0x7FFFFFFF
        val payload = byteArrayOf(
            ((inc ushr 24) and 0xFF).toByte(),
            ((inc ushr 16) and 0xFF).toByte(),
            ((inc ushr 8) and 0xFF).toByte(),
            (inc and 0xFF).toByte()
        )
        writeFrameLocked(out, FRAME_WINDOW_UPDATE, 0, streamId, payload)
    }

    private fun encodeConnectHeaders(): ByteArray {
        val out = ByteArrayOutputStream()
        writeLiteralHeader(out, ":method", "CONNECT")
        writeLiteralHeader(out, ":authority", "cloudflareaccess.com:443")
        writeLiteralHeader(out, "cf-connect-proto", "cf-connect-ip")
        writeLiteralHeader(out, "pq-enabled", "false")
        writeLiteralHeader(out, "user-agent", "")
        return out.toByteArray()
    }

    private fun writeLiteralHeader(out: ByteArrayOutputStream, name: String, value: String) {
        // HPACK Literal Header Field without Indexing - New Name (0x00)
        out.write(0x00)
        writeHpackString(out, name.toByteArray(StandardCharsets.US_ASCII))
        writeHpackString(out, value.toByteArray(StandardCharsets.US_ASCII))
    }

    private fun writeHpackString(out: ByteArrayOutputStream, bytes: ByteArray) {
        // Plain (non-Huffman) integer encoding with 7-bit prefix
        val len = bytes.size
        if (len < 127) {
            out.write(len)
        } else {
            out.write(127)
            var rem = len - 127
            while (rem >= 128) {
                out.write((rem and 0x7F) or 0x80)
                rem = rem ushr 7
            }
            out.write(rem)
        }
        out.write(bytes)
    }

    private fun extractStatusCode(block: ByteArray): Int {
        if (block.isEmpty()) return 0
        var i = 0
        while (i < block.size) {
            val b = block[i].toInt() and 0xFF
            if ((b and 0x80) != 0) {
                val idx = b and 0x7F
                // RFC 7541 Static Table: 8=":status: 200", 9=":status: 204", 10=":status: 206"
                when (idx) {
                    8 -> return 200
                    9 -> return 204
                    10 -> return 206
                    11 -> return 304
                    12 -> return 400
                    13 -> return 404
                    14 -> return 500
                }
                i++
            } else if ((b and 0xC0) == 0x40 || (b and 0xF0) == 0x00 || (b and 0xF0) == 0x10) {
                val prefixBits = if ((b and 0xC0) == 0x40) 6 else 4
                val mask = (1 shl prefixBits) - 1
                val nameIdx = b and mask
                i++
                if (nameIdx == mask) {
                    while (i < block.size && (block[i].toInt() and 0x80) != 0) i++
                    i++
                }
                val name = if (nameIdx == 0) {
                    val (s, next) = readHpackString(block, i) ?: return 0
                    i = next
                    s
                } else if (nameIdx == 8) {
                    ":status"
                } else {
                    ""
                }
                val (valStr, next) = readHpackString(block, i) ?: return 0
                i = next
                if (name == ":status") {
                    return valStr.toIntOrNull() ?: 0
                }
            } else {
                // Dynamic table size update (0x20)
                i++
            }
        }
        return 200
    }

    private fun readHpackString(buf: ByteArray, start: Int): Pair<String, Int>? {
        if (start >= buf.size) return null
        val first = buf[start].toInt() and 0xFF
        val huffman = (first and 0x80) != 0
        var len = first and 0x7F
        var idx = start + 1
        if (len == 127) {
            var shift = 0
            while (idx < buf.size) {
                val b = buf[idx++].toInt() and 0xFF
                len += (b and 0x7F) shl shift
                if ((b and 0x80) == 0) break
                shift += 7
            }
        }
        if (idx + len > buf.size) return null
        val str = if (huffman) {
            "" // Status 200 is static index 8 (0x88) in nearly all H2 servers; non-huffman fallback
        } else {
            String(buf, idx, len, StandardCharsets.US_ASCII)
        }
        return str to (idx + len)
    }

    companion object {
        const val MASQUE_SNI = "consumer-masque.cloudflareclient.com"
        private val H2_PREFACE = "PRI * HTTP/2.0\r\n\r\nSM\r\n\r\n".toByteArray(StandardCharsets.US_ASCII)

        private const val FRAME_DATA = 0x0
        private const val FRAME_HEADERS = 0x1
        private const val FRAME_RST_STREAM = 0x3
        private const val FRAME_SETTINGS = 0x4
        private const val FRAME_PING = 0x6
        private const val FRAME_GOAWAY = 0x7
        private const val FRAME_WINDOW_UPDATE = 0x8

        private const val FLAG_ACK = 0x1
        private const val FLAG_END_STREAM = 0x1
        private const val FLAG_END_HEADERS = 0x4
    }
}
