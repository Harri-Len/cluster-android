package com.appzone.trident_s680

import android.content.Context
import android.util.Log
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
import com.cluster.pos.extensions.keyAlgorithm40
import com.cluster.pos.extensions.keyIndex32
import com.cluster.pos.extensions.maxTargetDomestic25
import com.cluster.pos.extensions.modulus37
import com.cluster.pos.extensions.rid35
import com.cluster.pos.extensions.tacDenial30
import com.cluster.pos.extensions.tacOnline31
import com.cluster.pos.extensions.targetPercentageDomestic27
import com.cluster.pos.printer.PosPrinter
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.trendit.basesdk.POSDeviceManager
import com.trendit.basesdk.device.emv.AID
import com.trendit.basesdk.device.emv.CAPK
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
                loadAid()
                loadCapk()
                continuation.resume(Unit)
            }
        }
    }
    private fun loadAid(){
        val jsonArray = posParameter.emvAidList ?: return
        val arrayLength = jsonArray.length()
        for (i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val aid = AID()
            aid.aid = jsonObject.aid15.toByteArray()
            aid.appVerNum = jsonObject.appVersion18.toByteArray()
            aid.tacDefault = jsonObject.defaultTacValue29.toByteArray()
            aid.tacOnline = jsonObject.tacOnline31.toByteArray()
            aid.tacDecline = jsonObject.tacDenial30.toByteArray()
            aid.maxTargetPercent = jsonObject.maxTargetDomestic25.hexByte.toInt()
            aid.targetPercent = jsonObject.targetPercentageDomestic27.hexByte.toInt()
            aid.termDDOL = jsonObject.ddol20.toByteArray()
            emvDevice.addAID(aid)
        }
    }
    private fun loadCapk(){
        val jsonArray = posParameter.capkList ?: return
        val arrayLength = jsonArray.length()
        for(i in 0 until arrayLength){
            val jsonObject = jsonArray.getJSONObject(i)
            val capk = CAPK()
            capk.rid = jsonObject.rid35.toByteArray()
            capk.capkIndex = jsonObject.keyIndex32.toByte()
            capk.module = jsonObject.modulus37.toByteArray()
            capk.hashIndex = jsonObject.hashAlgorithm36.toByte()
            capk.arithIndex = jsonObject.keyAlgorithm40.toByte()
            capk.expireDate = "251231"
            capk.checkSum = jsonObject.hash39.toByteArray()
            capk.exponent = jsonObject.exponent38.toByteArray()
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
                POSDeviceManager.getInstance()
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