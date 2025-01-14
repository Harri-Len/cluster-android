package com.cluster.core.config

import android.Manifest
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class BluetoothPermission(private val activity: AppCompatActivity) {
    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>
    private var permissionResultCallback: ((PermissionResult) -> Unit)? = null

    init {
        permissionLauncher = activity.registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val allGranted = permissions.values.all { it }
            val anyPermanentlyDenied = permissions.keys.any {
                ActivityCompat.shouldShowRequestPermissionRationale(activity, it).not()
            }

            val result = when {
                allGranted -> PermissionResult.PermissionGranted
                anyPermanentlyDenied -> PermissionResult.PermissionDeniedPermanently
                else -> PermissionResult.PermissionDenied
            }

            permissionResultCallback?.invoke(result)
        }
    }

    suspend fun requestPermission(): PermissionResult {
        return suspendCancellableCoroutine { continuation ->
            permissionResultCallback = { result ->
                continuation.resume(result)
            }

            val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN,
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(
                    Manifest.permission.BLUETOOTH,
                    Manifest.permission.BLUETOOTH_ADMIN
                )
            }

            permissionLauncher.launch(permissions)
        }
    }
}


fun PermissionResult.getBluetoothMessage(): String = when (this) {
    is PermissionResult.PermissionGranted -> {
        "Bluetooth access granted"
    }
    is PermissionResult.PermissionDenied -> {
        "Bluetooth access is required to use mPOS"
    }
    is PermissionResult.PermissionDeniedPermanently -> {
        "Bluetooth access is required to use mPOS.\n" +
                "Please manually go to settings and enable permission(s)"
    }
}