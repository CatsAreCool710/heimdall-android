// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.ui

import java.net.URI
import java.net.URLDecoder

/**
 * A server invitation, typed, pasted, scanned or opened: a bare code, or a
 * `hermod://invite?domain=DOMAIN&server=URL&code=CODE` link from an invite's page or QR code.
 * The server takes only the code, so a link is read here and never sent whole. As hermod-core's
 * `invite_code`.
 */
object InviteLink {
    /** An invitation's code, and the server it is for when it came as a link. Never logged. */
    class Invite(val code: String, val domain: String?, val server: String?) {
        override fun toString() = "Invite(domain=$domain)"
    }

    private val CODE = Regex("[A-Za-z0-9_-]{16,64}")

    /** Whether [link] is an invitation link, to open the sign-up with. */
    fun isLink(link: String): Boolean = link.trim().trim('<', '>').trim().startsWith("hermod://invite", ignoreCase = true)

    /** The invitation in [text], or null when it is neither a code nor an invitation link. */
    fun parse(text: String): Invite? {
        val t = text.trim().trim('<', '>').trim()
        if (!isLink(t)) {
            // A code read out or typed in groups: its spaces are not part of it.
            val code = t.filterNot { it.isWhitespace() }
            return if (CODE.matches(code)) Invite(code, null, null) else null
        }
        val uri = runCatching { URI(t) }.getOrNull() ?: return null
        if (!uri.host.equals("invite", ignoreCase = true)) return null
        val query = (uri.rawQuery ?: return null).split('&').mapNotNull { pair ->
            val i = pair.indexOf('=')
            if (i <= 0) {
                null
            } else {
                runCatching { pair.substring(0, i) to URLDecoder.decode(pair.substring(i + 1), "UTF-8") }.getOrNull()
            }
        }.toMap()
        val code = query["code"]?.takeIf { CODE.matches(it) } ?: return null
        return Invite(code, query["domain"]?.takeIf { it.isNotBlank() }, query["server"]?.takeIf { it.isNotBlank() })
    }
}
