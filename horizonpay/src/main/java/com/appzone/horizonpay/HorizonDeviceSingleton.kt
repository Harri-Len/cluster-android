package com.appzone.horizonpay

import com.horizonpay.smartpossdk.aidl.IAidlDevice

class HorizonDeviceSingleton{
    companion object {
        private var devicePrinter : IAidlDevice? = null

        fun setDevice(iAidlDevice: IAidlDevice?){
            devicePrinter = iAidlDevice
        }

        fun getDevice() : IAidlDevice?{
            return devicePrinter
        }
    }
}