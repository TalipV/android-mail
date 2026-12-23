package ch.protonmail.android.mailcommon.domain

import android.content.Context

/** TAVU: own switches of the app settings; the defaults are Proton's behaviour. */
object TavuMailSettings {

    private const val PREFERENCES = "tavu_mail_settings"
    private const val KEY_MARK_READ_ON_MOVE = "mark_read_on_archive_and_trash"
    private const val KEY_TRASH_IN_NOTIFICATION = "trash_button_in_notification"

    /** Archiving a mail or moving it to the trash also marks it as read. */
    fun marksReadOnMove(context: Context): Boolean =
        preferences(context).getBoolean(KEY_MARK_READ_ON_MOVE, false)

    fun setMarksReadOnMove(context: Context, value: Boolean) =
        preferences(context).edit().putBoolean(KEY_MARK_READ_ON_MOVE, value).apply()

    /** The notification of a new mail has the "Trash" button. */
    fun hasTrashInNotification(context: Context): Boolean =
        preferences(context).getBoolean(KEY_TRASH_IN_NOTIFICATION, true)

    fun setHasTrashInNotification(context: Context, value: Boolean) =
        preferences(context).edit().putBoolean(KEY_TRASH_IN_NOTIFICATION, value).apply()

    private fun preferences(context: Context) =
        context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
}
