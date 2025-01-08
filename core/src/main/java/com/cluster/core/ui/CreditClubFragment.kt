package com.cluster.core.ui

import android.content.Intent
import android.os.Bundle
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.cluster.core.config.InstitutionConfig
import com.cluster.core.data.ClusterObjectBox
import com.cluster.core.data.CoreDatabase
import com.cluster.core.data.api.AppConfig
import com.cluster.core.data.api.NotificationService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.data.prefs.LocalStorage
import com.cluster.core.data.prefs.LocalStorage.Companion.INSTITUTION_FEATURES
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.delegates.getArrayList
import com.cluster.core.util.logFunctionUsage
import com.cluster.core.work.MobileTrackingWorkerTest
import com.cluster.core.work.PWTNotificationWorker
import com.google.firebase.analytics.FirebaseAnalytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject


/**
 * Created by Emmanuel Nosakhare <enosakhare@app zonegroup.com> on 28/08/2019.
 * Appzone Ltd
 */
open class CreditClubFragment : Fragment {
    constructor() : super()
    constructor(layout: Int) : super(layout)

    open val dialogProvider: DialogProvider by lazy {
        (requireActivity() as CreditClubActivity).dialogProvider
    }
    open val functionId: Int? = null

    open val localStorage: LocalStorage by inject()
    open val institutionConfig: InstitutionConfig by inject()
    open val appConfig: AppConfig by inject()
    open val coreDatabase: CoreDatabase by inject()
    private val clusterObjectBox: ClusterObjectBox by inject()

    open val mainScope = MainScope()
    open val ioScope by lazy { CoroutineScope(Dispatchers.IO) }

    val notificationService: NotificationService by retrofitService()
    val preferences by lazy { context?.getSharedPreferences("JSON_STORAGE", 0) }
    val getInstitutionFeatures by lazy { getArrayList(INSTITUTION_FEATURES, preferences!!) }
    private lateinit var mobileTrackingWorkerTest : MobileTrackingWorkerTest

    protected lateinit var firebaseAnalytics: FirebaseAnalytics
        private set

    var TextView.value: String
        get() = text.toString().trim { it <= ' ' }
        set(value) {
            text = value
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        firebaseAnalytics = FirebaseAnalytics.getInstance(requireContext())
        functionId?.also { id ->
            lifecycleScope.launch {
                logFunctionUsage(id)
            }
        }
        PWTNotificationWorker.startRepeatingJob(
            context = requireContext(),
            localStorage = localStorage,
            notificationService = notificationService,
            delay = 5000
        )

        mobileTrackingWorkerTest = MobileTrackingWorkerTest(localStorage, clusterObjectBox)
        mobileTrackingWorkerTest.doWork(60_000)
    }

    override fun onDestroyView() {
        mainScope.cancel()
        ioScope.cancel()
        dialogProvider.cancelDialogProvider()
        lifecycleScope.cancel()
        mobileTrackingWorkerTest.cancelMonitoringJob()
        super.onDestroyView()
    }

    fun startActivity(classToStart: Class<*>) {
        startActivity(Intent(requireActivity(), classToStart))
    }

    open fun onBackPressed(): Boolean {
        return false
    }
}