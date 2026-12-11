// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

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
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.audio.Haptics
import fail.terrible.dev.heimdall.audio.HeadsetMode
import fail.terrible.dev.heimdall.audio.MicEffects
import fail.terrible.dev.heimdall.audio.VoiceOutput
import fail.terrible.dev.heimdall.engine.ConnectionState
import fail.terrible.dev.heimdall.settings.Background
import fail.terrible.dev.heimdall.settings.EngineAudio
import fail.terrible.dev.heimdall.settings.EngineNoise
import fail.terrible.dev.heimdall.settings.HapticKind
import fail.terrible.dev.heimdall.settings.HapticStrength
import fail.terrible.dev.heimdall.settings.NoiseChoice
import fail.terrible.dev.heimdall.settings.Phone
import fail.terrible.dev.heimdall.settings.ThroughDnd
import fail.terrible.dev.heimdall.settings.WhileTalking
import fail.terrible.dev.heimdall.ui.kit.ButtonStyle
import fail.terrible.dev.heimdall.ui.kit.Choice
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.KitNumberField
import fail.terrible.dev.heimdall.ui.kit.RadioGroup
import fail.terrible.dev.heimdall.ui.kit.SwitchRow

/** The settings' pages, listed in this order. */
enum class SettingsPage(val title: Int) {
    ACCOUNT(R.string.settings_account),
    TALKING(R.string.settings_talking),
    AUDIO(R.string.settings_audio),
    SOUNDS(R.string.settings_sounds),
    NOTIFICATIONS(R.string.settings_notifications),
    BACKGROUND(R.string.settings_background),
}

/**
 * Settings, as Heidrun's: a list of pages, each opening on its own, with Back returning to the
 * list. Each row is one focus stop, with real switch and choice semantics, from the kit.
 */
@Composable
fun SettingsScreen(state: ConnectionState, onBack: () -> Unit) {
    var page by rememberSaveable { mutableStateOf<SettingsPage?>(null) }
    BackHandler { if (page != null) page = null else onBack() }
    LaunchedEffect(Unit) { EngineAudio.load() }
    Scaffold { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KitButton(label = stringResource(R.string.back), style = ButtonStyle.TEXT, onClick = { if (page != null) page = null else onBack() })
            val shown = page
            Heading(stringResource(shown?.title ?: R.string.settings_title), style = MaterialTheme.typography.headlineSmall)
            when (shown) {
                null -> SettingsPage.entries.forEach { p ->
                    KitButton(label = stringResource(p.title), onClick = { page = p }, style = ButtonStyle.TONAL)
                }
                SettingsPage.ACCOUNT -> AccountPage(state)
                SettingsPage.TALKING -> TalkingPage()
                SettingsPage.AUDIO -> AudioPage()
                SettingsPage.SOUNDS -> SoundsPage()
                SettingsPage.NOTIFICATIONS -> NotificationsPage()
                SettingsPage.BACKGROUND -> BackgroundPage()
            }
        }
    }
}

@Composable
private fun TalkingPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    Heading(stringResource(R.string.settings_talk_button))
    RadioGroup(
        listOf(
            Choice(false, stringResource(R.string.settings_hold_to_talk), stringResource(R.string.settings_hold_to_talk_about)),
            Choice(true, stringResource(R.string.settings_press_to_start), stringResource(R.string.settings_press_to_start_about)),
        ),
        s.pressToStart,
        { v -> Phone.update(ctx) { it.copy(pressToStart = v) } },
    )
    Heading(stringResource(R.string.settings_headset_button))
    RadioGroup(
        listOf(
            Choice(HeadsetMode.OFF, stringResource(R.string.settings_headset_off), stringResource(R.string.settings_headset_off_about)),
            Choice(HeadsetMode.TOGGLE, stringResource(R.string.settings_headset_toggle), stringResource(R.string.settings_headset_toggle_about)),
            Choice(HeadsetMode.HOLD, stringResource(R.string.settings_headset_hold), stringResource(R.string.settings_headset_hold_about)),
        ),
        s.headset,
        { v -> Phone.update(ctx) { it.copy(headset = v) } },
    )
    Heading(stringResource(R.string.settings_voice_plays))
    var output by remember { mutableStateOf(VoiceOutput.saved(ctx)) }
    RadioGroup(
        listOf(
            Choice(VoiceOutput.SPEAKER, stringResource(R.string.settings_output_speaker), stringResource(R.string.settings_output_speaker_about)),
            Choice(VoiceOutput.EARPIECE, stringResource(R.string.settings_output_earpiece), stringResource(R.string.settings_output_earpiece_about)),
        ),
        output,
        { output = it; VoiceOutput.save(ctx, it) },
    )
}

