package com.zenkit.gallery.data

import android.content.Context
import com.zenkit.gallery.domain.VaultLockStore
import com.zenkit.gallery.domain.VaultPin

/** 私密图集密码锁的本地持久化：仅保存 PBKDF2 盐与哈希，以及隐藏入口开关。 */
class VaultLockStoreImpl(context: Context) : VaultLockStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun isConfigured(): Boolean =
        !prefs.getString(KEY_PIN_SALT, null).isNullOrBlank() &&
            !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()

    override fun verifyPin(pin: String): Boolean {
        val salt = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return VaultPin.verify(pin, salt, hash)
    }

    override fun savePin(pin: String) {
        val (salt, hash) = VaultPin.createCredential(pin) ?: return
        prefs.edit()
            .putString(KEY_PIN_SALT, salt)
            .putString(KEY_PIN_HASH, hash)
            .apply()
    }

    override fun isHiddenEntry(): Boolean = prefs.getBoolean(KEY_HIDDEN_ENTRY, false)

    override fun setHiddenEntry(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_HIDDEN_ENTRY, hidden).apply()
    }

    companion object {
        const val PREFS_NAME = "gallery_vault_lock"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_HIDDEN_ENTRY = "hidden_entry"
    }
}
