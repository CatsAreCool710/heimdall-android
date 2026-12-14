// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import fail.terrible.dev.hermod.engine.Retention
import fail.terrible.dev.hermod.engine.EngineEvent
import fail.terrible.dev.hermod.engine.Names
import fail.terrible.dev.hermod.audio.SavedDevice
import fail.terrible.dev.hermod.audio.Devices
import androidx.compose.runtime.DisposableEffect
import android.os.Looper
import android.os.Handler
import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import kotlin.math.roundToInt
import fail.terrible.dev.hermod.ui.kit.KitSlider
import androidx.compose.material.icons.filled.Headphones
import fail.terrible.dev.hermod.ui.kit.PagedScreen
import fail.terrible.dev.hermod.ui.kit.AskFirstButton
import fail.terrible.dev.hermod.settings.WhenTooSlow
import fail.terrible.dev.hermod.settings.VoxSensitivity
import fail.terrible.dev.hermod.settings.Duplex
import fail.terrible.dev.hermod.settings.QualityChoice
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import fail.terrible.dev.hermod.ui.kit.SectionRow
import fail.terrible.dev.hermod.ui.kit.ChoiceSetting
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Accessibility
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.Icons
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fail.terrible.dev.hermod.R
import fail.terrible.dev.hermod.audio.HeadsetMode
import fail.terrible.dev.hermod.audio.MicEffects
import fail.terrible.dev.hermod.audio.VoiceOutput
import fail.terrible.dev.hermod.engine.Connection
import fail.terrible.dev.hermod.engine.ConnectionState
import fail.terrible.dev.hermod.settings.EngineAudio
import fail.terrible.dev.hermod.settings.EngineNoise
import fail.terrible.dev.hermod.settings.NoiseChoice
import fail.terrible.dev.hermod.settings.Phone
import fail.terrible.dev.hermod.settings.PhoneSettings
import fail.terrible.dev.hermod.settings.ReadFrom
import fail.terrible.dev.hermod.settings.SpeakWith
import fail.terrible.dev.hermod.settings.ThemeMode
import fail.terrible.dev.hermod.settings.ThroughDnd
import fail.terrible.dev.hermod.settings.WhileTalking
import fail.terrible.dev.hermod.ui.kit.ButtonStyle
import fail.terrible.dev.hermod.ui.kit.Choice
import fail.terrible.dev.hermod.ui.kit.Heading
import fail.terrible.dev.hermod.ui.kit.KitButton
import fail.terrible.dev.hermod.ui.kit.KitNumberField
import fail.terrible.dev.hermod.ui.kit.RadioGroup
import fail.terrible.dev.hermod.ui.kit.SwitchRow

/** The settings' pages, listed in this order. */
/** A page of settings; one with a [parent] is opened from that page rather than the list. */
enum class SettingsPage(
    val title: Int,
    val parent: SettingsPage? = null,
    /** What the page holds, under its name in the list. */
    val summary: Int? = null,
    val icon: ImageVector? = null,
) {
    ACCOUNT(R.string.settings_account, summary = R.string.settings_account_summary, icon = Icons.Filled.AccountCircle),
    TALKING(R.string.settings_talking, summary = R.string.settings_talking_summary, icon = Icons.Filled.RecordVoiceOver),
    INPUT(R.string.settings_input, summary = R.string.settings_input_summary, icon = Icons.Filled.Mic),
    OUTPUT(R.string.settings_output, summary = R.string.settings_output_summary, icon = Icons.Filled.Headphones),
    SOUNDS(R.string.settings_sounds, summary = R.string.settings_sounds_summary, icon = Icons.AutoMirrored.Filled.VolumeUp),
    PRIVACY(R.string.settings_privacy, summary = R.string.settings_privacy_summary, icon = Icons.Filled.PrivacyTip),
    NOTIFICATIONS(R.string.settings_notifications, summary = R.string.settings_notifications_summary, icon = Icons.Filled.Notifications),
    CONNECTION(R.string.settings_connection, summary = R.string.settings_connection_summary, icon = Icons.Filled.Wifi),
    HISTORY(R.string.settings_history, summary = R.string.settings_history_summary, icon = Icons.Filled.History),
    ACCESSIBILITY(R.string.settings_accessibility, summary = R.string.settings_accessibility_summary, icon = Icons.Filled.Accessibility),
    // The account's pages, opened from Account, each about one thing.
    ACCOUNT_PROFILE(R.string.account_profile, ACCOUNT, icon = Icons.Filled.Badge),
    ACCOUNT_SECURITY(R.string.account_security, ACCOUNT, icon = Icons.Filled.Lock),
    ACCOUNT_DEVICES(R.string.account_devices, ACCOUNT, icon = Icons.Filled.Devices),
    ACCOUNT_INVITES(R.string.account_invites, ACCOUNT, icon = Icons.Filled.PersonAdd),
    // Each kind of sound has a page of its own, opened from Sounds, so no page is too long to go through.
    SOUNDS_TALKING(R.string.settings_sounds_talking, SOUNDS),
    SOUNDS_CONNECTION(R.string.settings_sounds_connection, SOUNDS),
    SOUNDS_MESSAGES(R.string.settings_sounds_messages, SOUNDS),
}