@Composable
private fun AudioPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    Heading(stringResource(R.string.settings_noise))
    val noiseChoices = buildList {
        add(Choice(NoiseChoice.HEIMDALL, stringResource(R.string.settings_noise_heimdall), stringResource(R.string.settings_noise_heimdall_about)))
        if (MicEffects.phoneSuppressor()) {
            add(Choice(NoiseChoice.PHONE, stringResource(R.string.settings_noise_phone), stringResource(R.string.settings_noise_phone_about)))
        }
        add(Choice(NoiseChoice.NONE, stringResource(R.string.settings_noise_none)))
    }
    RadioGroup(noiseChoices, s.noise, { v ->
        Phone.update(ctx) { it.copy(noise = v) }
        // Never both: Heimdall's is on only when chosen, at medium unless a strength was chosen.
        EngineAudio.update { a ->
            a.copy(noise = if (v == NoiseChoice.HEIMDALL) a.noise.takeIf { it != EngineNoise.OFF } ?: EngineNoise.MEDIUM else EngineNoise.OFF)
        }
    })
    if (s.noise == NoiseChoice.HEIMDALL) {
        Heading(stringResource(R.string.settings_noise_strength))
        RadioGroup(
            listOf(
                Choice(EngineNoise.LOW, stringResource(R.string.settings_noise_low), stringResource(R.string.settings_noise_low_about)),
                Choice(EngineNoise.MEDIUM, stringResource(R.string.settings_noise_medium), stringResource(R.string.settings_noise_medium_about)),
                Choice(EngineNoise.HIGH, stringResource(R.string.settings_noise_high), stringResource(R.string.settings_noise_high_about)),
            ),
            e.noise,
            { v -> EngineAudio.update { it.copy(noise = v) } },
        )
    }
    SwitchRow(
        label = stringResource(R.string.settings_echo),
        checked = s.echoCanceller,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(echoCanceller = v) } },
        description = stringResource(R.string.settings_echo_about),
    )
    SwitchRow(
        label = stringResource(R.string.settings_gain),
        checked = s.autoGain,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(autoGain = v) } },
        description = stringResource(R.string.settings_gain_about),
    )
    Heading(stringResource(R.string.settings_while_talking))
    RadioGroup(
        listOf(
            Choice(WhileTalking.PLAY, stringResource(R.string.settings_while_play)),
            Choice(WhileTalking.QUIETER, stringResource(R.string.settings_while_quieter)),
            Choice(WhileTalking.SILENT, stringResource(R.string.settings_while_silent)),
        ),
        e.whileTalking,
        { v -> EngineAudio.update { it.copy(whileTalking = v) } },
    )
    SwitchRow(
        label = stringResource(R.string.settings_hear_yourself),
        checked = e.hearYourself,
        onCheckedChange = { v -> EngineAudio.update { it.copy(hearYourself = v) } },
        description = stringResource(R.string.settings_hear_yourself_about),
    )
    Heading(stringResource(R.string.dnd_title))
    ThroughDndChoices()
}

/** The choices of [ThroughDndDialog], on a page. */
@Composable
private fun ThroughDndChoices() {
    val ctx = LocalContext.current
    var choice by remember { mutableStateOf(Background.throughDnd(ctx)) }
    Text(stringResource(R.string.dnd_intro))
    RadioGroup(
        listOf(
            Choice(ThroughDnd.CALL, stringResource(R.string.dnd_call), stringResource(R.string.dnd_call_about)),
            Choice(ThroughDnd.ALARM, stringResource(R.string.dnd_alarm), stringResource(R.string.dnd_alarm_about)),
            Choice(ThroughDnd.ACCESSIBILITY, stringResource(R.string.dnd_accessibility), stringResource(R.string.dnd_accessibility_about)),
            Choice(ThroughDnd.FOLLOW, stringResource(R.string.dnd_follow), stringResource(R.string.dnd_follow_about)),
        ),
        choice,
        { choice = it; Background.setThroughDnd(ctx, it) },
    )
    Text(stringResource(if (VoiceOutput.allowedThroughDnd(ctx)) R.string.dnd_android_allows else R.string.dnd_android_not))
    AndroidNotificationSettingsButton()
}

