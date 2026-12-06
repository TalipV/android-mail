package ch.protonmail.android.mailnotifications.tavu

import java.util.concurrent.TimeUnit
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** TAVU: the regular check for new mails, its intervals, and taking back notifications of read mails. */
object TavuMailCheck {

    /** The intervals the settings offer, in minutes; 0 = never. 15 is the shortest one Android allows. */
    val intervalChoices = listOf(15, 30, 60, 120, 240, 0)

    private const val DEFAULT_MINUTES = 15
    private const val SETTINGS = "tavu_mail_check_settings"
    private const val KEY_WIFI = "wifi_minutes"
    private const val KEY_MOBILE = "mobile_minutes"
    private const val OLD_WORK_NAME = "tavu_mail_check"
    private const val WIFI_WORK_NAME = "tavu_mail_check_wifi"
    private const val MOBILE_WORK_NAME = "tavu_mail_check_mobile"
    private const val WATCH_INTERVAL_MS = 2_000L

    fun wifiMinutes(context: Context): Int = settings(context).getInt(KEY_WIFI, DEFAULT_MINUTES)

    fun mobileMinutes(context: Context): Int = settings(context).getInt(KEY_MOBILE, DEFAULT_MINUTES)

    fun setWifiMinutes(context: Context, minutes: Int) {
        settings(context).edit { putInt(KEY_WIFI, minutes) }
        schedule(context)
    }

    fun setMobileMinutes(context: Context, minutes: Int) {
        settings(context).edit { putInt(KEY_MOBILE, minutes) }
        schedule(context)
    }

    /** One periodic check for Wi-Fi (unmetered networks) and one for mobile data (metered networks). */
    fun schedule(context: Context) {
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(OLD_WORK_NAME) // the single check before 7.12.10.10
        schedule(workManager, WIFI_WORK_NAME, NetworkType.UNMETERED, wifiMinutes(context))
        schedule(workManager, MOBILE_WORK_NAME, NetworkType.METERED, mobileMinutes(context))
    }

    private fun schedule(
        workManager: WorkManager,
        name: String,
        networkType: NetworkType,
        minutes: Int
    ) {
        if (minutes <= 0) {
            workManager.cancelUniqueWork(name)
            return
        }
        val request = PeriodicWorkRequestBuilder<TavuMailCheckWorker>(minutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(networkType).build())
            .build()
        workManager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /**
     * While the app is open, takes back the notification of a mail within seconds once the mail is read,
     * archived, moved or deleted.
     */
    fun watchWhileOpen(context: Context, lifecycle: Lifecycle) {
        val notifiedMails = EntryPointAccessors.fromApplication(
            context.applicationContext,
            TavuMailCheckEntryPoint::class.java
        ).notifiedMails()
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                private var job: Job? = null

                override fun onStart(owner: LifecycleOwner) {
                    job?.cancel()
                    job = scope.launch {
                        while (isActive) {
                            if (notifiedMails.hasAny()) notifiedMails.cleanUp()
                            delay(WATCH_INTERVAL_MS)
                        }
                    }
                }

                override fun onStop(owner: LifecycleOwner) {
                    job?.cancel()
                    job = null
                    // once more, for what was done right before leaving the app
                    scope.launch { notifiedMails.cleanUp() }
                }
            }
        )
    }

    private fun settings(context: Context) =
        context.applicationContext.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE)

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    internal interface TavuMailCheckEntryPoint {

        fun notifiedMails(): TavuNotifiedMails
    }
}
