package com.example.hizlitv

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.Context

data class PairedBtDevice(
    val name: String,
    val address: String,
    val device: BluetoothDevice
)

object BluetoothHelper {

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PairedBtDevice> {
        return try {
            val adapter = BluetoothAdapter.getDefaultAdapter() ?: return emptyList()
            if (!adapter.isEnabled) return emptyList()
            adapter.bondedDevices?.map { dev ->
                PairedBtDevice(
                    name = dev.name?.takeIf { it.isNotBlank() } ?: dev.address,
                    address = dev.address,
                    device = dev
                )
            }?.sortedBy { it.name } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun toggleA2dpConnection(
        context: Context,
        device: BluetoothDevice,
        onResult: (String) -> Unit
    ) {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            onResult("Bluetooth kapalı")
            return
        }
        try {
            adapter.getProfileProxy(context.applicationContext, object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    val msg = try {
                        val state = proxy.getConnectionState(device)
                        if (state == BluetoothProfile.STATE_CONNECTED || state == BluetoothProfile.STATE_CONNECTING) {
                            val m = proxy.javaClass.getMethod("disconnect", BluetoothDevice::class.java)
                            m.invoke(proxy, device)
                            "${device.name ?: "Cihaz"} bağlantısı kesildi"
                        } else {
                            val m = proxy.javaClass.getMethod("connect", BluetoothDevice::class.java)
                            m.invoke(proxy, device)
                            "${device.name ?: "Cihaz"} bağlanıyor..."
                        }
                    } catch (_: Exception) {
                        "Bluetooth ayarlarından bağlanın"
                    } finally {
                        adapter.closeProfileProxy(profile, proxy)
                    }
                    onResult(msg)
                }

                override fun onServiceDisconnected(profile: Int) {}
            }, BluetoothProfile.A2DP)
        } catch (_: Exception) {
            onResult("Bluetooth erişilemedi")
        }
    }
}
