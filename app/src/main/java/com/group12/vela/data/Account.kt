package com.group12.vela.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom

/** Result of signing in or creating an account. [error] is null on success. */
class AuthResult(val error: String?) {
    val ok: Boolean get() = error == null
}

/**
 * Sign-in for the prototype.
 *
 * PROTOTYPE ONLY: accounts live on this tablet (salted SHA-256 of the password in the app's
 * private preferences). There is no server, no email verification and no second factor yet.
 * The design inputs call for multi-factor sign-in and encrypted storage (DI-04 / DI-05); when
 * a backend exists, replace the inside of this class and keep its three functions.
 */
class AuthStore(context: Context) {
    private val prefs = context.getSharedPreferences("vela_accounts", Context.MODE_PRIVATE)

    private val _currentEmail = MutableStateFlow<String?>(prefs.getString(KEY_CURRENT, null))

    /** Email of the signed-in patient, or null when signed out. */
    val currentEmail: StateFlow<String?> = _currentEmail.asStateFlow()

    fun displayName(email: String): String {
        val account = readAccount(email)
        val name = account?.optString("name").orEmpty()
        return if (name.isNotBlank()) name else email.substringBefore("@")
    }

    fun createAccount(name: String, email: String, password: String): AuthResult {
        val key = email.trim().lowercase()
        if (name.isBlank()) return AuthResult("Enter your name.")
        if (!EMAIL.matches(key)) return AuthResult("Enter a valid email address.")
        if (password.length < 8) return AuthResult("Use at least 8 characters for your password.")
        if (readAccount(key) != null) return AuthResult("An account with this email already exists.")
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val saltHex = hex(salt)
        val account = JSONObject()
            .put("name", name.trim())
            .put("salt", saltHex)
            .put("hash", hash(saltHex, password))
        prefs.edit().putString(ACCOUNT_PREFIX + key, account.toString()).apply()
        setCurrent(key)
        return AuthResult(null)
    }

    fun signIn(email: String, password: String): AuthResult {
        val key = email.trim().lowercase()
        if (!EMAIL.matches(key)) return AuthResult("Enter a valid email address.")
        if (password.isEmpty()) return AuthResult("Enter your password.")
        val account = readAccount(key) ?: return AuthResult("We could not find an account with that email.")
        val expected = account.optString("hash")
        if (hash(account.optString("salt"), password) != expected) return AuthResult("That password is not correct.")
        setCurrent(key)
        return AuthResult(null)
    }

    /** Debug builds only: skip the form with a ready-made demo patient. */
    fun signInAsDemo() {
        val email = "demo@vela.test"
        if (readAccount(email) == null) createAccount("Demo Patient", email, "demo-password")
        setCurrent(email)
    }

    fun signOut() = setCurrent(null)

    private fun setCurrent(email: String?) {
        prefs.edit().putString(KEY_CURRENT, email).apply()
        _currentEmail.value = email
    }

    private fun readAccount(email: String): JSONObject? {
        val text = prefs.getString(ACCOUNT_PREFIX + email, null) ?: return null
        return try {
            JSONObject(text)
        } catch (t: Throwable) {
            null
        }
    }

    private fun hash(saltHex: String, password: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        return hex(digest.digest((saltHex + password).toByteArray(Charsets.UTF_8)))
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { String.format("%02x", it) }

    private companion object {
        const val KEY_CURRENT = "current_email"
        const val ACCOUNT_PREFIX = "account_"
        val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}

enum class LengthUnit(val label: String, val suffix: String) {
    INCHES("Inches", "in"),
    CENTIMETRES("Centimetres", "cm"),
}

/** What "My information" stores. Measurements are kept as typed, in [unit]. */
data class PatientProfile(
    val unit: LengthUnit = LengthUnit.INCHES,
    val underbust: String = "",
    val bust: String = "",
    val braSize: String = "",
)

/** One saved profile per account, in the app's private preferences. */
class ProfileStore(context: Context) {
    private val prefs = context.getSharedPreferences("vela_profiles", Context.MODE_PRIVATE)
    private val _profile = MutableStateFlow(PatientProfile())
    val profile: StateFlow<PatientProfile> = _profile.asStateFlow()
    private var email: String? = null

    /** Switch to the profile of [newEmail] (null = signed out). */
    fun load(newEmail: String?) {
        email = newEmail
        val text = if (newEmail == null) null else prefs.getString(newEmail, null)
        _profile.value = if (text == null) {
            PatientProfile()
        } else {
            try {
                val o = JSONObject(text)
                PatientProfile(
                    unit = if (o.optString("unit") == LengthUnit.CENTIMETRES.name) LengthUnit.CENTIMETRES else LengthUnit.INCHES,
                    underbust = o.optString("underbust"),
                    bust = o.optString("bust"),
                    braSize = o.optString("braSize"),
                )
            } catch (t: Throwable) {
                PatientProfile()
            }
        }
    }

    fun save(profile: PatientProfile) {
        _profile.value = profile
        val key = email ?: return
        val o = JSONObject()
            .put("unit", profile.unit.name)
            .put("underbust", profile.underbust)
            .put("bust", profile.bust)
            .put("braSize", profile.braSize)
        prefs.edit().putString(key, o.toString()).apply()
    }
}
