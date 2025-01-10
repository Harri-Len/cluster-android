package com.cluster.core.config

sealed class PermissionResult {
    object PermissionGranted : PermissionResult()
    object PermissionDenied : PermissionResult()
    object PermissionDeniedPermanently : PermissionResult()
}