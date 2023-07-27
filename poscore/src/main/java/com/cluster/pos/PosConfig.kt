package com.cluster.pos

interface PosConfig {
    var apn: String
    var host: String
    var ip: String
    var port: Int
    var callHome: String
    var terminalId: String
    var supervisorPin: String
    var adminPin: String
    var remoteConnectionInfo: RemoteConnectionInfo
}

//interface RemoteConnectionInfo {
//    val id: String
//    val label: String
//    val key1: String
//    val key2: String
//    val host: String
//    val port: Int
//    val sslEnabled: Boolean
//    val dukptConfig: DukptConfig?
//
//    /**
//     * The request timeout (in seconds)
//     */
//    val timeout: Int
//
//    val nodeName: String?
//    val requeryConfig: RequeryConfig?
//}

interface RemoteConnectionInfo {
    val id: String
    val label: String
    val host: String
    val port: String
    val sslEnabled: Boolean
    val pinEncryption : PinEncryptionConfig?
    val key1: String
    val key2: String

    /**
     * The request timeout (in seconds)
     */
    val timeout: Int

    val nodeName: String?
    val retryConfigurations: List<RetryConfiguration?>
}

interface RequeryConfig {
    val timeout: Int
    val maxRetries: Int
}

interface RetryConfiguration{
    val trigger : String
    val type : Int
    val messageTypeIndicator : String
    val attempts : Int
    val timeout: Int
}

interface PinEncryptionConfig{
    val mode : Int
    val pinConfiguration : DukptConfig?
}

interface DukptConfig {
    val ipek: String
    val ksn: String
}

//object InvalidRemoteConnectionInfo : RemoteConnectionInfo {
//    override val id: String = "invalid"
//    override val label: String = "invalid"
//    override val key1: String = ""
//    override val key2: String = ""
//    override val host: String = "0.0.0.0"
//    override val port: Int = 0
//    override val sslEnabled: Boolean = false
//    override val dukptConfig: DukptConfig? = null
//    override val timeout: Int = 60
//    override val nodeName: String? = null
//    override val requeryConfig: RequeryConfig? = null
//}

object InvalidRemoteConnectionInfos : RemoteConnectionInfo {
    override val id: String = "invalid"
    override val label: String = "invalid"
    override val host: String = "0.0.0.0"
    override val port: String = ""
    override val sslEnabled: Boolean = false
    override val pinEncryption: PinEncryptionConfig? = null
    override val timeout: Int = 60
    override val nodeName: String? = null
    override val retryConfigurations: List<RetryConfiguration?> = listOf()
    override val key1: String = ""
    override val key2: String = ""
}