/** A page's row in the list above it: its icon, name and what it holds. Focused on coming back. */
@Composable
internal fun PageRow(page: SettingsPage, open: (SettingsPage) -> Unit) {
    SectionRow(
        label = stringResource(page.title),
        onClick = { open(page) },
        summary = page.summary?.let { stringResource(it) },
        icon = page.icon,
        takeFocus = LocalCameFrom.current == page,
    )
}

/**
 * Settings, as Heidrun's: a list of pages, each opening on its own, with Back returning to the
 * list. Each row is one focus stop, with real switch and choice semantics, from the kit.
 */
@Composable
fun SettingsScreen(state: ConnectionState, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    // The page just left, whose button on the page above takes the focus, so going back doesn't
    // start the screen reader again from the top.
    var cameFrom by remember { mutableStateOf<SettingsPage?>(null) }
    val back = {
        val from = page
        if (from != null) { cameFrom = from; page = from.parent } else onBack()
    }
    val open = { p: SettingsPage -> cameFrom = null; page = p }
    LaunchedEffect(Unit) { EngineAudio.load() }
    val shown = page
    PagedScreen(stringResource(shown?.title ?: R.string.settings_title), shown, back) {
            CompositionLocalProvider(LocalCameFrom provides cameFrom) {
            when (shown) {
                null -> SettingsPage.entries.filter { it.parent == null }.forEach { p -> PageRow(p, open) }
                SettingsPage.ACCOUNT -> AccountPage(state, open)
                SettingsPage.ACCOUNT_PROFILE -> ProfilePage(state)
                SettingsPage.ACCOUNT_SECURITY -> SecurityPage(state)
                SettingsPage.ACCOUNT_DEVICES -> DevicesPage(state)
                SettingsPage.ACCOUNT_INVITES -> InvitesPage(state)
                SettingsPage.TALKING -> TalkingPage()
                SettingsPage.INPUT -> InputPage()
                SettingsPage.OUTPUT -> OutputPage()
                SettingsPage.HISTORY -> HistoryPage()
                SettingsPage.ACCESSIBILITY -> AccessibilityPage()
                SettingsPage.SOUNDS -> SoundsPage(open)
                SettingsPage.SOUNDS_TALKING, SettingsPage.SOUNDS_CONNECTION, SettingsPage.SOUNDS_MESSAGES -> SoundGroupPage(shown)
                SettingsPage.PRIVACY -> PrivacyPage(state)
                SettingsPage.NOTIFICATIONS -> NotificationsPage()
                SettingsPage.CONNECTION -> ConnectionPage()
            }
            }
    }
}

/** The page just gone back from, if any. */
internal val LocalCameFrom = staticCompositionLocalOf<SettingsPage?> { null }

/**
 * For the button that opens [page]: on coming back from it, the button takes the focus, as
 * Heidrun's do, so the screen reader carries on from where it was.
 */
// A remembered modifier, like rememberScrollState, rather than a factory to chain.
@Suppress("ModifierFactoryExtensionFunction")
@Composable
internal fun rememberReturnFocus(page: SettingsPage): Modifier = rememberReturnFocus(LocalCameFrom.current == page)

/** As [rememberReturnFocus] for a page, for a button that [back] says was just come back to. */
@Suppress("ModifierFactoryExtensionFunction")
@Composable
internal fun rememberReturnFocus(back: Boolean): Modifier {
    val requester = remember { FocusRequester() }
    LaunchedEffect(back) { if (back) runCatching { requester.requestFocus() } }
    return Modifier.focusRequester(requester).then(if (back) Modifier.semantics { focused = true } else Modifier)
}

