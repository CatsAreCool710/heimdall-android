// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutTest {
    @Test
    fun theAppsOwnLicenseIsTheRepositorysLicense() {
        // Unit tests run in app/; the repository's LICENSE is one folder up.
        assertEquals(File("../LICENSE").readText(), File("src/main/assets/licenses/AGPL-3.0.txt").readText())
    }

    @Test
    fun everyListedLicenseIsIncluded() {
        for (l in IncludedLicense.entries) {
            assertTrue(l.file, File("src/main/assets/licenses/${l.file}").isFile)
        }
    }

    @Test
    fun licensesReadAParagraphAtATime() {
        assertEquals(
            listOf("GNU AFFERO GENERAL PUBLIC LICENSE Version 3", "Preamble", "Everyone is permitted to copy."),
            paragraphs("  GNU AFFERO GENERAL PUBLIC LICENSE\n  Version 3\n\n Preamble\r\n\r\nEveryone is permitted\nto copy.\n\n\n"),
        )
    }
}
