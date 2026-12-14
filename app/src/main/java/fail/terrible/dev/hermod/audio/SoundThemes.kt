/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 Heidrun contributors
* Copyright (C) 2026 Heimdall contributors
*
* Copied from Heidrun for Heimdall: sound themes, installed as the engine's sound packs; see the commit history for other changes.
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

package fail.terrible.dev.heimdall.audio

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.Locale
import java.util.zip.ZipInputStream

// Sound themes: a zip of sounds named for Heimdall's events, with a theme.txt saying its name and who
// made it, installed as one of the engine's sound packs, a folder of its sounds folder, which the
// engine plays. Heimdall's own sounds are the built-in theme, and a sound a theme has no file for
// plays Heimdall's. A sound set with Change goes into the theme's folder.

/** The built-in theme, Heimdall's own sounds. */
const val HEIMDALL_THEME = ""

/** The audio files a theme may hold. */
private val THEME_EXTENSIONS = setOf("wav", "ogg", "mp3", "flac")

/** The file in a theme's zip that names it. */
private const val THEME_INFO = "theme.txt"

/**
 * The file name, without its extension, of each sound in a theme: the engine's names for its
 * sounds (granted, incoming_start and so on), which a theme's files must be named exactly.
 */
internal val THEME_FILE_NAMES: Set<String> by lazy { uniffi.heimdall_mobile.sounds().map { it.name }.toSet() }

/** The sound [fileName] is for in a theme, or null when it isn't one of [THEME_FILE_NAMES]. */
internal fun soundForThemeFile(fileName: String): String? {
    // The extension in any case, as some recorders write .WAV.
    if (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) !in THEME_EXTENSIONS) return null
    return fileName.substringBeforeLast('.').lowercase(Locale.ROOT).takeIf { it in THEME_FILE_NAMES }
}

/** Which of [fileNames] a theme sets each sound to, by setting name; the first wins for a sound named twice. */
internal fun themeSoundMatches(fileNames: List<String>): Map<String, String> {
    val out = LinkedHashMap<String, String>()
    for (name in fileNames) {
        val sound = soundForThemeFile(name) ?: continue
        out.putIfAbsent(sound, name)
    }
    return out
}

/** What a theme.txt says. Name and Author are required, so every theme says whose it is; Description is a short line. */
data class ThemeInfo(val name: String, val author: String, val description: String? = null)

/**
 * Reads a theme.txt: "Name: Retro Beeps" and "Author: Jane Doe" lines, and an optional
 * "Description:", in any case, with = for : too. Null without both a name and an author.
 */
internal fun parseThemeInfo(text: String): ThemeInfo? {
    val fields = HashMap<String, String>()
    for (line in text.removePrefix("\uFEFF").lineSequence()) {
        val at = line.indexOfFirst { it == ':' || it == '=' }
        if (at <= 0) continue
        val value = line.substring(at + 1).trim()
        if (value.isNotEmpty()) fields.putIfAbsent(line.substring(0, at).trim().lowercase(Locale.ROOT), value)
    }
    val name = fields["name"] ?: return null
    val author = fields["author"] ?: return null
    return ThemeInfo(name.take(80), author.take(80), fields["description"]?.take(200))
}

/** An installed theme: its folder, as its id; what its theme.txt says; and its sounds, setting name to file name. */
data class SoundTheme(val id: String, val info: ThemeInfo, val sounds: Map<String, String>)

/** What adding a theme came to. */
sealed interface ThemeInstall {
    data class Added(val theme: SoundTheme) : ThemeInstall
    /** No theme.txt with both a name and an author. */
    data object NoInfo : ThemeInstall
    /** No sound named as one of Heimdall's. */
    data object NoSounds : ThemeInstall
}

private fun themesDir(@Suppress("UNUSED_PARAMETER") context: Context) =
    File(uniffi.heimdall_mobile.soundPacksDir() ?: error("no data folder for sound themes"))

/** The installed themes, read once and kept until one is added or removed. */
@Volatile private var themeCache: List<SoundTheme>? = null

/** Reads the themes again, as after a sound is changed and its pack made. */
internal fun forgetThemes() {
    themeCache = null
}

