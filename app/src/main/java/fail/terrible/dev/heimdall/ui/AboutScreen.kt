// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import fail.terrible.dev.heimdall.BuildConfig
import fail.terrible.dev.heimdall.R
import fail.terrible.dev.heimdall.ui.kit.Heading
import fail.terrible.dev.heimdall.ui.kit.KitButton
import fail.terrible.dev.heimdall.ui.kit.PagedScreen
import fail.terrible.dev.heimdall.ui.kit.announcedWhenSettled

/** Where the app's source, guide and issues are. */
private const val SOURCE = "https://github.com/CatsAreCool710/heimdall-android"

/** A license the app includes: its file in assets/licenses, its name, and what it covers. */
internal enum class IncludedLicense(val file: String, @StringRes val title: Int, @StringRes val covers: Int) {
    AGPL("AGPL-3.0.txt", R.string.license_agpl, R.string.license_agpl_covers),
    APACHE("Apache-2.0.txt", R.string.license_apache, R.string.license_apache_covers),
    GPL("GPL-3.0.txt", R.string.license_gpl, R.string.license_gpl_covers),
    UNICODE("Unicode-3.0.txt", R.string.license_unicode, R.string.license_unicode_covers),
    OFL_ATKINSON("OFL-atkinson-hyperlegible.txt", R.string.license_ofl_atkinson, R.string.license_ofl_covers_atkinson),
    OFL_OPEN_SANS("OFL-open-sans.txt", R.string.license_ofl_open_sans, R.string.license_ofl_covers_open_sans),
    DETAILS("README.txt", R.string.license_details, R.string.license_details_covers),
}

/**
 * About Heimdall: the version, that it's very experimental, its copyright and license, and the
 * way to its guide, source, issues and the licenses of what it includes, each license's text a
 * paragraph at a time. Open from the lists' menu and from the login screen.
 */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    // Null for About, the Licenses list as LICENSES, or one license's text.
    var page by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = page
    val license = IncludedLicense.entries.firstOrNull { it.name == shown }
    val back = { page = if (license != null) LICENSES else if (shown != null) null else run { onBack(); null } }
    val title = when {
        license != null -> stringResource(license.title)
        shown == LICENSES -> stringResource(R.string.licenses_title)
        else -> stringResource(R.string.about_title)
    }
    PagedScreen(title, shown, back) {
        when {
            license != null -> LicenseText(license)
            shown == LICENSES -> {
                Text(stringResource(R.string.licenses_about))
                IncludedLicense.entries.forEach { l ->
                    KitButton(
                        label = stringResource(l.title), description = stringResource(l.covers),
                        icon = Icons.Filled.Gavel, onClick = { page = l.name },
                    )
                }
            }
            else -> AboutPage { page = LICENSES }
        }
    }
}

private const val LICENSES = "LICENSES"

@Composable
private fun AboutPage(openLicenses: () -> Unit) {
    val context = LocalContext.current
    Text(stringResource(R.string.app_full_name), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
    Text(
        stringResource(
            if (BuildConfig.GIT_DIRTY) R.string.about_commit_changed else R.string.about_commit,
            BuildConfig.GIT_COMMIT,
        ),
    )
    Text(stringResource(R.string.about_what))

    Heading(stringResource(R.string.about_experimental_heading))
    Text(stringResource(R.string.about_experimental))
    Text(stringResource(R.string.about_ai))

    Heading(stringResource(R.string.about_license_heading))
    Text(stringResource(R.string.about_copyright))
    Text(stringResource(R.string.about_license))
    KitButton(label = stringResource(R.string.licenses_title), icon = Icons.Filled.Gavel, onClick = openLicenses)

    Heading(stringResource(R.string.about_help_heading))
    // The address that no browser could open, shown to open elsewhere.
    var unopened by remember { mutableStateOf<String?>(null) }
    val go = { url: String -> unopened = if (openInBrowser(context, url)) null else url }
    KitButton(label = stringResource(R.string.about_guide), icon = Icons.AutoMirrored.Filled.HelpOutline, onClick = { go("$SOURCE/blob/dev/docs/index.md") })
    KitButton(label = stringResource(R.string.about_report), icon = Icons.Filled.BugReport, onClick = { go("$SOURCE/issues") })
    KitButton(label = stringResource(R.string.about_source), icon = Icons.Filled.Code, onClick = { go(SOURCE) })
    unopened?.let {
        val text = stringResource(R.string.about_no_browser, it)
        Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.announcedWhenSettled(text))
    }
}

/** A license's text, a paragraph to each stop, as it's laid out in its file. */
@Composable
private fun LicenseText(license: IncludedLicense) {
    val context = LocalContext.current
    val paragraphs = remember(license) { paragraphs(readLicense(context, license.file)) }
    paragraphs.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
}

private fun readLicense(context: Context, file: String): String =
    runCatching { context.assets.open("licenses/$file").bufferedReader().use { it.readText() } }.getOrDefault("")

/** A text's paragraphs: what blank lines separate, each with its lines joined. */
internal fun paragraphs(text: String): List<String> =
    text.replace("\r\n", "\n").split(Regex("\n[ \t]*\n"))
        .map { p -> p.lines().joinToString(" ") { it.trim() }.trim() }
        .filter { it.isNotEmpty() }

/** Opens [url] in the browser; false when no browser could. */
internal fun openInBrowser(context: Context, url: String): Boolean = try {
    context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
} catch (_: ActivityNotFoundException) {
    false
}
