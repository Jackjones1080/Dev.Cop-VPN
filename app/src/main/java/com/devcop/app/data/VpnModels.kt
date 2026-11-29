package com.devcop.app.data

data class MasqueKey(
    val id: String,
    val publicKey: String,
    val privateKey: String,
    val endpoint: String,
    val createdAt: String
)

data class ScannedEndpoint(
    val ipAddress: String,
    val port: Int,
    val pingMs: Int,
    val packetLoss: Double,
    val speedMbps: Double,
    val isOptimal: Boolean
)

data class VpnSettings(
    val themeMode: String, // "System Default", "Dark", "Light"
    val accentColor: String, // "Indigo", "Emerald", "Crimson", "Amber", "Blue"
    val language: String, // "System Default", "English", "Persian"
    val protocolVersion: String, // "HTTP/3 MASQUE", "HTTP/2 MASQUE", "HTTP/3 & HTTP/2"
    val mtu: Int,
    val enableIPv6: Boolean
)