/** The themes added, by name, read from their folders. */
internal fun installedThemes(context: Context): List<SoundTheme> = themeCache ?: run {
    // The engine's list of packs, so the app shows the packs the engine can play.
    val root = themesDir(context)
    uniffi.heimdall_mobile.soundPacks().map { File(root, it) }.map { dir ->
        // A pack with no theme.txt, as one made by changing a sound, is named by its folder.
        val info = runCatching { parseThemeInfo(File(dir, THEME_INFO).readText()) }.getOrNull() ?: ThemeInfo(dir.name, "")
        SoundTheme(dir.name, info, themeSoundMatches(dir.list().orEmpty().sorted()))
    }.sortedBy { it.info.name.lowercase(Locale.ROOT) }.also { themeCache = it }
}

/** Largest sound taken from a zip, and largest theme. */
private const val ZIP_SOUND_MAX_BYTES = 5L * 1024 * 1024
private const val ZIP_THEME_MAX_BYTES = 50L * 1024 * 1024

/**
 * Adds the theme a zip holds, copying its sounds and theme.txt into a new sound pack. Only
 * the file names are used, never the zip's paths. A theme with the same name and author as one
 * added before replaces it, as an update; each is given a new folder, so sounds loaded from the
 * old one aren't taken for the new.
 */
internal fun installThemeZip(context: Context, zip: Uri): ThemeInstall {
    val root = themesDir(context).also { it.mkdirs() }
    val incoming = File(root.parentFile, "incoming")
    incoming.deleteRecursively()
    incoming.mkdirs()
    val written = mutableListOf<String>()
    var infoText: String? = null
    var total = 0L
    context.contentResolver.openInputStream(zip)?.use { input ->
        ZipInputStream(input).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val name = e.name.substringAfterLast('/').substringAfterLast('\\')
                if (e.isDirectory) continue
                if (name.equals(THEME_INFO, ignoreCase = true)) {
                    if (infoText == null) infoText = String(z.readNBytesCompat(64 * 1024), Charsets.UTF_8)
                    continue
                }
                if (soundForThemeFile(name) == null || name in written) continue
                val out = File(incoming, name)
                var size = 0L
                out.outputStream().use { o ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = z.read(buf)
                        if (n < 0) break
                        size += n
                        if (size > ZIP_SOUND_MAX_BYTES || total + size > ZIP_THEME_MAX_BYTES) break
                        o.write(buf, 0, n)
                    }
                }
                if (size > ZIP_SOUND_MAX_BYTES || total + size > ZIP_THEME_MAX_BYTES) { out.delete(); continue }
                total += size
                written += name
            }
        }
    }
    val info = infoText?.let(::parseThemeInfo)
    val sounds = themeSoundMatches(written)
    if (info == null || sounds.isEmpty()) {
        incoming.deleteRecursively()
        return if (info == null) ThemeInstall.NoInfo else ThemeInstall.NoSounds
    }
    File(incoming, THEME_INFO).writeText(infoText!!)
    // The same theme added again replaces the one before.
    installedThemes(context).filter { it.info.name == info.name && it.info.author == info.author }
        .forEach { File(root, it.id).deleteRecursively() }
    val slug = (info.name + "-" + info.author).lowercase(Locale.ROOT)
        .map { if (it in 'a'..'z' || it in '0'..'9') it else '-' }.joinToString("")
        .split('-').filter { it.isNotEmpty() }.joinToString("-").take(40).ifEmpty { "theme" }
    val id = slug + "-" + java.lang.Long.toString(System.currentTimeMillis(), 36)
    val dest = File(root, id)
    if (!incoming.renameTo(dest)) { incoming.deleteRecursively(); return ThemeInstall.NoSounds }
    themeCache = null
    return ThemeInstall.Added(SoundTheme(id, info, sounds))
}

/** Removes theme [id] and its sounds. Heimdall's own can't be removed. */
internal fun removeTheme(context: Context, id: String) {
    if (id == HEIMDALL_THEME || id.contains('/') || id.contains('\\') || id.startsWith(".")) return
    File(themesDir(context), id).deleteRecursively()
    themeCache = null
}

/** Reads at most [limit] bytes of the entry, the rest skipped. */
private fun ZipInputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(8 * 1024)
    while (true) {
        val n = read(buf)
        if (n < 0) break
        if (out.size() < limit) out.write(buf, 0, minOf(n, limit - out.size()))
    }
    return out.toByteArray()
}

