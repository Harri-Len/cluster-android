package com.cluster

import android.view.MenuItem
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.CreditClubFragment
import com.cluster.core.util.notification.stopSound


class MainActivity : CreditClubActivity(R.layout.activity_main) {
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