// SPDX-License-Identifier: AGPL-3.0-only
// Copyright (C) 2026 Heimdall contributors

package fail.terrible.dev.heimdall.engine

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import fail.terrible.dev.heimdall.ui.kit.tellScreenReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.JsonPrimitive
import fail.terrible.dev.heimdall.KeepAliveService
import fail.terrible.dev.heimdall.Notifications
import uniffi.heimdall_mobile.EventSink
import uniffi.heimdall_mobile.LoginInfo
import uniffi.heimdall_mobile.LoginSecret
import uniffi.heimdall_mobile.Session

/** Where the session stands, for the screens to follow. */
data class ConnectionState(
    val phase: Phase = Phase.LOGGED_OUT,
    /** The address logged in to, or being logged in to. */
    val address: String = "",
    val channels: List<Channel> = emptyList(),
    val contacts: List<Contact> = emptyList(),
    val missed: Map<Target, Int> = emptyMap(),
    /** Why the last session ended or a login failed, for the log-in screen. */
    val ended: String? = null,
    /** Logged in, but the account's keys are not on this phone yet: the code to type on a device that has them. */
    val linkCode: String? = null,
    /** What was wrong with the last code, while [Phase.SECOND_FACTOR]. */
    val secondFactorProblem: String? = null,
    /** Whether an authenticator app's code works, while [Phase.SECOND_FACTOR]; else backup codes only. */
    val totp: Boolean = true,
    /** The last warning, something to stop and read, shown until the session ends. */
    val warning: String? = null,
    /** The conversation chosen to talk to. */
    val selected: Target? = null,
    /** Whether a turn of ours is on, and where. */
    val talking: Boolean = false,
    val talkingTo: Target? = null,
    /** The account's list order, and this phone's own, which counts when set. */
    val sortAccount: SortOrder = SortOrder.ADDED,
    val sortHere: SortOrder? = null,
    /** The conversation open on screen, and its history, oldest first. */
    val open: Target? = null,
    val history: List<HistoryItem> = emptyList(),
    /** Messages come since each conversation was last open. */
    val unread: Map<Target, Int> = emptyMap(),
    /** Your own status and display name. */
    val status: Status = Status(),
    val displayName: String = "",
    /** The account's devices, once asked for. */
    val devices: List<Device>? = null,
    /** A new recovery key's words, until shown and closed. Never logged. */
    val recoveryWords: String? = null,
    /** A new device of the account asked to be linked. */
    val linkRequested: Boolean = false,
    /** The server's VAPID key for pushes, from its welcome, once the engine passes it on. */
    val pushKey: String? = null,
) {
    // The recovery words are left out, so a logged state gives them away nowhere.
    override fun toString() = "ConnectionState(phase=$phase, address=$address, selected=$selected, talking=$talking)"

    enum class Phase { LOGGED_OUT, CONNECTING, SECOND_FACTOR, CONNECTED, RECONNECTING }
}

/**
 * The app's one session with the engine: logging in and out, and the events, kept as a
 * [ConnectionState]. One per process, so the foreground service and the screens share it.
 *
 * What the engine says for the user (someone came online, the connection came back) is read by
 * the screen reader as announcements, in order, as Heidrun reads incoming lines: none is left on
 * screen as a stop. A warning is also kept on screen.
 *
 * Secrets never pass through here except as typed: a password or second-factor code goes
 * straight to the engine. Device tokens stay in the engine (heimdall-mobile saves them); a
 * login link is handed over whole.
 */
object Connection {
    private const val TAG = "HeimdallConnection"
    private const val PREFS = "login"
    private const val ADDRESS = "address"
    private const val SERVER = "server"

    private val mutableState = MutableStateFlow(ConnectionState())
    val state: StateFlow<ConnectionState> = mutableState.asStateFlow()

    @Volatile private var session: Session? = null
    /** Counts sessions: events from one that was stopped are dropped. */
    @Volatile private var generation = 0
    /** For the screen reader's announcements; set at the first login. */
    @Volatile private var appContext: Context? = null