@Composable
private fun TalkingPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    ChoiceSetting(
        stringResource(R.string.settings_talk_button),
        listOf(
            Choice(false, stringResource(R.string.settings_hold_to_talk), stringResource(R.string.settings_hold_to_talk_about)),
            Choice(true, stringResource(R.string.settings_press_to_start), stringResource(R.string.settings_press_to_start_about)),
        ),
        s.pressToStart,
        { v -> Phone.update(ctx) { it.copy(pressToStart = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.settings_headset_button),
        listOf(
            Choice(HeadsetMode.OFF, stringResource(R.string.settings_headset_off), stringResource(R.string.settings_headset_off_about)),
            Choice(HeadsetMode.TOGGLE, stringResource(R.string.settings_headset_toggle), stringResource(R.string.settings_headset_toggle_about)),
            Choice(HeadsetMode.HOLD, stringResource(R.string.settings_headset_hold), stringResource(R.string.settings_headset_hold_about)),
        ),
        s.headset,
        { v -> Phone.update(ctx) { it.copy(headset = v) } },
    )
}

@Composable
private fun InputPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    DeviceChoice(
        label = stringResource(R.string.device_mic),
        automaticAbout = stringResource(R.string.device_mic_automatic_about),
        list = Devices::inputs,
        chosen = s.inputDevice,
        aboutOf = { d -> if (d.type in Devices.BLUETOOTH_MICS) stringResource(R.string.device_bluetooth_mic_about) else null },
        choose = { d -> Phone.update(ctx) { it.copy(inputDevice = d) } },
    )
    SwitchRow(
        label = stringResource(R.string.settings_bluetooth_media),
        checked = s.bluetoothMedia,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(bluetoothMedia = v) } },
        description = stringResource(R.string.settings_bluetooth_media_about),
    )
    VolumeSlider(
        label = stringResource(R.string.mic_volume),
        value = e.micVolume,
        max = 200,
        set = { v -> EngineAudio.update { it.copy(micVolume = v) } },
    )
    Heading(stringResource(R.string.settings_group_voice))
    val noiseChoices = buildList {
        add(Choice(NoiseChoice.HERMOD, stringResource(R.string.settings_noise_hermod), stringResource(R.string.settings_noise_hermod_about)))
        if (MicEffects.phoneSuppressor()) {
            add(Choice(NoiseChoice.PHONE, stringResource(R.string.settings_noise_phone), stringResource(R.string.settings_noise_phone_about)))
        }
        add(Choice(NoiseChoice.NONE, stringResource(R.string.settings_noise_none)))
    }
    ChoiceSetting(stringResource(R.string.settings_noise), noiseChoices, s.noise, { v ->
        Phone.update(ctx) { it.copy(noise = v) }
        // Never both: Hermod's is on only when chosen, at medium unless a strength was chosen.
        EngineAudio.update { a ->
            a.copy(noise = if (v == NoiseChoice.HERMOD) a.noise.takeIf { it != EngineNoise.OFF } ?: EngineNoise.MEDIUM else EngineNoise.OFF)
        }
    })
    if (s.noise == NoiseChoice.HERMOD) {
        ChoiceSetting(
        stringResource(R.string.settings_noise_strength),
            listOf(
                Choice(EngineNoise.LOW, stringResource(R.string.settings_noise_low), stringResource(R.string.settings_noise_low_about)),
                Choice(EngineNoise.MEDIUM, stringResource(R.string.settings_noise_medium), stringResource(R.string.settings_noise_medium_about)),
                Choice(EngineNoise.HIGH, stringResource(R.string.settings_noise_high), stringResource(R.string.settings_noise_high_about)),
            ),
            e.noise,
            { v -> EngineAudio.update { it.copy(noise = v) } },
        )
    }
    // Echo and loudness, as noise: the phone's, Hermod's, or none, never both.
    EffectChoice(
        label = stringResource(R.string.settings_echo),
        phoneAbout = stringResource(R.string.settings_echo_about),
        hermodAbout = stringResource(R.string.settings_echo_hermod_about),
        phoneHas = MicEffects.phoneEchoCanceller(),
        phoneOn = s.echoCanceller,
        hermodOn = e.echoCancellation,
        set = { phone, hermod ->
            Phone.update(ctx) { it.copy(echoCanceller = phone) }
            EngineAudio.update { it.copy(echoCancellation = hermod) }
        },
    )
    EffectChoice(
        label = stringResource(R.string.settings_gain),
        phoneAbout = stringResource(R.string.settings_gain_about),
        hermodAbout = stringResource(R.string.settings_gain_hermod_about),
        phoneHas = MicEffects.phoneAutoGain(),
        phoneOn = s.autoGain,
        hermodOn = e.autoGain,
        set = { phone, hermod ->
            Phone.update(ctx) { it.copy(autoGain = phone) }
            EngineAudio.update { it.copy(autoGain = hermod) }
        },
    )
    ChoiceSetting(
        stringResource(R.string.settings_too_slow),
        listOf(
            Choice(WhenTooSlow.TURN_OFF, stringResource(R.string.settings_too_slow_turn_off)),
            Choice(WhenTooSlow.WARN, stringResource(R.string.settings_too_slow_warn)),
            Choice(WhenTooSlow.NOTHING, stringResource(R.string.settings_too_slow_nothing)),
        ),
        e.whenTooSlow,
        { v -> EngineAudio.update { it.copy(whenTooSlow = v) } },
    )

    Heading(stringResource(R.string.vox_heading))
    val vox = Connection.state.collectAsState().value.vox
    SwitchRow(
        label = stringResource(R.string.vox_switch),
        checked = vox,
        onCheckedChange = { Connection.setVox(it) },
        description = stringResource(R.string.vox_switch_about),
    )
    ChoiceSetting(
        stringResource(R.string.vox_sensitivity),
        listOf(
            Choice(VoxSensitivity.LOWEST, stringResource(R.string.vox_sensitivity_lowest), stringResource(R.string.vox_sensitivity_lowest_about)),
            Choice(VoxSensitivity.VERY_LOW, stringResource(R.string.vox_sensitivity_very_low)),
            Choice(VoxSensitivity.LOW, stringResource(R.string.vox_sensitivity_low), stringResource(R.string.vox_sensitivity_low_about)),
            Choice(VoxSensitivity.MEDIUM, stringResource(R.string.vox_sensitivity_medium)),
            Choice(VoxSensitivity.HIGH, stringResource(R.string.vox_sensitivity_high)),
            Choice(VoxSensitivity.VERY_HIGH, stringResource(R.string.vox_sensitivity_very_high), stringResource(R.string.vox_sensitivity_very_high_about)),
        ),
        e.voxSensitivity,
        { v -> EngineAudio.update { it.copy(voxSensitivity = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.vox_hang),
        listOf(500, 1000, 1500, 2000, 3000).map { ms ->
            Choice(
                ms,
                when (ms) {
                    500 -> stringResource(R.string.vox_hang_half)
                    1000 -> stringResource(R.string.vox_hang_one)
                    else -> stringResource(R.string.vox_hang_seconds, (ms / 1000.0).toString().trimEnd('0').trimEnd('.'))
                },
            )
        },
        e.voxHangMs,
        { v -> EngineAudio.update { it.copy(voxHangMs = v) } },
    )

    Heading(stringResource(R.string.settings_network))
    ChoiceSetting(
        stringResource(R.string.settings_quality),
        listOf(
            Choice(QualityChoice.AUTO, stringResource(R.string.settings_quality_auto), stringResource(R.string.settings_quality_auto_about)),
            Choice(QualityChoice.MINIMAL, stringResource(R.string.settings_quality_minimal), stringResource(R.string.settings_quality_minimal_about)),
            Choice(QualityChoice.ULTRA_LOW, stringResource(R.string.settings_quality_ultra_low), stringResource(R.string.settings_quality_ultra_low_about)),
            Choice(QualityChoice.VERY_LOW, stringResource(R.string.settings_quality_very_low), stringResource(R.string.settings_quality_very_low_about)),
            Choice(QualityChoice.LOW, stringResource(R.string.settings_quality_low), stringResource(R.string.settings_quality_low_about)),
            Choice(QualityChoice.MEDIUM, stringResource(R.string.settings_quality_medium), stringResource(R.string.settings_quality_medium_about)),
            Choice(QualityChoice.STANDARD, stringResource(R.string.settings_quality_standard), stringResource(R.string.settings_quality_standard_about)),
            Choice(QualityChoice.HIGH, stringResource(R.string.settings_quality_high), stringResource(R.string.settings_quality_high_about)),
        ),
        e.quality,
        { v -> EngineAudio.update { it.copy(quality = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.settings_packets),
        listOf(
            Choice(0, stringResource(R.string.settings_packets_auto), stringResource(R.string.settings_packets_auto_about)),
            Choice(10, stringResource(R.string.settings_packets_10), stringResource(R.string.settings_packets_10_about)),
            Choice(20, stringResource(R.string.settings_packets_20), stringResource(R.string.settings_packets_20_about)),
            Choice(40, stringResource(R.string.settings_packets_40), stringResource(R.string.settings_packets_40_about)),
        ),
        e.packetMs,
        { v -> EngineAudio.update { it.copy(packetMs = v) } },
    )
}

/** What plays: where and how loud, deafening, and how others are heard while you talk. */
@Composable
private fun OutputPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    val deafened = Connection.state.collectAsState().value.deafened
    DeviceChoice(
        label = stringResource(R.string.device_play_on),
        automaticAbout = stringResource(R.string.device_output_automatic_about),
        list = Devices::outputs,
        chosen = s.outputDevice,
        aboutOf = { null },
        choose = { d -> Phone.update(ctx) { it.copy(outputDevice = d) } },
    )
    VolumeSlider(
        label = stringResource(R.string.output_volume),
        value = e.outputVolume,
        max = 100,
        set = { v -> EngineAudio.update { it.copy(outputVolume = v) } },
    )
    SwitchRow(
        label = stringResource(R.string.settings_deafen),
        checked = deafened,
        onCheckedChange = { Connection.setDeafened(it) },
        description = stringResource(R.string.settings_deafen_about),
    )
    Heading(stringResource(R.string.settings_group_hearing))
    SwitchRow(
        label = stringResource(R.string.settings_play_missed),
        checked = Connection.state.collectAsState().value.playMissed,
        onCheckedChange = { Connection.setPlayMissed(it) },
        description = stringResource(R.string.settings_play_missed_about),
    )

    ChoiceSetting(
        stringResource(R.string.settings_voice_plays),
        listOf(
            Choice(VoiceOutput.SPEAKER, stringResource(R.string.settings_output_speaker), stringResource(R.string.settings_output_speaker_about)),
            Choice(VoiceOutput.EARPIECE, stringResource(R.string.settings_output_earpiece), stringResource(R.string.settings_output_earpiece_about)),
        ),
        if (s.voiceOutput == VoiceOutput.EARPIECE) VoiceOutput.EARPIECE else VoiceOutput.SPEAKER,
        { v -> VoiceOutput.save(ctx, v) },
    )
    ChoiceSetting(
        stringResource(R.string.settings_while_talking),
        listOf(
            Choice(WhileTalking.PLAY, stringResource(R.string.settings_while_play)),
            Choice(WhileTalking.QUIETER, stringResource(R.string.settings_while_quieter)),
            Choice(WhileTalking.SILENT, stringResource(R.string.settings_while_silent)),
        ),
        e.whileTalking,
        { v -> EngineAudio.update { it.copy(whileTalking = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.settings_duplex),
        listOf(
            Choice(Duplex.FULL, stringResource(R.string.settings_duplex_full), stringResource(R.string.settings_duplex_full_about)),
            Choice(Duplex.HALF, stringResource(R.string.settings_duplex_half), stringResource(R.string.settings_duplex_half_about)),
        ),
        e.duplex,
        { v -> EngineAudio.update { it.copy(duplex = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.settings_replay_speed),
        listOf(100, 125, 150, 175, 200).map { pct ->
            Choice(pct, if (pct == 100) stringResource(R.string.settings_replay_normal) else stringResource(R.string.settings_replay_faster, (pct / 100.0).toString().trimEnd('0').trimEnd('.')))
        },
        e.replaySpeed,
        { v -> EngineAudio.update { it.copy(replaySpeed = v) } },
    )
    SwitchRow(
        label = stringResource(R.string.settings_hear_yourself),
        checked = e.hearYourself,
        onCheckedChange = { v -> EngineAudio.update { it.copy(hearYourself = v) } },
        description = stringResource(R.string.settings_hear_yourself_about),
    )
}

/** A volume in percent, 0 to [max], in steps of ten, read as its percent. */
@Composable
private fun VolumeSlider(label: String, value: Int, max: Int, set: (Int) -> Unit) {
    Text(label)
    KitSlider(
        value = value.toFloat(),
        onValueChange = { v -> ((v / 10f).roundToInt() * 10).coerceIn(0, max).let { if (it != value) set(it) } },
        range = 0f..max.toFloat(),
        name = label,
        spoken = stringResource(R.string.volume_percent, value),
        steps = max / 10 - 1,
    )
}

private enum class EffectBy { PHONE, HERMOD, NONE }

/** One of the microphone's effects, done by the phone, by Hermod, or not at all. */
@Composable
private fun EffectChoice(
    label: String,
    phoneAbout: String,
    hermodAbout: String,
    phoneHas: Boolean,
    phoneOn: Boolean,
    hermodOn: Boolean,
    set: (phone: Boolean, hermod: Boolean) -> Unit,
) {
    val current = when {
        hermodOn -> EffectBy.HERMOD
        phoneOn && phoneHas -> EffectBy.PHONE
        else -> EffectBy.NONE
    }
    ChoiceSetting(
        label,
        buildList {
            if (phoneHas) add(Choice(EffectBy.PHONE, stringResource(R.string.settings_effect_phone), phoneAbout))
            add(Choice(EffectBy.HERMOD, stringResource(R.string.settings_effect_hermod), hermodAbout))
            add(Choice(EffectBy.NONE, stringResource(R.string.settings_effect_none)))
        },
        current,
        { v -> set(v == EffectBy.PHONE, v == EffectBy.HERMOD) },
    )
}

/** The choices of [ThroughDndDialog], on a page. */
@Composable
private fun ThroughDndChoices() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    Text(stringResource(R.string.dnd_intro))
    ChoiceSetting(
        stringResource(R.string.dnd_choice),
        listOf(
            Choice(ThroughDnd.CALL, stringResource(R.string.dnd_call), stringResource(R.string.dnd_call_about)),
            Choice(ThroughDnd.ALARM, stringResource(R.string.dnd_alarm), stringResource(R.string.dnd_alarm_about)),
            Choice(ThroughDnd.ACCESSIBILITY, stringResource(R.string.dnd_accessibility), stringResource(R.string.dnd_accessibility_about)),
            Choice(ThroughDnd.FOLLOW, stringResource(R.string.dnd_follow), stringResource(R.string.dnd_follow_about)),
        ),
        s.throughDnd,
        { v -> Phone.update(ctx) { it.copy(throughDnd = v) } },
    )
    Text(stringResource(if (VoiceOutput.allowedThroughDnd(ctx)) R.string.dnd_android_allows else R.string.dnd_android_not))
    AndroidNotificationSettingsButton()
}

@Composable
private fun NotificationsPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    SwitchRow(
        label = stringResource(R.string.notifications_messages),
        checked = s.messageNotifications,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(messageNotifications = v) } },
        description = stringResource(R.string.notifications_messages_about),
    )
    Heading(stringResource(R.string.dnd_title))
    ThroughDndChoices()
}

/**
 * Heidrun's accessibility settings that fit a talking app: how messages are read aloud, how
 * Hermod looks, alerts that are seen or felt rather than heard, and touch.
 */
@Composable
private fun AccessibilityPage() {
    val ctx = LocalContext.current
    val p by Phone.settings.collectAsState()
    fun set(change: (PhoneSettings) -> PhoneSettings) = Phone.update(ctx, change)

    Heading(stringResource(R.string.a11y_aloud))
    SwitchRow(
        label = stringResource(R.string.a11y_read_messages),
        checked = p.readMessages,
        onCheckedChange = { v -> set { it.copy(readMessages = v) } },
        description = stringResource(R.string.a11y_read_messages_about),
    )
    ChoiceSetting(
        stringResource(R.string.a11y_read_from),
        listOf(
            Choice(ReadFrom.EVERY, stringResource(R.string.a11y_read_every)),
            Choice(ReadFrom.OPEN, stringResource(R.string.a11y_read_open)),
        ),
        p.readFrom,
        { v -> set { it.copy(readFrom = v) } },
    )
    ChoiceSetting(
        stringResource(R.string.a11y_speak_with),
        listOf(
            Choice(SpeakWith.SCREEN_READER, stringResource(R.string.a11y_speak_screen_reader)),
            Choice(SpeakWith.TTS, stringResource(R.string.a11y_speak_tts), stringResource(R.string.a11y_speak_tts_about)),
        ),
        p.speakWith,
        { v -> set { it.copy(speakWith = v) } },
    )

    Heading(stringResource(R.string.a11y_vision))
    Heading(stringResource(R.string.a11y_theme), style = MaterialTheme.typography.titleSmall)
    RadioGroup(
        listOf(
            Choice(ThemeMode.SYSTEM, stringResource(R.string.a11y_theme_system)),
            Choice(ThemeMode.LIGHT, stringResource(R.string.a11y_theme_light)),
            Choice(ThemeMode.DARK, stringResource(R.string.a11y_theme_dark)),
            Choice(ThemeMode.HIGH_CONTRAST_DARK, stringResource(R.string.a11y_theme_contrast_dark)),
            Choice(ThemeMode.HIGH_CONTRAST_LIGHT, stringResource(R.string.a11y_theme_contrast_light)),
        ),
        p.theme,
        { v -> set { it.copy(theme = v) } },
    )
    SwitchRow(
        label = stringResource(R.string.a11y_readable_font),
        checked = p.readableFont,
        onCheckedChange = { v -> set { it.copy(readableFont = v) } },
        description = stringResource(R.string.a11y_readable_font_about),
    )
    SwitchRow(
        label = stringResource(R.string.a11y_full_strength),
        checked = p.fullStrengthText,
        onCheckedChange = { v -> set { it.copy(fullStrengthText = v) } },
        description = stringResource(R.string.a11y_full_strength_about),
    )
    SwitchRow(
        label = stringResource(R.string.a11y_thick_focus),
        checked = p.thickFocus,
        onCheckedChange = { v -> set { it.copy(thickFocus = v) } },
        description = stringResource(R.string.a11y_thick_focus_about),
    )

    Heading(stringResource(R.string.a11y_hearing))
    SwitchRow(
        label = stringResource(R.string.a11y_flash),
        checked = p.flashScreen,
        onCheckedChange = { v -> set { it.copy(flashScreen = v) } },
        description = stringResource(R.string.a11y_flash_about),
    )
    SwitchRow(
        label = stringResource(R.string.a11y_camera_light),
        checked = p.cameraLight,
        onCheckedChange = { v -> set { it.copy(cameraLight = v) } },
        description = stringResource(R.string.a11y_camera_light_about),
    )

    Heading(stringResource(R.string.a11y_interaction))
    SwitchRow(
        label = stringResource(R.string.a11y_larger_targets),
        checked = p.largerTargets,
        onCheckedChange = { v -> set { it.copy(largerTargets = v) } },
        description = stringResource(R.string.a11y_larger_targets_about),
    )
    SwitchRow(
        label = stringResource(R.string.a11y_keep_screen_on),
        checked = p.keepScreenOn,
        onCheckedChange = { v -> set { it.copy(keepScreenOn = v) } },
        description = stringResource(R.string.a11y_keep_screen_on_about),
    )
}

/** The history kept on this phone. */
@Composable
private fun HistoryPage() {
    Text(stringResource(R.string.history_about))
    KeepMyHistoryFor(Connection.state.collectAsState().value.keep)
    AskFirstButton(
        icon = Icons.Filled.DeleteForever, label = stringResource(R.string.history_clear_all),
        question = stringResource(R.string.history_clear_all_body),
        confirmLabel = stringResource(R.string.clear_button),
        onConfirm = { Connection.clearHistory(null) },
    )
}

/**
 * Keep my history for: the engine's choices within what the server keeps, each named in its
 * words. The server confirms a change, and every device of the account says it.
 */
@Composable
private fun KeepMyHistoryFor(keep: EngineEvent.Keep?) {
    Heading(stringResource(R.string.keep_history))
    if (keep == null) {
        Text(stringResource(R.string.keep_history_logged_out))
        return
    }
    val now = Connection.retentionJson(keep.keep)
    val choices = remember(keep.most) { uniffi.hermod_mobile.keepChoices(Connection.retentionJson(keep.most)) }
    // The choices' JSON is compared as a retention, so key order never matters.
    fun retention(json: String) = runCatching { EngineEvent.json.decodeFromString(Retention.serializer(), json) }.getOrNull()
    val listed = choices.map { Choice(it.keep, it.label) }
    val current = listed.firstOrNull { retention(it.value) == keep.keep }?.value
    ChoiceSetting(
        stringResource(R.string.keep_history),
        // A setting from before the server lowered its most stays shown as it is.
        if (current != null) listed else listed + Choice(now, uniffi.hermod_mobile.keepWords(now, false)),
        current ?: now,
        { v -> if (retention(v) != keep.keep) Connection.setKeep(v) },
    )
    Text(stringResource(R.string.keep_history_about))
}

@Composable
private fun ConnectionPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    Heading(stringResource(R.string.settings_background))

    var askBluetooth by rememberSaveable { mutableStateOf(false) }
    SwitchRow(
        label = stringResource(R.string.settings_start_after_restart),
        checked = s.startAfterRestart,
        onCheckedChange = { v ->
            Phone.update(ctx) { it.copy(startAfterRestart = v) }
            // Turned on: Android 17 mutes voice from a service started at boot without Nearby devices.
            if (v && !hasBluetooth(ctx)) askBluetooth = true
        },
        description = stringResource(R.string.settings_start_after_restart_about),
    )
    if (s.startAfterRestart) BluetoothStatus(askBluetooth) { askBluetooth = true }
    if (askBluetooth) BluetoothAskDialog { askBluetooth = false }
    val unrestricted = rememberUnrestricted()
    Text(stringResource(if (unrestricted) R.string.settings_battery_ok else R.string.settings_battery_not))
    if (!unrestricted) KitButton(icon = Icons.Filled.BatteryChargingFull, label = stringResource(R.string.menu_background_ask), onClick = { requestUnrestricted(ctx) })
    PushSettings()

    Heading(stringResource(R.string.settings_other_devices))
    SwitchRow(
        label = stringResource(R.string.settings_sync_volumes),
        checked = e.syncVolumes,
        onCheckedChange = { v -> EngineAudio.update { it.copy(syncVolumes = v) } },
        description = stringResource(R.string.settings_sync_volumes_about),
    )

    Heading(stringResource(R.string.settings_away))
    SwitchRow(
        label = stringResource(R.string.settings_away_when_idle),
        checked = s.awayWhenIdle,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(awayWhenIdle = v) } },
        description = stringResource(R.string.settings_away_when_idle_about),
    )
    if (s.awayWhenIdle) {
        KitNumberField(
            value = e.awayMinutes,
            range = 1..240,
            onCommit = { v -> EngineAudio.update { it.copy(awayMinutes = v) } },
            label = stringResource(R.string.settings_away_minutes),
        )
    }
}

