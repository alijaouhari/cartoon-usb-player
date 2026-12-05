package com.cartoonplayer.app.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom

object PinHasher {
    fun newSalt(): String {
        val b = ByteArray(8)
        SecureRandom().nextBytes(b)
        return b.joinToString("") { "%02x".format(it) }
    }

    fun hash(salt: String, pin: String): String {
        val d = MessageDigest.getInstance("SHA-256").digest((salt + ":" + pin).toByteArray())
        return d.joinToString("") { "%02x".format(it) }
    }

    fun matches(salt: String?, expected: String?, pin: String): Boolean =
        salt != null && expected != null && hash(salt, pin) == expected
}

/** Small settings store. Lives on the tablet only. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("cartoon_prefs", Context.MODE_PRIVATE)

    var treeUri: String?
        get() = sp.getString("tree_uri", null)
        set(v) {
            sp.edit().putString("tree_uri", v).apply()
        }

    var kidsLock: Boolean
        get() = sp.getBoolean("kids_lock", true)
        set(v) {
            sp.edit().putBoolean("kids_lock", v).apply()
        }

    val hasPin: Boolean get() = sp.getString("pin_hash", null) != null

    fun setPin(pin: String) {
        val salt = PinHasher.newSalt()
        sp.edit().putString("pin_salt", salt).putString("pin_hash", PinHasher.hash(salt, pin)).apply()
    }

    fun checkPin(pin: String): Boolean =
        PinHasher.matches(sp.getString("pin_salt", null), sp.getString("pin_hash", null), pin)
}