    /** The address and server last logged in to, to fill the log-in screen with. */
    fun lastLogin(context: Context): Pair<String, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return (prefs.getString(ADDRESS, null).orEmpty()) to (prefs.getString(SERVER, null).orEmpty())
    }

    /** Whether this phone stays logged in to the address last used. */
    fun hasSavedLogin(context: Context): Boolean {
        val (address, _) = lastLogin(context)
        return address.isNotEmpty() && uniffi.heimdall_mobile.hasSavedLogin(address)
    }

    /** Logs in with the saved login, if this phone stays logged in. Returns whether it started. */
    fun resume(context: Context): Boolean {
        if (session != null) return true
        val (address, server) = lastLogin(context)
        if (address.isEmpty() || !uniffi.heimdall_mobile.hasSavedLogin(address)) return false
        start(context, address, server, LoginSecret.Saved, stayLoggedIn = true, keepTrying = true)
        return true
    }

    fun logInWithPassword(context: Context, address: String, server: String, password: String, stayLoggedIn: Boolean) =
        start(context, address, server, LoginSecret.Password(password), stayLoggedIn, keepTrying = false)

    /** Logs in with a `heimdall://login?...` link from the account page, which names the address. */
    fun logInWithLink(context: Context, link: String, stayLoggedIn: Boolean) {
        val info = uniffi.heimdall_mobile.parseLoginLink(link) ?: run {
            mutableState.update { it.copy(ended = "That is not a login link.") }
            return
        }
        start(context, info.address, info.server, LoginSecret.Link(link), stayLoggedIn, keepTrying = false)
    }

    private fun start(
        context: Context,
        address: String,
        server: String,
        secret: LoginSecret,
        stayLoggedIn: Boolean,
        keepTrying: Boolean,
    ) {
        stop()
        appContext = context.applicationContext
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(ADDRESS, address).putString(SERVER, server).apply()
        mutableState.value = ConnectionState(phase = ConnectionState.Phase.CONNECTING, address = address)
        val login = LoginInfo(
            server = server,
            username = address,
            secret = secret,
            rememberAs = if (stayLoggedIn) deviceName(context) else null,
            keyStore = uniffi.heimdall_mobile.keyStorePath(address),
            keepTrying = keepTrying,
        )
        session = uniffi.heimdall_mobile.startSession(login, Events(++generation))
        // Every time, so the server has this phone's push endpoint, if push is on.
        fail.terrible.dev.heimdall.push.Push.subscription(context)?.let { pushSubscribe(it) }
        // The service keeps it while Heimdall is in the background.
        KeepAliveService.show(context)
    }

    /** Sends a command, as the control socket's JSON. False if there is no session. */
    fun send(command: String): Boolean {
        val s = session ?: return false
        return runCatching { s.send(command) }.onFailure { Log.w(TAG, "a command was refused: ${it.javaClass.simpleName}") }.isSuccess
    }

    /** Chooses the conversation the talk button talks to. Shown at once; the engine confirms it. */
    fun select(target: Target?) {
        mutableState.update { it.copy(selected = target) }
        send(if (target == null) """{"Select":null}""" else """{"Select":${target.toJson()}}""")
    }

    /** Starts a turn to [target]: the floor is asked for, and a tone says when it is given. */
    fun talkStart(target: Target) {
        send("""{"TalkStart":${target.toJson()}}""")
    }

    fun talkStop() {
        send("\"TalkStop\"")
    }

    /** Opens a conversation: it becomes the one talked to, and its history comes. */
    fun open(target: Target) {
        mutableState.update { it.copy(open = target, history = emptyList(), unread = it.unread - target, selected = target) }
        send("""{"Select":${target.toJson()}}""")
        send("""{"History":${target.toJson()}}""")
    }

    /** Back to the lists; the conversation stays the one talked to. */
    fun close() {
        mutableState.update { it.copy(open = null, history = emptyList()) }
    }

    /** Sends a text message, answering history item [replyTo] when given. */
    fun sendMessage(to: Target, text: String, replyTo: Long? = null) {
        val body = buildString {
            append("""{"SendMessage":{"to":""").append(to.toJson())
            append(""","text":""").append(JsonPrimitive(text).toString())
            if (replyTo != null) append(""","reply_to":""").append(replyTo)
            append("}}")
        }
        send(body)
    }

    fun playItem(conversation: Target, id: Long) {
        send("""{"PlayItem":{"conversation":${conversation.toJson()},"id":$id}}""")
    }

    fun playMissed(conversation: Target) {
        send("""{"PlayMissed":${conversation.toJson()}}""")
    }

    fun stopPlaying() {
        send("\"StopPlaying\"")
    }

    /** Adds a reaction to an item, or takes this account's back. */
    fun react(conversation: Target, id: Long, emoji: String, on: Boolean) {
        send("""{"React":{"conversation":${conversation.toJson()},"id":$id,"emoji":${JsonPrimitive(emoji)},"on":$on}}""")
    }

    /** The phone is put away (true) or in use again: idle, the others see the account as away. */
    fun setIdle(idle: Boolean) {
        send("""{"SetIdle":$idle}""")
    }

    /**
     * Gives the server this phone's push endpoint and keys, so it pushes while the phone is not
     * connected; the engine then watches each room it opens.
     */
    fun pushSubscribe(s: fail.terrible.dev.heimdall.push.PushSubscription) {
        send("""{"PushSubscribe":{"endpoint":${JsonPrimitive(s.endpoint)},"p256dh":${JsonPrimitive(s.p256dh)},"auth":${JsonPrimitive(s.auth)}}}""")
    }

    fun pushUnsubscribe() {
        send("\"PushUnsubscribe\"")
    }

    fun setStatus(status: Status) {
        send("""{"SetStatus":${EngineEvent.json.encodeToString(Status.serializer(), status)}}""")
    }

    fun setDisplayName(name: String) {
        send("""{"SetDisplayName":${JsonPrimitive(name)}}""")
    }

    /** Asks for the account's devices; they come as [ConnectionState.devices]. */
    fun listDevices() {
        send("""{"Send":{"type":"list_devices"}}""")
    }

    /** Logs a device of the account out for good. */
    fun forgetDevice(id: Long) {
        send("""{"Send":{"type":"forget_device","device":$id}}""")
    }

    /** Links the new device that shows [code]. */
    fun linkDevice(code: String) {
        mutableState.update { it.copy(linkRequested = false) }
        send("""{"LinkDevice":${JsonPrimitive(code.trim())}}""")
    }

    fun dismissLinkRequest() {
        mutableState.update { it.copy(linkRequested = false) }
    }

    /** Makes a new recovery key; its words come as [ConnectionState.recoveryWords]. */
    fun setUpRecovery() {
        send("\"SetUpRecovery\"")
    }

    /** The recovery words were shown and closed: they are not kept. */
    fun forgetRecoveryWords() {
        mutableState.update { it.copy(recoveryWords = null) }
    }

    fun setMuted(target: Target, muted: Boolean) {
        send("""{"SetMuted":[${target.toJson()},$muted]}""")
    }

    /** [target]'s volume in percent, 0 to 200, on every device while volumes are synced. */
    fun setVolume(target: Target, percent: Int) {
        send("""{"SetVolume":[${target.toJson()},$percent]}""")
    }

    /** [target]'s volume on this phone only; null follows the account. */
    fun setLocalVolume(target: Target, percent: Int?) {
        send("""{"SetLocalVolume":[${target.toJson()},${percent ?: "null"}]}""")
    }

    /** Pins [target] on every device, or unpins it. The engine says what it did. */
    fun setPinned(target: Target, pinned: Boolean) {
        send("""{"SetPinned":[${target.toJson()},$pinned]}""")
    }

    /** Pins [target] on this phone only, or unpins it here; null follows the account. */
    fun setLocalPinned(target: Target, pinned: Boolean?) {
        send("""{"SetLocalPinned":[${target.toJson()},${pinned ?: "null"}]}""")
    }

    /** How the lists are ordered on every device. */
    fun setSort(order: SortOrder) {
        send("""{"SetSort":${order.toJson()}}""")
    }

    /** How the lists are ordered on this phone; null follows the account. */
    fun setLocalSort(order: SortOrder?) {
        send("""{"SetLocalSort":${order?.toJson() ?: "null"}}""")
    }

    /** The code a second factor asked for. */
    fun secondFactor(code: String) {
        send("{\"SecondFactor\":${JsonPrimitive(code.trim())}}")
        mutableState.update { it.copy(phase = ConnectionState.Phase.CONNECTING, secondFactorProblem = null) }
    }

    /** Ends the session. With [forget], this phone no longer stays logged in to the address. */
    fun logOut(forget: Boolean) {
        val address = state.value.address
        stop()
        if (forget && address.isNotEmpty()) uniffi.heimdall_mobile.forgetSavedLogin(address)
        mutableState.value = ConnectionState(address = address)
    }

    private fun stop() {
        generation++
        session?.let { runCatching { it.stop() }; it.destroy() }
        session = null
    }

    /** The phone's name as its owner set it, for the account's device list. */
    private fun deviceName(context: Context): String =
        Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)?.takeIf { it.isNotBlank() }
            ?: Build.MODEL

    @Synchronized
    private fun handle(from: Int, event: EngineEvent) {
        if (from != generation) return
        mutableState.update { s ->
            when (event) {
                is EngineEvent.Connected -> s.copy(
                    phase = ConnectionState.Phase.CONNECTED,
                    address = event.address,
                    ended = null,
                )
                EngineEvent.Reconnecting -> s.copy(phase = ConnectionState.Phase.RECONNECTING)
                is EngineEvent.Lists -> s.copy(channels = event.channels, contacts = event.contacts)
                is EngineEvent.Missed -> s.copy(missed = event.counts)
                is EngineEvent.SecondFactorNeeded -> s.copy(
                    phase = ConnectionState.Phase.SECOND_FACTOR,
                    totp = event.totp,
                    secondFactorProblem = event.problem,
                )
                is EngineEvent.NeedsLink -> s.copy(linkCode = event.code)
                EngineEvent.Linked -> s.copy(linkCode = null)
                is EngineEvent.Say -> s.also { say(event.text) }
                is EngineEvent.Warning -> s.copy(warning = event.text).also { say(event.text) }
                is EngineEvent.Notify -> s.also { appContext?.let { Notifications.notify(it, event.title, event.body) } }
                is EngineEvent.Talking -> s.copy(talking = event.on, talkingTo = event.to.takeIf { event.on })
                is EngineEvent.History -> if (event.conversation == s.open) s.copy(history = event.items) else s
                is EngineEvent.Item -> {
                    if (event.live && !event.item.own) messageCame(s, event.conversation, event.item)
                    val history = if (event.conversation == s.open) place(s.history, event.item) else s.history
                    val unread = if (event.live && !event.item.own && event.conversation != s.open &&
                        event.item.kind is HistoryItem.Kind.Text
                    ) {
                        s.unread + (event.conversation to ((s.unread[event.conversation] ?: 0) + 1))
                    } else {
                        s.unread
                    }
                    s.copy(history = history, unread = unread)
                }
                is EngineEvent.ItemRemoved ->
                    if (event.conversation == s.open) s.copy(history = s.history.filterNot { it.id == event.id }) else s
                is EngineEvent.Sort -> s.copy(sortAccount = event.account, sortHere = event.here)
                is EngineEvent.OwnStatus -> s.copy(status = event.status)
                is EngineEvent.OwnProfile -> s.copy(displayName = event.displayName)
                is EngineEvent.Devices -> s.copy(devices = event.devices)
                is EngineEvent.RecoveryKey -> s.copy(recoveryWords = event.words)
                is EngineEvent.LinkRequested -> s.copy(linkRequested = true)
                is EngineEvent.PushKey -> s.copy(pushKey = event.key).also {
                    // Registered again when the server's key is new, so pushes are signed by it.
                    appContext?.let { c -> fail.terrible.dev.heimdall.push.Push.keyCame(c, event.key) }
                }
                is EngineEvent.TalkTargets -> s.copy(selected = event.selected)
                is EngineEvent.Closed -> {
                    session = null
                    ConnectionState(address = s.address, ended = event.reason)
                }
                else -> s
            }
        }
    }

    /**
     * A message came: read aloud, as the desktop does, unless its conversation is muted or set not
     * to be read ([readMessages] is the app's own setting, on until the settings come).
     */
    private fun messageCame(s: ConnectionState, conversation: Target, item: HistoryItem) {
        val text = (item.kind as? HistoryItem.Kind.Text)?.text ?: return
        val (muted, readAloud) = when (conversation.kind) {
            Target.Kind.CHANNEL -> s.channels.firstOrNull { it.name == conversation.name }?.let { it.muted to it.readAloud }
            Target.Kind.CONTACT -> s.contacts.firstOrNull { it.name == conversation.name }?.let { it.muted to it.readAloud }
        } ?: (false to null)
        if (muted || !(readAloud ?: readMessages)) return
        say(announcement(s, conversation, item, text))
    }

    /** "Kim in Lobby: on my way", or with "replying to Sam, "where are you"" before the text. */
    private fun announcement(s: ConnectionState, conversation: Target, item: HistoryItem, text: String): String {
        val where = when (conversation.kind) {
            Target.Kind.CHANNEL -> conversation.name
            Target.Kind.CONTACT -> s.contacts.firstOrNull { it.name == conversation.name }?.let { it.displayName ?: it.name } ?: conversation.name
        }
        val lead = HistoryLines.leadIn(item.reply)
        return if (lead == null) "${item.name} in $where: $text" else "${item.name} in $where, $lead: $text"
    }

    /** Whether messages are read aloud where a conversation does not say: the app's setting (step 8). */
    @Volatile var readMessages = true

    private fun say(text: String) {
        appContext?.tellScreenReader(text)
    }

    private class Events(private val generation: Int) : EventSink {
        override fun event(json: String) {
            val event = runCatching { EngineEvent.parse(json) }.getOrElse {
                Log.w(TAG, "an event the app cannot read: ${it.javaClass.simpleName}") // Not its text: it may quote secrets.
                return
            }
            handle(generation, event)
        }
    }
}
