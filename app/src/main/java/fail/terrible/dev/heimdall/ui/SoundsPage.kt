/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 Heidrun contributors
* Copyright (C) 2026 Heimdall contributors
*
* Copied from Heidrun for Heimdall: the Sounds settings page, laid out as Heidrun's (SoundThemePicker, AllOnOffButtons and SoundRow); see the commit history for other changes.
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package fail.terrible.dev.heimdall.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Add
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.IntentCompat
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.audio.HEIMDALL_THEME
import fail.terrible.dev.heimdall.audio.Haptics
import fail.terrible.dev.heimdall.audio.SoundTheme
import fail.terrible.dev.heimdall.audio.ThemeInstall
import fail.terrible.dev.heimdall.audio.forgetSoundFeels
import fail.terrible.dev.heimdall.audio.forgetThemes
import fail.terrible.dev.heimdall.audio.installThemeZip
import fail.terrible.dev.heimdall.audio.installedThemes
import fail.terrible.dev.heimdall.audio.removeTheme
import fail.terrible.dev.heimdall.settings.EngineAudio
import fail.terrible.dev.heimdall.settings.HapticKind
import fail.terrible.dev.heimdall.settings.HapticStrength
import fail.terrible.dev.heimdall.settings.Phone
import fail.terrible.dev.heimdall.ui.kit.ChoicePicker
import fail.terrible.dev.heimdall.ui.kit.ConfirmDialog
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.MenuButton
import fail.terrible.dev.heimdall.ui.kit.RemoteSafeSlider
import fail.terrible.dev.heimdall.ui.kit.SwitchRow
import fail.terrible.dev.heimdall.ui.kit.LocalFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uniffi.heimdall_mobile.SoundInfo
import java.io.File
import kotlin.math.roundToInt

/**
 * Sounds: the theme, how loud, vibration, then each sound with a switch for its sound and one for
 * its vibration, and Feel, Play and Change.
 */
