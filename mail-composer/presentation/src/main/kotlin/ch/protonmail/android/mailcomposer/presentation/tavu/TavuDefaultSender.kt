package ch.protonmail.android.mailcomposer.presentation.tavu

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * TAVU: the sender address new mails start with, per account (stored on this device). Set with the star
 * in the "From" address list of the composer; replies and forwards keep the address Proton chooses.
 */
@Singleton
class TavuDefaultSender @Inject constructor(
    @ApplicationContext context: Context
) {

    private val prefs = context.getSharedPreferences("tavu_composer", Context.MODE_PRIVATE)
    private val changes = MutableStateFlow(0)

    /** Counts up on every change, so screens can read [get] again. */
    val version: StateFlow<Int> = changes.asStateFlow()

    fun get(userId: String): String? = prefs.getString(key(userId), null)

    fun set(userId: String, email: String?) {
        prefs.edit().apply {
            if (email == null) remove(key(userId)) else putString(key(userId), email)
        }.apply()
        changes.value++
    }

    private fun key(userId: String) = "default_sender_$userId"
}
