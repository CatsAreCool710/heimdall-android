// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026 Jeremiah Ticket and the Hermod contributors

package fail.terrible.dev.hermod.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import kotlinx.coroutines.runBlocking
import uniffi.hermod_mobile.KeySafe
import uniffi.hermod_mobile.MobileException

private val Context.secrets: DataStore<Preferences> by preferencesDataStore(name = "secrets")

/**
 * Where the engine keeps its secrets on Android: the device token and the key store's key.
 *
 * Each value is sealed with Tink (AES-256-GCM, the entry's name as associated data, so a value
 * cannot be moved to another name) and kept in DataStore. Tink's own keyset is wrapped by a key in
 * the Android Keystore, which never leaves the phone. Not androidx security-crypto's
 * EncryptedSharedPreferences, which is deprecated.
 *
 * The engine calls this from its own threads, never the main one, so the blocking reads are fine.
 */
class SecretSafe(context: Context) : KeySafe {
    private val store = context.applicationContext.secrets
    // Made on first use, on the engine's thread, and inside guard: a damaged Keystore key then
    // fails that use, said as a key safe error, rather than every start of the app.
    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, KEYSET_NAME, KEYSET_FILE)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    override fun get(name: String): String? = guard {
        val sealed = runBlocking { store.updateData { it }[key(name)] } ?: return@guard null
        val bytes = aead.decrypt(Base64.decode(sealed, Base64.NO_WRAP), name.toByteArray())
        String(bytes, Charsets.UTF_8)
    }

    override fun set(name: String, value: String) = guard {
        val sealed = aead.encrypt(value.toByteArray(Charsets.UTF_8), name.toByteArray())
        runBlocking { store.edit { it[key(name)] = Base64.encodeToString(sealed, Base64.NO_WRAP) } }
        Unit
    }

    override fun delete(name: String) = guard {
        runBlocking { store.edit { it.remove(key(name)) } }
        Unit
    }

    private fun key(name: String) = stringPreferencesKey(name)

    /** What fails is said, never the value. */
    private inline fun <T> guard(block: () -> T): T = try {
        block()
    } catch (e: Exception) {
        throw MobileException.KeySafe("the secure store failed: ${e.javaClass.simpleName}")
    }

    private companion object {
        const val KEYSET_NAME = "hermod_secrets_keyset"
        const val KEYSET_FILE = "hermod_secrets_keyset_prefs"
        const val MASTER_KEY_URI = "android-keystore://hermod_secrets_master_key"
    }
}