@Composable
private fun SoundsPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    val sounds = remember { uniffi.heimdall_mobile.sounds() }
    KitNumberField(
        value = e.soundsVolume,
        range = 0..100,
        onCommit = { v -> EngineAudio.update { it.copy(soundsVolume = v) } },
        label = stringResource(R.string.settings_sounds_volume),
        hint = stringResource(R.string.settings_sounds_volume_about),
    )
    Heading(stringResource(R.string.settings_vibration))
    SwitchRow(
        label = stringResource(R.string.settings_vibrate),
        checked = s.haptics,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(haptics = v) } },
        description = stringResource(R.string.settings_vibrate_about),
    )
    if (s.haptics) {
        Heading(stringResource(R.string.settings_vibration_kind))
        RadioGroup(
            listOf(
                Choice(HapticKind.EFFECTS, stringResource(R.string.settings_haptic_effects), stringResource(R.string.settings_haptic_effects_about)),
                Choice(HapticKind.PULSES, stringResource(R.string.settings_haptic_pulses), stringResource(R.string.settings_haptic_pulses_about)),
                Choice(HapticKind.ON_OFF, stringResource(R.string.settings_haptic_on_off), stringResource(R.string.settings_haptic_on_off_about)),
            ),
            s.hapticKind,
            { v -> Phone.update(ctx) { it.copy(hapticKind = v) } },
        )
        Heading(stringResource(R.string.settings_vibration_strength))
        RadioGroup(
            listOf(
                Choice(HapticStrength.LOW, stringResource(R.string.settings_strength_low)),
                Choice(HapticStrength.MEDIUM, stringResource(R.string.settings_strength_medium)),
                Choice(HapticStrength.HIGH, stringResource(R.string.settings_strength_high)),
            ),
            s.hapticStrength,
            { v -> Phone.update(ctx) { it.copy(hapticStrength = v) } },
        )
        SwitchRow(
            label = stringResource(R.string.settings_vibrate_silent),
            checked = s.vibrateWhenSilent,
            onCheckedChange = { v -> Phone.update(ctx) { it.copy(vibrateWhenSilent = v) } },
        )
    }
    Heading(stringResource(R.string.settings_each_sound))
    for (sound in sounds) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SwitchRow(
                label = sound.about,
                checked = sound.name !in e.soundsOff,
                onCheckedChange = { on ->
                    EngineAudio.update { a -> a.copy(soundsOff = if (on) a.soundsOff - sound.name else a.soundsOff + sound.name) }
                },
                modifier = Modifier.weight(1f),
            )
            if (s.haptics) {
                KitButton(
                    label = stringResource(R.string.settings_feel),
                    description = stringResource(R.string.settings_feel_sound, sound.about),
                    onClick = { Haptics.feel(ctx, sound.name) },
                    style = ButtonStyle.TEXT,
                    compact = true,
                )
            }
        }
    }
}

@Composable
private fun NotificationsPage() {
    val ctx = LocalContext.current
    var messages by remember { mutableStateOf(Background.messageNotifications(ctx)) }
    SwitchRow(
        label = stringResource(R.string.notifications_messages),
        checked = messages,
        onCheckedChange = { messages = it; Background.setMessageNotifications(ctx, it) },
        description = stringResource(R.string.notifications_messages_about),
    )
    AndroidNotificationSettingsButton()
}

@Composable
private fun BackgroundPage() {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    var restart by remember { mutableStateOf(Background.startAfterRestart(ctx)) }
    SwitchRow(
        label = stringResource(R.string.settings_start_after_restart),
        checked = restart,
        onCheckedChange = { restart = it; Background.setStartAfterRestart(ctx, it) },
        description = stringResource(R.string.settings_start_after_restart_about),
    )
    val unrestricted = rememberUnrestricted()
    Text(stringResource(if (unrestricted) R.string.settings_battery_ok else R.string.settings_battery_not))
    if (!unrestricted) KitButton(label = stringResource(R.string.menu_background_ask), onClick = { requestUnrestricted(ctx) })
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
    PushSettings()
}

/** Android's notification settings for Heimdall: its channels, sounds and Do Not Disturb. */
@Composable
fun AndroidNotificationSettingsButton() {
    val ctx = LocalContext.current
    KitButton(
        label = stringResource(R.string.dnd_android_settings),
        onClick = {
            runCatching {
                ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
            }
        },
    )
}
