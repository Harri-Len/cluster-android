package com.appzone.morefun

import android.app.Application
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.database.Cursor
import android.net.Uri
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import com.cluster.core.util.debugOnly
import com.morefun.yapi.engine.DeviceServiceEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MorefunServiceProvider : ContentProvider() {

    companion object {
        private var _deviceServiceEngine: DeviceServiceEngine? = null
        val deviceServiceEngine: DeviceServiceEngine?
            get() = _deviceServiceEngine
    }
    private var isBindingInProgress = false

    private val bindingScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    override fun onCreate(): Boolean {
        bindDeviceService()
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        return null
    }

    override fun getType(uri: Uri): String? {
        return null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        return null
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
        return 0
    }

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int {
        return 0
    }

    fun bindDeviceService() {
        if (_deviceServiceEngine != null || isBindingInProgress) return

        isBindingInProgress = true

        bindingScope.launch {
            val intent = Intent().apply {
                action = "com.morefun.ysdk.service"
                setPackage("com.morefun.ysdk")
            }

            val success = withContext(Dispatchers.Main) {
                (context as Application).bindService(intent, connection, Context.BIND_AUTO_CREATE)
            }

            if (!success) {
                debugOnly {
                    Log.e("MorefunPosManager", "bindService failed. Retrying in 2s...")
                }
                delay(2000)
                isBindingInProgress = false
                bindDeviceService() // retry once
            }
        }
    }

    private val connection: ServiceConnection = object : ServiceConnection {
        override fun onServiceDisconnected(name: ComponentName) {
            _deviceServiceEngine = null
            bindDeviceService()
        }

        override fun onServiceConnected(name: ComponentName, service: IBinder) {
            _deviceServiceEngine = DeviceServiceEngine.Stub.asInterface(service)
            isBindingInProgress = false
            linkToDeath(service)
        }

        private fun linkToDeath(service: IBinder) {
            try {
                service.linkToDeath({
                    _deviceServiceEngine = null
                    bindDeviceService()
                }, 0)
            } catch (e: RemoteException) {
                e.printStackTrace()
            }
        }
    }

}