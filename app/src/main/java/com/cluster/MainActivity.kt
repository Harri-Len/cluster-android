package com.cluster

import android.os.Bundle
import android.view.MenuItem
import com.cluster.core.data.api.VersionService
import com.cluster.core.data.api.retrofitService
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.ui.getLatestVersion
import com.cluster.core.util.notification.stopSound
import com.cluster.pos.Platform
import kotlinx.coroutines.launch
import org.koin.android.ext.android.get


class MainActivity : CreditClubActivity(R.layout.activity_main) {
    private val versionService: VersionService by retrofitService()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!localStorage.isLoginWithPasswordEnabled) {
            mainScope.launch {
                getLatestVersion(
                    versionService = versionService,
                    appDataStorage = get(),
                    appConfig = appConfig,
                    localStorage = localStorage,
                    deviceType = Platform.deviceType,
                )
            }
        }
    }
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            android.R.id.home -> {
                onBackPressed()
                return true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onBackPressed() {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
        val fragment = navHostFragment?.childFragmentManager?.fragments?.get(0)

        if (fragment == null || fragment !is CreditClubFragment || !fragment.onBackPressed()) {
            dialogProvider.confirm("Are you sure you want to log out?", null){
                onSubmit {
                    super.onBackPressed()
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        stopSound(this@MainActivity)
    }
}