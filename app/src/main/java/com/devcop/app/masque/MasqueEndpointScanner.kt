package com.devcop.app.masque

import com.devcop.app.data.ScannedEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import tech.kwik.core.QuicClientConnection
import tech.kwik.core.log.NullLogger
import java.net.InetSocketAddress
import java.net.Socket
import java.security.SecureRandom
import java.time.Duration
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Real Cloudflare WARP MASQUE Endpoint Scanner inspired by warpscout.
 * Probes Cloudflare MASQUE anycast & /24 IPv4 pools over HTTP/3 (QUIC) and HTTP/2 (TLS+ALPN)
 * and measures real handshake RTT and failure rate.
 */
object MasqueEndpointScanner {

    private val MASQUE_PORTS = listOf(443, 8443, 4443, 8095, 500, 1701, 4500)

    // Primary Cloudflare MASQUE HTTP/3 & HTTP/2 edge IPs (from warpscout/masque.go)
    private val H3_ANYCAST_IPS = listOf("162.159.198.1", "162.159.198.2")

    private fun buildCandidatePool(protocolVersion: String): List<Pair<String, Int>> {
        val candidates = LinkedHashSet<Pair<String, Int>>()
        val rng = Random(System.currentTimeMillis())

        if (protocolVersion != "HTTP/2 MASQUE") {
            // Prioritize HTTP/3 MASQUE IPs across Cloudflare ports
            for (ip in H3_ANYCAST_IPS) {
                for (port in MASQUE_PORTS) {
                    candidates.add(ip to port)
                }
            }
        }

        if (protocolVersion != "HTTP/3 MASQUE") {
            // HTTP/2 pools: 162.159.198.0/24 & 162.159.199.0/24
            candidates.add("162.159.198.1" to 443)
            candidates.add("162.159.198.2" to 443)
            candidates.add("162.159.199.1" to 443)
            candidates.add("162.159.199.2" to 443)
            val sampledOctets = (1..10).map { rng.nextInt(3, 254) }.distinct()
            for (oct in sampledOctets) {
                val subnet = if (oct % 2 == 0) "162.159.198" else "162.159.199"
                val port = MASQUE_PORTS[oct % 4] // 443, 8443, 4443, 8095
                candidates.add("$subnet.$oct" to port)
            }
        }

        return candidates.toList().take(24)
    }

    suspend fun scan(protocolVersion: String): List<ScannedEndpoint> = withContext(Dispatchers.IO) {
        val candidates = buildCandidatePool(protocolVersion)
        val semaphore = Semaphore(6)
        val preferQuic = protocolVersion == "HTTP/3 MASQUE"

        val results = coroutineScope {
            candidates.map { (ip, port) ->
                async {
                    semaphore.withPermit {
                        if (preferQuic || (protocolVersion == "HTTP/3 & HTTP/2" && ip in H3_ANYCAST_IPS && port in listOf(443, 8443, 4443, 500))) {
                            probeQuicEndpoint(ip, port) ?: probeTlsH2Endpoint(ip, port)
                        } else {
                            probeTlsH2Endpoint(ip, port)
                        }
                    }
                }
            }.awaitAll().filterNotNull()
        }

        val sorted = results.sortedWith(compareBy<ScannedEndpoint> { it.packetLoss }.thenBy { it.pingMs })
        val bestPing = sorted.firstOrNull()?.pingMs ?: 0
        sorted.mapIndexed { index, ep ->
            ep.copy(isOptimal = index < 3 && ep.packetLoss == 0.0 && ep.pingMs <= bestPing + 40)
        }
    }

    private fun probeQuicEndpoint(ip: String, port: Int): ScannedEndpoint? {
        val rtts = mutableListOf<Int>()
        var failures = 0
        val attempts = 2

        for (i in 0 until attempts) {
            var conn: QuicClientConnection? = null
            try {
                val startNs = System.nanoTime()
                conn = QuicClientConnection.newBuilder()
                    .host(MasqueHttp2Tunnel.MASQUE_SNI)
                    .proxy(ip)
                    .port(port)
                    .applicationProtocol("h3")
                    .connectionIdLength(20)
                    .connectTimeout(Duration.ofMillis(2200))
                    .customTrustManager(DerCertGenerator.createPinningTrustManager(null))
                    .noServerHostnameVerification()
                    .logger(NullLogger())
                    .build()
                conn.connect()
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                val quicRtt = conn.stats.latestRtt().takeIf { it > 0 } ?: elapsedMs
                rtts.add(quicRtt)
            } catch (_: Throwable) {
                failures++
            } finally {
                runCatching { conn?.close() }
            }
        }

        if (rtts.isEmpty()) return null
        val avgPing = rtts.average().roundToInt()
        val lossPct = ((failures.toDouble() / attempts) * 100.0 * 10).roundToInt() / 10.0
        val estimatedMbps = (((1200.0 / avgPing.coerceAtLeast(15)) * 4.0) * 10).roundToInt() / 10.0

        return ScannedEndpoint(
            ipAddress = ip,
            port = port,
            pingMs = avgPing,
            packetLoss = lossPct,
            speedMbps = estimatedMbps.coerceIn(5.0, 250.0),
            isOptimal = false,
            protocol = "HTTP/3"
        )
    }

    private fun probeTlsH2Endpoint(ip: String, port: Int): ScannedEndpoint? {
        val rtts = mutableListOf<Int>()
        var failures = 0
        val attempts = 2

        val sslCtx = SSLContext.getInstance("TLS").apply {
            init(null, arrayOf(DerCertGenerator.createPinningTrustManager(null)), SecureRandom())
        }

        for (i in 0 until attempts) {
            var raw: Socket? = null
            var tls: SSLSocket? = null
            try {
                val startNs = System.nanoTime()
                raw = Socket()
                raw.soTimeout = 2200
                raw.connect(InetSocketAddress(ip, port), 2000)
                val connectDoneNs = System.nanoTime()

                tls = sslCtx.socketFactory.createSocket(
                    raw,
                    MasqueHttp2Tunnel.MASQUE_SNI,
                    port,
                    true
                ) as SSLSocket
                tls.sslParameters = tls.sslParameters.apply {
                    serverNames = listOf(SNIHostName(MasqueHttp2Tunnel.MASQUE_SNI))
                    applicationProtocols = arrayOf("h2")
                }
                tls.startHandshake()

                val tcpRttMs = ((connectDoneNs - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
                rtts.add(tcpRttMs)
            } catch (_: Throwable) {
                failures++
            } finally {
                runCatching { tls?.close() }
                runCatching { raw?.close() }
            }
        }

        if (rtts.isEmpty()) return null
        val avgPing = rtts.average().roundToInt()
        val lossPct = ((failures.toDouble() / attempts) * 100.0 * 10).roundToInt() / 10.0
        val estimatedMbps = (((1200.0 / avgPing.coerceAtLeast(15)) * 3.5) * 10).roundToInt() / 10.0

        return ScannedEndpoint(
            ipAddress = ip,
            port = port,
            pingMs = avgPing,
            packetLoss = lossPct,
            speedMbps = estimatedMbps.coerceIn(5.0, 220.0),
            isOptimal = false,
            protocol = "HTTP/2"
        )
    }
}
