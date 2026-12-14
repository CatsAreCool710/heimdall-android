/*
* Heidrun, an accessible IRC client for Android, based on HexDroid
* Copyright (C) 2026 boxlabs
* Copyright (C) 2026 Heidrun contributors
* Copyright 2026 Jeremiah Ticket and the Hermod contributors
*
* Copied from Heidrun for Hermod: package renamed, and kept to the English strings Hermod has.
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


package fail.terrible.dev.hermod

import org.junit.Assert.assertEquals
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every string and plural is used by the code, a layout or the manifest. */
class StringsTest {

    private val res = File("src/main/res")

    /** The names of the strings, plurals and arrays in the XML files in [dir]. */
    private fun names(dir: File): List<String> {
        val out = mutableListOf<String>()
        for (f in dir.listFiles { f -> f.extension == "xml" }.orEmpty()) {
            val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).documentElement.childNodes
            for (i in 0 until nodes.length) {
                val e = nodes.item(i) as? Element ?: continue
                if (e.tagName in setOf("string", "string-array", "plurals")) out += e.getAttribute("name")
            }
        }
        return out
    }

    @Test
    fun everyStringIsUsed() {
        val main = File("src/main")
        val code = main.walkTopDown()
            .filter { f ->
                f.isFile && (f.extension == "kt" || f.extension == "java" || f.extension == "xml") &&
                    !(f.parentFile.name == "values" && f.name.endsWith("strings.xml"))
            }
            .joinToString("\n") { it.readText() }
        val unused = names(File(res, "values")).filterNot { name ->
            Regex("(R\\.(string|plurals|array)\\.|@(string|plurals|array)/)" + Regex.escape(name) + "\\b").containsMatchIn(code)
        }
        assertEquals(emptyList<String>(), unused)
    }
}
