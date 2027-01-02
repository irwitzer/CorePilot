package com.oppzippy.openscq30.ui.settings

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.oppzippy.openscq30.ensureNative
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

class WeeklyArchiveWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Access {
        fun archive(): SettingsArchive
    }

    override suspend fun doWork(): Result {
        val archive = EntryPointAccessors.fromApplication<Access>(applicationContext).archive()
        if (!archive.scheduled) return Result.success()
        ensureNative(applicationContext)
        archive.weekly()
        return Result.success()
    }

    companion object {
        internal fun schedule(context: Context, enabled: Boolean) {
            val name = "owlswitch-weekly"
            val manager = WorkManager.getInstance(context)
            if (enabled) {
                // Check daily. Each destination independently enforces the seven-day interval.
                val work = PeriodicWorkRequestBuilder<WeeklyArchiveWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(1, TimeUnit.DAYS).build()
                manager.enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.KEEP, work)
            } else {
                manager.cancelUniqueWork(name)
            }
        }
    }
}
