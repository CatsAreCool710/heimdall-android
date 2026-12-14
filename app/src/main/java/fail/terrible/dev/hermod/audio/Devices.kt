// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import fail.terrible.dev.hermod.R
import kotlinx.serialization.Serializable

/**
 * A microphone or output chosen in the settings, kept by kind and name: Android numbers a device
 * afresh each time it connects, so the number is found again each time it is used.
 */
@Serializable
data class SavedDevice(val type: Int, val name: String = "")

/** The microphones and outputs a person can choose between, and finding a chosen one again. */
object Devices {
    /** Kinds of microphone offered, in the order shown. */
    private val INPUTS = listOf(
        AudioDeviceInfo.TYPE_BUILTIN_MIC,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
    )

    /** Kinds of output offered. The earpiece is not one: it is its own choice, as a call plays. */
    private val OUTPUTS = listOf(
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER,
    )

    /** Bluetooth microphones: they work only on a call's link, which lowers the headset to call quality. */
    val BLUETOOTH_MICS = setOf(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)

    fun inputs(audio: AudioManager): List<SavedDevice> = list(audio, AudioManager.GET_DEVICES_INPUTS, INPUTS)

    fun outputs(audio: AudioManager): List<SavedDevice> = list(audio, AudioManager.GET_DEVICES_OUTPUTS, OUTPUTS)

    /** The connected input that is [saved], if it is connected. */
    fun findInput(audio: AudioManager, saved: SavedDevice?): AudioDeviceInfo? =
        find(audio, AudioManager.GET_DEVICES_INPUTS, saved)

    /** The connected output that is [saved], if it is connected. */
    fun findOutput(audio: AudioManager, saved: SavedDevice?): AudioDeviceInfo? =
        find(audio, AudioManager.GET_DEVICES_OUTPUTS, saved)

    /** The first connected microphone of [types], in their order. */
    fun firstInput(audio: AudioManager, types: List<Int>): AudioDeviceInfo? {
        val devices = audio.getDevices(AudioManager.GET_DEVICES_INPUTS)
        return types.firstNotNullOfOrNull { t -> devices.firstOrNull { it.type == t } }
    }

    /** How a device is shown: its kind, and its own name when it has one worth adding. */
    fun label(context: Context, device: SavedDevice): String {
        val kind = context.getString(
            when (device.type) {
                AudioDeviceInfo.TYPE_BUILTIN_MIC -> R.string.device_phone_mic
                AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> R.string.device_phone_speaker
                AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> R.string.device_wired
                AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE -> R.string.device_usb
                else -> R.string.device_bluetooth
            },
        )
        val builtIn = device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC || device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        return if (builtIn || device.name.isBlank()) kind else context.getString(R.string.device_named, kind, device.name)
    }

    private fun list(audio: AudioManager, flag: Int, kinds: List<Int>): List<SavedDevice> =
        audio.getDevices(flag)
            .filter { it.type in kinds }
            .sortedBy { kinds.indexOf(it.type) }
            .map { saved(it) }
            // A phone has several built-in microphones, and a headset shows once per profile.
            .distinctBy { if (it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) "mic" else "${it.type}/${it.name}" }

    private fun find(audio: AudioManager, flag: Int, saved: SavedDevice?): AudioDeviceInfo? {
        saved ?: return null
        val same = audio.getDevices(flag).filter { it.type == saved.type }
        return same.firstOrNull { saved(it).name == saved.name } ?: same.firstOrNull().takeIf { saved.name.isBlank() }
    }

    private fun saved(d: AudioDeviceInfo) = SavedDevice(
        d.type,
        if (d.type == AudioDeviceInfo.TYPE_BUILTIN_MIC || d.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) "" else d.productName?.toString().orEmpty(),
    )
}
