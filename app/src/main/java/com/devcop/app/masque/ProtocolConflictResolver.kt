package com.devcop.app.masque

import com.devcop.app.data.ScannedEndpoint

data class ProtocolConflict(
    val selectedTunnelProtocol: String,
    val endpointProtocol: String,
    val recommendedTunnelProtocol: String
)

object ProtocolConflictResolver {

    const val TUNNEL_H2 = "HTTP/2 MASQUE"
    const val TUNNEL_H3 = "HTTP/3 MASQUE"
    const val TUNNEL_AUTO = "HTTP/3 & HTTP/2"

    fun detect(tunnelProtocol: String, endpoint: ScannedEndpoint?): ProtocolConflict? {
        if (endpoint == null) return null
        if (tunnelProtocol == TUNNEL_AUTO) return null

        val epProto = endpoint.protocol.uppercase()
        val supportsH2 = epProto.contains("HTTP/2") || epProto.contains("H2")
        val supportsH3 = epProto.contains("HTTP/3") || epProto.contains("H3")

        return when {
            tunnelProtocol == TUNNEL_H3 && supportsH2 && !supportsH3 -> ProtocolConflict(
                selectedTunnelProtocol = tunnelProtocol,
                endpointProtocol = endpoint.protocol,
                recommendedTunnelProtocol = TUNNEL_H2
            )
            tunnelProtocol == TUNNEL_H2 && supportsH3 && !supportsH2 -> ProtocolConflict(
                selectedTunnelProtocol = tunnelProtocol,
                endpointProtocol = endpoint.protocol,
                recommendedTunnelProtocol = TUNNEL_H3
            )
            else -> null
        }
    }
}