/** Android's notification settings for Hermod: its channels, sounds and Do Not Disturb. */
@Composable
fun AndroidNotificationSettingsButton() {
    val ctx = LocalContext.current
    KitButton(
        icon = Icons.Filled.Settings, label = stringResource(R.string.dnd_android_settings),
        onClick = {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }
        },
    )
}

/**
 * A choice of microphone or output: Automatic, then each one connected, kept up to date as they
 * come and go. A chosen one that is not connected stays listed, so it can be seen and changed.
 */
@Composable
private fun DeviceChoice(
    label: String,
    automaticAbout: String,
    list: (AudioManager) -> List<SavedDevice>,
    chosen: SavedDevice?,
    aboutOf: @Composable (SavedDevice) -> String?,
    choose: (SavedDevice?) -> Unit,
) {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(AudioManager::class.java) }
    var connected by remember { mutableStateOf(list(audio)) }
    DisposableEffect(audio) {
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) { connected = list(audio) }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) { connected = list(audio) }
        }
        audio.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        onDispose { audio.unregisterAudioDeviceCallback(callback) }
    }
    val choices = buildList<Choice<SavedDevice?>> {
        add(Choice(null, stringResource(R.string.device_automatic), automaticAbout))
        connected.forEach { add(Choice(it, Devices.label(ctx, it), aboutOf(it))) }
        if (chosen != null && chosen !in connected) {
            add(Choice(chosen, stringResource(R.string.device_not_connected, Devices.label(ctx, chosen)), aboutOf(chosen)))
        }
    }
    ChoiceSetting(label, choices, chosen, choose)
}
