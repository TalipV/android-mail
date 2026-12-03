package ch.protonmail.android.mailnotifications.tavu

import android.content.Context

/** TAVU: entry point of the regular check for new mails. */
object TavuMailCheck {

    fun schedule(context: Context) = TavuMailCheckWorker.schedule(context)
}