@Composable
internal fun SoundsPage(open: (SettingsPage) -> Unit) {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    // Read again when the theme or a sound's file changes, for which sounds are the theme's own.
    var changes by remember { mutableIntStateOf(0) }
    val sounds = remember(changes) { uniffi.heimdall_mobile.sounds() }
    val changed: () -> Unit = { forgetThemes(); changes++ }

    SoundStylePicker(changes, changed)
    SoundThemePicker(changes, changed)
    // As Heidrun's: a slider in tens, its value read as a percentage.
    Column(Modifier.fillMaxWidth()) {
        val volumeLabel = stringResource(R.string.settings_sounds_volume)
        Text(volumeLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.clearAndSetSemantics {})
        RemoteSafeSlider(
            value = e.soundsVolume.toFloat(),
            onValueChange = { v ->
                val tens = ((v / 10f).roundToInt() * 10).coerceIn(0, 100)
                if (tens != e.soundsVolume) EngineAudio.update { it.copy(soundsVolume = tens) }
            },
            range = 0f..100f,
            step = 10f,
            name = volumeLabel,
            spoken = stringResource(R.string.volume_percent, e.soundsVolume),
            steps = 9,
        )
        Text(stringResource(R.string.settings_sounds_volume_about), style = MaterialTheme.typography.bodySmall)
    }

    Heading(stringResource(R.string.settings_vibration))
    SwitchRow(
        label = stringResource(R.string.settings_vibrate),
        checked = s.haptics,
        onCheckedChange = { v -> Phone.update(ctx) { it.copy(haptics = v) } },
        description = stringResource(R.string.settings_vibrate_about),
        reveals = true,
    )
    if (s.haptics) {
        // Drop-downs, as Heidrun's: what each kind is, said under it.
        Column(Modifier.fillMaxWidth()) {
            ChoicePicker(
                label = stringResource(R.string.settings_vibration_kind),
                choices = listOf(
                    HapticKind.EFFECTS to stringResource(R.string.settings_haptic_effects),
                    HapticKind.PULSES to stringResource(R.string.settings_haptic_pulses),
                    HapticKind.ON_OFF to stringResource(R.string.settings_haptic_on_off),
                ),
                current = s.hapticKind,
            ) { v -> Phone.update(ctx) { it.copy(hapticKind = v) } }
            Text(
                stringResource(when (s.hapticKind) {
                    HapticKind.EFFECTS -> R.string.settings_haptic_effects_about
                    HapticKind.PULSES -> R.string.settings_haptic_pulses_about
                    HapticKind.ON_OFF -> R.string.settings_haptic_on_off_about
                }),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        ChoicePicker(
            label = stringResource(R.string.settings_vibration_strength),
            choices = listOf(
                HapticStrength.LOW to stringResource(R.string.settings_strength_low),
                HapticStrength.MEDIUM to stringResource(R.string.settings_strength_medium),
                HapticStrength.HIGH to stringResource(R.string.settings_strength_high),
            ),
            current = s.hapticStrength,
        ) { v -> Phone.update(ctx) { it.copy(hapticStrength = v) } }
        SwitchRow(
            label = stringResource(R.string.settings_vibrate_silent),
            checked = s.vibrateWhenSilent,
            onCheckedChange = { v -> Phone.update(ctx) { it.copy(vibrateWhenSilent = v) } },
        )
    }

    Heading(stringResource(R.string.settings_each_sound))
    for (page in SOUND_GROUPS.keys) SoundGroupButton(page, soundsIn(page, sounds), e.soundsOff, s.haptics, s.hapticsOff, open)
}

/** Each kind of sound's page, by the engine's names for its sounds. */
private val SOUND_GROUPS: Map<SettingsPage, List<String>> = linkedMapOf(
    SettingsPage.SOUNDS_TALKING to listOf("granted", "own_end", "busy", "incoming_start", "incoming_end", "cut_off", "time_warning", "missed", "deafened", "undeafened", "channel_changed"),
    SettingsPage.SOUNDS_CONNECTION to listOf("connected", "connection_lost", "contact_online", "contact_offline", "keys_changed"),
    SettingsPage.SOUNDS_MESSAGES to listOf("message", "reply", "message_sent", "reaction", "nudge", "contact_request", "invitation", "announcement"),
)

/** [page]'s sounds, in the engine's order; the last page also has any sound no page names. */
private fun soundsIn(page: SettingsPage, sounds: List<SoundInfo>): List<SoundInfo> {
    val named = SOUND_GROUPS.values.flatten().toSet()
    val last = SOUND_GROUPS.keys.last()
    return sounds.filter { it.name in SOUND_GROUPS.getValue(page) || (page == last && it.name !in named) }
}

/**
 * A kind of sound's button, saying how many of its sounds and vibrations are on. Its All on and
 * All off are actions too, so a screen reader can switch them without opening it.
 */
@Composable
private fun SoundGroupButton(
    page: SettingsPage,
    sounds: List<SoundInfo>,
    soundsOff: Set<String>,
    haptics: Boolean,
    hapticsOff: Set<String>,
    open: (SettingsPage) -> Unit,
) {
    val ctx = LocalContext.current
    val tell = LocalFeedback.current
    val names = sounds.map { it.name }.toSet()
    val title = stringResource(page.title)
    val counts = listOfNotNull(
        stringResource(R.string.settings_sounds_on_count, names.count { it !in soundsOff }, names.size),
        if (haptics) stringResource(R.string.settings_vibrations_on_count, names.count { it !in hapticsOff }, names.size) else null,
    ).joinToString("; ")
    val actions = listOfNotNull(
        stringResource(R.string.settings_all_sounds_on) to { EngineAudio.update { it.copy(soundsOff = it.soundsOff - names) } },
        stringResource(R.string.settings_all_sounds_off) to { EngineAudio.update { it.copy(soundsOff = it.soundsOff + names) } },
        if (haptics) stringResource(R.string.settings_all_vibrations_on) to { Phone.update(ctx) { it.copy(hapticsOff = it.hapticsOff - names) } } else null,
        if (haptics) stringResource(R.string.settings_all_vibrations_off) to { Phone.update(ctx) { it.copy(hapticsOff = it.hapticsOff + names) } } else null,
    )
    Column(Modifier.fillMaxWidth()) {
        KitButton(
            label = title,
            onClick = { open(page) },
            description = "$title, $counts",
            modifier = rememberReturnFocus(page).semantics {
                customActions = actions.map { (label, act) -> CustomAccessibilityAction(label) { tell(label); act(); true } }
            },
        )
        // Read with the button, so not again on its own.
        Text(counts, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** One kind of sound's page: its own All on and All off, then each sound. */
@Composable
internal fun SoundGroupPage(page: SettingsPage) {
    val ctx = LocalContext.current
    val s by Phone.settings.collectAsState()
    val e by EngineAudio.settings.collectAsState()
    var changes by remember { mutableIntStateOf(0) }
    val sounds = remember(changes) { soundsIn(page, uniffi.heimdall_mobile.sounds()) }
    val changed: () -> Unit = { forgetThemes(); changes++ }
    val names = sounds.map { it.name }.toSet()
    AllOnOffButtons(
        onLabel = stringResource(R.string.settings_all_sounds_on),
        offLabel = stringResource(R.string.settings_all_sounds_off),
        onAll = { EngineAudio.update { it.copy(soundsOff = it.soundsOff - names) } },
        offAll = { EngineAudio.update { it.copy(soundsOff = it.soundsOff + names) } },
    )
    if (s.haptics) {
        AllOnOffButtons(
            onLabel = stringResource(R.string.settings_all_vibrations_on),
            offLabel = stringResource(R.string.settings_all_vibrations_off),
            onAll = { Phone.update(ctx) { it.copy(hapticsOff = it.hapticsOff - names) } },
            offAll = { Phone.update(ctx) { it.copy(hapticsOff = it.hapticsOff + names) } },
        )
    }
    for (sound in sounds) {
        key(sound.name) {
            SoundRow(sound, soundOn = sound.name !in e.soundsOff, haptics = s.haptics,
                vibrationOn = sound.name !in s.hapticsOff, changed = changed)
        }
    }
}

/**
 * The sound theme: Heimdall's own or one added from a zip, by name and author, with how much of
 * it is its own; Add a theme, and Remove for an added one. Each says what it did.
 */
/** The style of the built-in sounds, from the engine: a radio's, soft or classic beeps. */
@Composable
private fun SoundStylePicker(changes: Int, changed: () -> Unit) {
    val tell = LocalFeedback.current
    val styles = remember { uniffi.heimdall_mobile.soundStyles() }
    val current = remember(changes) { uniffi.heimdall_mobile.soundStyle() }
    Column(Modifier.fillMaxWidth()) {
        ChoicePicker(
            label = stringResource(R.string.sound_style),
            choices = styles.map { it.name to it.label },
            current = current,
        ) { v ->
            // It plays its "You can talk", to hear it.
            val problem = uniffi.heimdall_mobile.chooseSoundStyle(v)
            forgetSoundFeels()
            changed()
            if (problem != null) tell(problem)
        }
        styles.firstOrNull { it.name == current }?.let {
            Text(it.about, style = MaterialTheme.typography.bodySmall)
        }
        Text(stringResource(R.string.sound_style_about), style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundThemePicker(changes: Int, changed: () -> Unit) {
    val ctx = LocalContext.current
    val res = LocalResources.current
    val tell = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val themes = remember(changes) { installedThemes(ctx) }
    // A theme no longer installed is Heimdall's own, as the engine plays then.
    val current = remember(changes) { uniffi.heimdall_mobile.soundPack() }?.let { id -> themes.firstOrNull { it.id == id } }
    var removing by remember { mutableStateOf<SoundTheme?>(null) }
    val total = remember { uniffi.heimdall_mobile.sounds().size }
    fun label(t: SoundTheme) =
        if (t.info.author.isEmpty()) t.info.name else res.getString(R.string.sound_theme_by, t.info.name, t.info.author)
    fun use(id: String) {
        val problems = uniffi.heimdall_mobile.chooseSoundPack(id.ifEmpty { null })
        changed()
        if (problems.isNotEmpty()) tell(res.getString(R.string.sound_theme_problems, problems.joinToString("; ")))
    }
    val zipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching { installThemeZip(ctx, uri) }.getOrDefault(ThemeInstall.NoSounds)
            }
            when (r) {
                is ThemeInstall.Added -> {
                    forgetThemes()
                    use(r.theme.id)
                    tell(res.getString(R.string.sound_theme_added, label(r.theme), r.theme.sounds.size))
                }
                ThemeInstall.NoInfo -> tell(res.getString(R.string.sound_theme_no_info))
                ThemeInstall.NoSounds -> tell(res.getString(R.string.sound_theme_none))
            }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        ChoicePicker(
            label = stringResource(R.string.sound_theme),
            choices = listOf(HEIMDALL_THEME to stringResource(R.string.sound_theme_heimdall)) + themes.map { it.id to label(it) },
            current = current?.id ?: HEIMDALL_THEME,
        ) { v -> use(v) }
        Text(
            if (current == null) stringResource(R.string.sound_theme_heimdall_about)
            else listOfNotNull(
                current.info.description,
                stringResource(R.string.sound_theme_coverage, current.sounds.size, total),
            ).joinToString(" "),
            style = MaterialTheme.typography.bodySmall,
        )
        Text(stringResource(R.string.sound_theme_about), style = MaterialTheme.typography.bodySmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KitButton(icon = Icons.Filled.Add, label = stringResource(R.string.sound_theme_add), onClick = {
                zipPicker.launch(arrayOf("application/zip", "application/x-zip-compressed"))
            })
            if (current != null) KitButton(icon = Icons.Filled.Delete, label = stringResource(R.string.sound_theme_remove), onClick = { removing = current })
        }
    }
    removing?.let { t ->
        ConfirmDialog(
            title = stringResource(R.string.sound_theme_remove_title, label(t)),
            body = stringResource(R.string.sound_theme_remove_body),
            confirmLabel = stringResource(R.string.sound_theme_remove),
            onConfirm = {
                removing = null
                use(HEIMDALL_THEME)
                removeTheme(ctx, t.id)
                changed()
                tell(res.getString(R.string.sound_theme_removed, label(t)))
            },
            onDismiss = { removing = null },
        )
    }
}

/**
 * Turns a set of switches on or off at once. Each says what it did, since the switches it changes
 * are further down, out of sight and away from focus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AllOnOffButtons(onLabel: String, offLabel: String, onAll: () -> Unit, offAll: () -> Unit) {
    val tell = LocalFeedback.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        KitButton(label = onLabel, onClick = { tell(onLabel); onAll() })
        KitButton(label = offLabel, onClick = { tell(offLabel); offAll() })
    }
}

/**
 * One sound: a switch for its sound and one for its vibration, so it can vibrate without a sound,
 * then Feel, Play and Change, which are actions on its switches too, so a screen reader needn't
 * move to them.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SoundRow(sound: SoundInfo, soundOn: Boolean, haptics: Boolean, vibrationOn: Boolean, changed: () -> Unit) {
    val ctx = LocalContext.current
    val res = LocalResources.current
    val tell = LocalFeedback.current
    val scope = rememberCoroutineScope()
    val label = sound.about
    fun setFile(uri: Uri) = scope.launch {
        val problem = withContext(Dispatchers.IO) { useSoundFile(ctx, sound.name, uri) }
        changed()
        tell(problem?.let { res.getString(R.string.sound_change_failed, it) } ?: res.getString(R.string.sound_changed, label))
    }
    fun useBuiltIn() {
        val problem = uniffi.heimdall_mobile.useBuiltInSound(sound.name)
        changed()
        tell(problem?.let { res.getString(R.string.sound_change_failed, it) } ?: res.getString(R.string.sound_built_in_now, label))
    }
    val androidPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.let { IntentCompat.getParcelableExtra(it, RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java) }
        if (r.resultCode == Activity.RESULT_OK && uri != null) setFile(uri)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) setFile(uri) }
    fun pickAndroidSound() = androidPicker.launch(Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, label)
    })
    fun pickFile() = filePicker.launch(arrayOf("audio/*"))
    // The sound and, with vibration on, how it is felt, together.
    val preview = {
        uniffi.heimdall_mobile.previewSound(sound.name)
        if (haptics) Haptics.feel(ctx, sound.name)
    }
    val previewAction = stringResource(R.string.sound_preview)
    val androidAction = stringResource(R.string.sound_action_android)
    val fileAction = stringResource(R.string.sound_action_file)
    val resetAction = stringResource(R.string.sound_action_reset)
    val actions = Modifier.semantics {
        customActions = listOfNotNull(
            CustomAccessibilityAction(previewAction) { preview(); true },
            CustomAccessibilityAction(androidAction) { pickAndroidSound(); true },
            CustomAccessibilityAction(fileAction) { pickFile(); true },
            if (sound.own) CustomAccessibilityAction(resetAction) { useBuiltIn(); true } else null,
        )
    }
    Column(Modifier.fillMaxWidth()) {
        SwitchRow(
            label = label,
            checked = soundOn,
            onCheckedChange = { on -> EngineAudio.update { a -> a.copy(soundsOff = if (on) a.soundsOff - sound.name else a.soundsOff + sound.name) } },
            modifier = actions,
        )
        if (haptics) {
            SwitchRow(
                label = stringResource(R.string.settings_vibration_for, label),
                checked = vibrationOn,
                onCheckedChange = { on -> Phone.update(ctx) { p -> p.copy(hapticsOff = if (on) p.hapticsOff - sound.name else p.hapticsOff + sound.name) } },
                modifier = actions,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KitButton(label = previewAction, onClick = preview, description = stringResource(R.string.sound_preview_named, label))
            MenuButton(label = stringResource(R.string.sound_change), description = stringResource(R.string.sound_change_named, label)) { close ->
                DropdownMenuItem(text = { Text(stringResource(R.string.sound_android)) }, onClick = { close(); pickAndroidSound() })
                DropdownMenuItem(text = { Text(stringResource(R.string.sound_file)) }, onClick = { close(); pickFile() })
                if (sound.own) DropdownMenuItem(text = { Text(stringResource(R.string.sound_reset)) }, onClick = { close(); useBuiltIn() })
            }
            if (sound.own) Text(stringResource(R.string.sound_own), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/**
 * Copies the sound at [uri] to a file the engine can read, named for its kind, and makes it the
 * theme's sound [name]. Returns what went wrong, or null.
 */
private fun useSoundFile(context: Context, name: String, uri: Uri): String? {
    val ext = context.contentResolver.getType(uri)
        ?.let { MimeTypeMap.getSingleton().getExtensionFromMimeType(it) }
        ?.let { if (it == "oga") "ogg" else it }
        ?: uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
        ?: ""
    val file = File(context.cacheDir, "sound.$ext")
    return try {
        context.contentResolver.openInputStream(uri)?.use { input -> file.outputStream().use { input.copyTo(it) } }
            ?: return context.getString(R.string.sound_unreadable)
        uniffi.heimdall_mobile.setSoundFile(name, file.path)
    } finally {
        file.delete()
    }
}
