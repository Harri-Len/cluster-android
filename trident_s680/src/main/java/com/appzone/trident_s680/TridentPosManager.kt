package com.appzone.trident_s680

import android.content.Context
import android.os.Build
import android.util.Log
import com.appzone.trident_s680.emv.EmvUtils
import com.cluster.core.ui.CreditClubActivity
import com.cluster.core.ui.widget.DialogProvider
import com.cluster.core.util.debugOnly
import com.cluster.pos.PosManager
import com.cluster.pos.PosManagerCompanion
import com.cluster.pos.PosParameter
import com.cluster.pos.card.CardReader
import com.cluster.pos.extensions.aid15
import com.cluster.pos.extensions.appVersion18
import com.cluster.pos.extensions.ddol20
import com.cluster.pos.extensions.defaultTacValue29
import com.cluster.pos.extensions.exponent38
import com.cluster.pos.extensions.hash39
import com.cluster.pos.extensions.hashAlgorithm36
import com.cluster.pos.extensions.hexByte
import com.cluster.pos.extensions.hexBytes
import com.cluster.pos.extensions.keyAlgorithm40
import com.cluster.pos.extensions.keyIndex32
import com.cluster.pos.extensions.maxTargetDomestic25
import com.cluster.pos.extensions.modulus37
import com.cluster.pos.extensions.offlineThresholdDomestic24
import com.cluster.pos.extensions.rid35
import com.cluster.pos.extensions.tacDenial30
import com.cluster.pos.extensions.tacOnline31
import com.cluster.pos.extensions.targetPercentageDomestic27
import com.cluster.pos.extensions.tflDomestic22
import com.cluster.pos.printer.PosPrinter
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.trendit.basesdk.POSDeviceManager
import com.trendit.basesdk.device.emv.AID
import com.trendit.basesdk.device.emv.CAPK
import com.trendit.basesdk.device.emv.TransType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class TridentPosManager(
    private val activity: CreditClubActivity,
) : PosManager, KoinComponent {
    private val posParameter: PosParameter by inject()
    private val emvDevice by lazy {
        POSDeviceManager.getInstance().emvDevice ?: throw IllegalStateException("EMV device not initialized")
    }
    override val sessionData = PosManager.SessionData()
    override val cardReader: CardReader by lazy {
        TridentCardReader(
            activity = activity,
            sessionData = sessionData,
            defaultPosParameter = posParameter,
            emvDevice = emvDevice
        )
    }
    override suspend fun loadEmv() {
        withContext(Dispatchers.Main){
            suspendCoroutine<Unit> { continuation ->
                loadDefaultAID()
                loadDefaultCAPK()
                loadAid()
                loadCapk()
                continuation.resume(Unit)
            }
        }
    }

    private fun loadDefaultAID(){
        val list = EmvUtils.getDefaultAIDList()
        for (aid in list) {
            emvDevice.addAID(aid)
        }
    }

    private fun loadDefaultCAPK(){
        val list = EmvUtils.getDefaultCAPKList()
        for (capk in list) {
            emvDevice.addCAPK(capk)
        }
    }
    private fun loadAid(){
        emvDevice.removeAllAID()
        val jsonArray = posParameter.emvAidList ?: return
        val arrayLength = jsonArray.length()
        for (i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val aid = AID()
            aid.aid = jsonObject.aid15.hexBytes
            aid.appVerNum = jsonObject.appVersion18.hexBytes
            aid.tacOnline = jsonObject.tacOnline31.hexBytes
            aid.tacDecline = jsonObject.tacDenial30.hexBytes
            aid.tacDefault =  jsonObject.defaultTacValue29.hexBytes
            aid.maxTargetPercent = jsonObject.maxTargetDomestic25.hexByte.toInt()
            aid.targetPercent = jsonObject.targetPercentageDomestic27.hexByte.toInt()
            aid.termDDOL = jsonObject.ddol20.prependLength.hexBytes
            aid.riskManData = byteArrayOf(0x6C, 0xFF.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00)
            aid.floorLimit = jsonObject.tflDomestic22.hexBytes
            aid.threshold = jsonObject.offlineThresholdDomestic24.hexBytes
            aid.cvmRequiredLimit = "000000000000".hexBytes
            emvDevice.addAID(aid)
        }
    }

    private inline val String.prependLength get() = "${length / 2}${this}"
    private fun loadCapk(){
        emvDevice.removeAllCAPK()
        val jsonArray = posParameter.capkList ?: return
        val arrayLength = jsonArray.length()
        for(i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val capk = CAPK()
            capk.rid = jsonObject.rid35.hexBytes
            capk.capkIndex = jsonObject.keyIndex32.hexByte
            capk.module =  jsonObject.modulus37.replace("\n", "").hexBytes
            capk.hashIndex = jsonObject.hashAlgorithm36.hexByte
            capk.arithIndex = jsonObject.keyAlgorithm40.hexByte
            capk.expireDate = "251231"
            capk.checkSum = jsonObject.hash39.hexBytes
            capk.exponent = jsonObject.exponent38.hexBytes
            emvDevice.addCAPK(capk)
        }
    }
    override fun cleanUpEmv() {
        emvDevice.processEnd()
        cardReader.endWatch()
    }
    companion object : PosManagerCompanion {
        override val id = "TridentPOS"
        override val deviceType: Int
            get() = 10
        override val module: Module = module {
            factory<PosManager> { (activity: CreditClubActivity) ->
                TridentPosManager(activity)
            }
            factory<PosPrinter> { (context: Context, dialogProvider: DialogProvider) ->
                TridentPrinter(context, dialogProvider)
            }
        }
        override fun isCompatible(context: Context): Boolean {
            return try{
                val cardDevice = POSDeviceManager.getInstance().iccCardDevice
                cardDevice.isCardExist
                true
            }catch (err : Exception){
                debugOnly { Log.e("TridentPos", err.message, err) }
                FirebaseCrashlytics.getInstance().recordException(err)
                false
            }
        }
        override fun setup(context: Context) {
        }
    }
}