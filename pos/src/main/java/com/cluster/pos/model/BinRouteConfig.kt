package com.cluster.pos.model

import android.os.Parcelable
import com.cluster.pos.*
import kotlinx.parcelize.Parcelize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

const val NEW_DEFAULT_COMPONENT_KEY_1 = "3DFB3802940E8A546B3D38610852BA7A"
const val NEW_DEFAULT_COMPONENT_KEY_2 = "0234E39861D3405E7A6B3185BA675873"

fun newNibssNodeNameSet() = setOf("EPMS", "POSVAS", "EPMS_TEST", "POSVAS_TEST")

enum class BinRouteFilter(val type : Int){
    CARD_BIN(0),
    REGEX(1),
}

enum class RetryConfigs(val type : Int){
    REVERSAL(0),
    REQUERY(1)
}

enum class CardScheme(val cardSchemeType : String) {
    VISA("VISA"),
    MASTERCARD("MASTERCARD"),
    VERVE("VERVE"),
    AFRIGOPAY("AFRIGOPAY"),
    NONE("NONE")
}

val CardSchemes = arrayListOf(CardScheme.VISA, CardScheme.MASTERCARD, CardScheme.AFRIGOPAY, CardScheme.VERVE)

@Serializable
data class BinRoutesConfig(
    @SerialName("FilterBy")
    var filterBy: Int,
    @SerialName("FilterValue")
    var filterValue: String,
    @SerialName("RoutingDetails")
    var routes: List<RoutingConnectionInfo>
)

@Serializable
@Parcelize
data class RoutingConnectionInfo(
    @SerialName("Name")
    override val nodeName: String,
    @SerialName("Port")
    override val port: String,
    @SerialName("IP")
    override val host: String,
    @SerialName("EnableSSL")
    override val sslEnabled: Boolean,
    @SerialName("PinEncryption")
    override val pinEncryption: PinEncryptionImpl? = null,
    @SerialName("Timeout")
    override val timeout: Int = 90,
    @SerialName("MinimumAmount")
    var minimumAmount: Double,
    @SerialName("MaximumAmount")
    var maximumAmount: Double,
    @SerialName("RetryConfigurations")
    override val retryConfigurations: List<RetryConfigurationImpl?> = listOf(
        RetryConfigurationImpl(
            timeout = 90,
            trigger = "91",
            messageTypeIndicator = "220",
            type = 1,
            attempts = 2
        )
    ),
    @SerialName("Key1")
    override val key1: String = NEW_DEFAULT_COMPONENT_KEY_1,
    @SerialName("Key2")
    override val key2: String = NEW_DEFAULT_COMPONENT_KEY_2,
) : RemoteConnectionInfo, Parcelable {
    override val id: String get() = nodeName
    override val label: String get() = nodeName
}

@Parcelize
@Serializable
data class NewPosTenant(
    @SerialName("Routes")
    val infoList: List<RoutingConnectionInfo>
) : Parcelable

@Serializable
@Parcelize
data class PinEncryptionImpl(
    @SerialName("Mode")
    override var mode: Int,
    @SerialName("Configuration")
    override var pinConfiguration: PinConfiguration? = null,
) : PinEncryptionConfig, Parcelable

@Serializable
@Parcelize
data class PinConfiguration(
    @SerialName("IPEK")
    override val ipek: String,
    @SerialName("KSN")
    override val ksn: String
) : DukptConfig, Parcelable

@Serializable
@Parcelize
data class RetryConfigurationImpl(
    @SerialName("Timeout")
    override val timeout: Int,
    @SerialName("Trigger")
    override val trigger: String,
    @SerialName("Type")
    override val type: Int,
    @SerialName("MessageTypeIndicator")
    override val messageTypeIndicator: String,
    @SerialName("Attempts")
    override val attempts: Int
) : RetryConfiguration, Parcelable

fun List<BinRoutesConfig>.getCurrentlySupportedRoute(cardPan : String, amount : Double) : RoutingConnectionInfo? {
    var connectionInfo : RoutingConnectionInfo? = null

    // Iterate through filters that filter by regular expressions
    for (binRouteConfig in this.filter { it.filterBy == BinRouteFilter.REGEX.type }) {
        if (getCardSchemeFromRegex(cardPan, binRouteConfig.filterValue)) {
            for (route in binRouteConfig.routes) {
                if (amount in route.minimumAmount .. route.maximumAmount) {
                    connectionInfo = route
                }
            }
        }
    }

    // If no connection info found, try matching card bin routes
    if (connectionInfo == null) {
        for (cardBinRouteConfig in this.filter { it.filterBy == BinRouteFilter.CARD_BIN.type }) {
            if (cardPan.startsWith(cardBinRouteConfig.filterValue)) {
                for (route in cardBinRouteConfig.routes) {
                    if (amount in route.minimumAmount .. route.maximumAmount) {
                        connectionInfo = route
                    }
                }
            }
        }
    }

    return connectionInfo
}

fun getCardSchemeFromRegex(cardPan : String, regularExpression : String) : Boolean {
    return Regex(regularExpression).matches(cardPan)
}