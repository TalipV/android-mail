package ch.protonmail.android.mailnotifications.tavu

import java.util.concurrent.TimeUnit
import android.content.Context
import androidx.core.content.edit
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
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

    /**
     * The intervals the settings offer, in minutes; 0 = never. Below 15 minutes (the shortest periodic
     * work Android allows) each check plans the next one itself.
     */
    val intervalChoices = listOf(5, 15, 30, 60, 120, 240, 0)

    private const val PERIODIC_MIN_MINUTES = 15

    private const val DEFAULT_MINUTES = 15
    private const val SETTINGS = "tavu_mail_check_settings"
    private const val KEY_WIFI = "wifi_minutes"
    private const val KEY_MOBILE = "mobile_minutes"
    private const val OLD_WORK_NAME = "tavu_mail_check"
    private const val WIFI_WORK_NAME = "tavu_mail_check_wifi"
    private const val MOBILE_WORK_NAME = "tavu_mail_check_mobile"
    private const val CHAIN_SUFFIX = "_chain"
    internal const val KEY_NETWORK = "network"
    private const val WATCH_INTERVAL_MS = 2_000L

    fun wifiMinutes(context: Context): Int = Check.Wifi.minutes(context)

    fun mobileMinutes(context: Context): Int = Check.Mobile.minutes(context)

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
        Check.entries.forEach { check -> schedule(workManager, check, check.minutes(context)) }
    }

    private fun schedule(
        workManager: WorkManager,
        check: Check,
        minutes: Int
    ) {
        if (minutes <= 0) {
            workManager.cancelUniqueWork(check.workName)
            workManager.cancelUniqueWork(check.workName + CHAIN_SUFFIX)
            return
        }
        // below 15 minutes this one only steps in when the chain of single checks broke off
        val periodicMinutes = maxOf(minutes, PERIODIC_MIN_MINUTES).toLong()
        val request = PeriodicWorkRequestBuilder<TavuMailCheckWorker>(periodicMinutes, TimeUnit.MINUTES)
            .setConstraints(check.constraints())
            .build()
        workManager.enqueueUniquePeriodicWork(check.workName, ExistingPeriodicWorkPolicy.UPDATE, request)
        if (minutes < PERIODIC_MIN_MINUTES) {
            enqueueNext(workManager, check, minutes, ExistingWorkPolicy.KEEP)
        } else {
            workManager.cancelUniqueWork(check.workName + CHAIN_SUFFIX)
        }
    }

    /** Called at the end of a single check: plans the next one while the interval is below 15 minutes. */
    internal fun planNext(context: Context, network: String?) {
        val check = Check.entries.firstOrNull { it.name == network } ?: return
        val minutes = check.minutes(context)
        if (minutes in 1 until PERIODIC_MIN_MINUTES) {
            // APPEND: this work is still running and must not be cancelled by its successor
            enqueueNext(WorkManager.getInstance(context), check, minutes, ExistingWorkPolicy.APPEND_OR_REPLACE)
        }
    }

    private fun enqueueNext(
        workManager: WorkManager,
        check: Check,
        minutes: Int,
        policy: ExistingWorkPolicy
    ) {
        val request = OneTimeWorkRequestBuilder<TavuMailCheckWorker>()
            .setInitialDelay(minutes.toLong(), TimeUnit.MINUTES)
            .setConstraints(check.constraints())
            .setInputData(workDataOf(KEY_NETWORK to check.name))
            .build()
        workManager.enqueueUniqueWork(check.workName + CHAIN_SUFFIX, policy, request)
    }

    private enum class Check(val workName: String, val networkType: NetworkType, val key: String) {
        Wifi(WIFI_WORK_NAME, NetworkType.UNMETERED, KEY_WIFI),
        Mobile(MOBILE_WORK_NAME, NetworkType.METERED, KEY_MOBILE);

        fun minutes(context: Context): Int = settings(context).getInt(key, DEFAULT_MINUTES)

        fun constraints(): Constraints = Constraints.Builder().setRequiredNetworkType(networkType).build()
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
