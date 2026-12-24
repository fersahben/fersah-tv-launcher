package com.example.hizlitv

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager

data class TvInputSource(
    val id: String,
    val label: String,
    val stateLabel: String,
    val isConnected: Boolean
)

object TvInputHelper {

    fun getHardwareInputs(context: Context): List<TvInputSource> {
        val list = mutableListOf<TvInputSource>()
        try {
            val tim = context.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return list
            val inputs = tim.tvInputList ?: return list
            for (info in inputs) {
                if (!info.isPassthroughInput) continue
                val label = info.loadCustomLabel(context)?.toString()?.trim()
                    .takeUnless { it.isNullOrEmpty() }
                    ?: info.loadLabel(context)?.toString()?.trim()
                    .takeUnless { it.isNullOrEmpty() }
                    ?: formatFallbackLabel(info)
                val state = try {
                    tim.getInputState(info.id)
                } catch (_: Exception) {
                    TvInputManager.INPUT_STATE_CONNECTED_STANDBY
                }
                val (stateText, connected) = when (state) {
                    TvInputManager.INPUT_STATE_CONNECTED -> "Bağlı" to true
                    TvInputManager.INPUT_STATE_CONNECTED_STANDBY -> "Hazır" to false
                    else -> "Boş" to false
                }
                list.add(TvInputSource(info.id, label, stateText, connected))
            }
        } catch (_: Exception) {
        }
        return list.sortedBy { it.label }
    }

    fun switchToInput(context: Context, inputId: String): Boolean {
        return try {
            val uri = TvContract.buildChannelUriForPassthroughInput(inputId)
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun formatFallbackLabel(info: TvInputInfo): String {
        val id = info.id
        return when {
            id.contains("HW5") -> "HDMI 1"
            id.contains("HW6") -> "HDMI 2"
            id.contains("HW7") -> "HDMI 3"
            id.contains("HW8") -> "HDMI 4"
            info.type == TvInputInfo.TYPE_HDMI -> "HDMI"
            info.type == TvInputInfo.TYPE_TUNER -> "Canlı TV"
            else -> id.substringAfterLast('/')
        }
    }
}
