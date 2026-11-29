package com.devcop.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devcop.app.data.MasqueKey
import com.devcop.app.data.ScannedEndpoint
import com.devcop.app.data.VpnSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

data class TrafficStats(
    val downloadMB: Double,
    val uploadMB: Double
)

class VpnViewModel : ViewModel() {

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _connectionTime = MutableStateFlow("00:00:00")
    val connectionTime: StateFlow<String> = _connectionTime.asStateFlow()

    private val _trafficStats = MutableStateFlow(TrafficStats(0.0, 0.0))
    val trafficStats: StateFlow<TrafficStats> = _trafficStats.asStateFlow()

    private val _currentPing = MutableStateFlow(38)
    val currentPing: StateFlow<Int> = _currentPing.asStateFlow()

    private var timerJob: Job? = null
    private var secondsElapsed = 0

    private val _currentKey = MutableStateFlow(
        MasqueKey(
            id = "1",
            publicKey = "mq_pub_918237192837192837192",
            privateKey = "mq_priv_*",
            endpoint = "162.159.192.1:2408",
            createdAt = "2026-11-29"
        )
    )
    val currentKey: StateFlow<MasqueKey> = _currentKey.asStateFlow()

    private val _scannedEndpoints = MutableStateFlow(
        listOf(
            ScannedEndpoint("162.159.192.1", 2408, 38, 0.0, 45.2, true),
            ScannedEndpoint("162.159.193.5", 2408, 42, 0.5, 42.8, true),
            ScannedEndpoint("162.159.195.10", 2408, 65, 1.2, 35.4, false),
            ScannedEndpoint("188.114.96.3", 2408, 51, 0.0, 40.5, true)
        )
    )
    val scannedEndpoints: StateFlow<List<ScannedEndpoint>> = _scannedEndpoints.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _settings = MutableStateFlow(
        VpnSettings(
            themeMode = "System Default",
            accentColor = "Indigo",
            language = "English",
            protocolVersion = "HTTP/3 & HTTP/2 MASQUE",
            mtu = 1280,
            enableIPv6 = true
        )
    )
    val settings: StateFlow<VpnSettings> = _settings.asStateFlow()

    fun toggleConnection() {
        val nextState = !_isConnected.value
        _isConnected.value = nextState
        if (nextState) {
            startSessionTimer()
        } else {
            stopSessionTimer()
        }
    }

    private fun startSessionTimer() {
        secondsElapsed = 0
        _trafficStats.value = TrafficStats(0.5, 0.2)
        _currentPing.value = (32..55).random()
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_isConnected.value) {
                delay(1000L)
                secondsElapsed++
                val hrs = secondsElapsed / 3600
                val mins = (secondsElapsed % 3600) / 60
                val secs = secondsElapsed % 60
                _connectionTime.value = String.format("%02d:%02d:%02d", hrs, mins, secs)

                // Fluctuate ping slightly for real-time feel
                if (secondsElapsed % 5 == 0) {
                    _currentPing.value = (30..60).random()
                }

                val current = _trafficStats.value
                _trafficStats.value = TrafficStats(
                    downloadMB = current.downloadMB + 1.25,
                    uploadMB = current.uploadMB + 0.45
                )
            }
        }
    }

    private fun stopSessionTimer() {
        timerJob?.cancel()
        _connectionTime.value = "00:00:00"
        _trafficStats.value = TrafficStats(0.0, 0.0)
    }

    fun generateNewKey() {
        val randId = UUID.randomUUID().toString().take(6)
        _currentKey.value = MasqueKey(
            id = randId,
            publicKey = "mq_pub_${UUID.randomUUID().toString().replace("-", "").take(20)}",
            privateKey = "mq_priv_*",
            endpoint = _scannedEndpoints.value.firstOrNull { it.isOptimal }?.let { "${it.ipAddress}:${it.port}" } ?: "162.159.192.1:2408",
            createdAt = "2026-11-29"
        )
    }

    fun startScanning() {
        _isScanning.value = true
        val newEndpoints = listOf(
            ScannedEndpoint("162.159.192.${(1..250).random()}", 2408, (25..45).random(), 0.0, (40..60).random().toDouble(), true),
            ScannedEndpoint("162.159.193.${(1..250).random()}", 2408, (46..80).random(), 0.5, (30..45).random().toDouble(), true),
            ScannedEndpoint("162.159.195.${(1..250).random()}", 2408, (81..150).random(), 2.1, (10..25).random().toDouble(), false),
            ScannedEndpoint("188.114.96.${(1..250).random()}", 2408, (35..55).random(), 0.0, (38..52).random().toDouble(), true)
        ).sortedBy { it.pingMs }

        _scannedEndpoints.value = newEndpoints

        val bestEndpoint = newEndpoints.firstOrNull { it.isOptimal && it.packetLoss == 0.0 } ?: newEndpoints.first()
        _currentKey.value = _currentKey.value.copy(endpoint = "${bestEndpoint.ipAddress}:${bestEndpoint.port}")

        _isScanning.value = false
    }

    fun updateSettings(newSettings: VpnSettings) {
        _settings.value = newSettings
    }
}
