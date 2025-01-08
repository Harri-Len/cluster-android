package com.cluster.utility.extensions

import android.app.Application
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import org.koin.ext.getFullName
import java.util.concurrent.TimeUnit

fun Application.registerWorkers() {
    val workManager = WorkManager.getInstance(this)
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

//    workManager.registerPeriodicWorker<MobileTrackingWorker>(
//        uniqueWorkName = "APP_MOBILE_TRACKING",
//        constraints = constraints,
//    )
}

inline fun <reified W : ListenableWorker> WorkManager.registerPeriodicWorker(
    constraints: Constraints,
    uniqueWorkName: String = W::class.getFullName(),
) {
    val periodicWorkRequest = PeriodicWorkRequestBuilder<W>(15, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()

    enqueueUniquePeriodicWork(
        uniqueWorkName,
        ExistingPeriodicWorkPolicy.REPLACE,
        periodicWorkRequest,
    )
}

inline fun <reified W : ListenableWorker> WorkManager.registerPWTPeriodicWorker(
    constraints: Constraints,
    uniqueWorkName: String = W::class.getFullName(),
) {
    val periodicWorkRequest = PeriodicWorkRequestBuilder<W>(15, TimeUnit.MINUTES)
        .setConstraints(constraints)
        .build()

    enqueueUniquePeriodicWork(
        uniqueWorkName,
        ExistingPeriodicWorkPolicy.REPLACE,
        periodicWorkRequest,
    )
}