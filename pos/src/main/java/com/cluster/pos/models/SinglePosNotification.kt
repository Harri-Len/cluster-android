package com.cluster.pos.models

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.cluster.pos.model.RoutingConnectionInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Entity
@Serializable
data class SinglePosNotification(
    @PrimaryKey(autoGenerate = true)
    var id: Int = 0,

    @SerialName("AgentCode")
    val agentCode : String? = null,

    @SerialName("AppName")
    var appName : String? = null,

    @SerialName("NodeName")
    var nodeName : String? = null,

    @SerialName("PTSP")
    var ptsp : String? = null,

    @SerialName("TerminalID")
    var terminalId : String? = null,

    @SerialName("TerminalMode")
    var terminalMode : String? = null,

    @SerialName("Code")
    var code : String? = null,

    @SerialName("BankName")
    var bankName : String? = null,

    @SerialName("Website")
    var website : String? = null,

    @SerialName("Type")
    val transactionType: String? = null,

    @SerialName("ResponseCode")
    val responseCode: String? = null,

    @SerialName("STAN")
    val stan: String? = null,

    @SerialName("RetrievalReferenceNumber")
    val retrievalReferenceNumber: String? = null,

    @SerialName("Reference")
    val reference: String? = null,

    @SerialName("Amount")
    val amount: Double? = null,

    @SerialName("Currency")
    val currency: String? = null,

    @SerialName("DateTimeOfTransaction")
    val dateTimeOfTransaction: String? = null,

    @SerialName("MerchantDetails")
    var merchantDetails: String? = null,

    @SerialName("MerchantID")
    var merchantID: String? = null,

    @SerialName("Scheme")
    var scheme : String? = null,

    @SerialName("ExpiryDate")
    var expiryDate: String? = null,

    @SerialName("Holder")
    var cardHolderName: String?,

    @SerialName("MaskedPAN")
    var maskedPan: String?,

    @kotlinx.serialization.Transient
    var connectionInfo: RoutingConnectionInfo? = null,
)

@Dao
interface SinglePosNotificationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveAll(SinglePosNotifications: List<SinglePosNotification>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(SinglePosNotification: SinglePosNotification) : Long

    @Update
    fun update(SinglePosNotification: SinglePosNotification)

    @Delete
    fun delete(SinglePosNotification: SinglePosNotification)

    @Query("DELETE FROM SinglePosNotification")
    fun deleteAll()

    @Query("Delete from SinglePosNotification where id >= :start AND ID <= :end")
    fun deleteRange(start: Int, end: Int)

    @Query("DELETE from SinglePosNotification where id = :id")
    fun delete(id: Int)

    @Query("SELECT * FROM SinglePosNotification")
    fun allAsync(): Flow<List<SinglePosNotification>>

    @Query("SELECT * FROM SinglePosNotification")
    suspend fun all(): List<SinglePosNotification>

    @Query("SELECT COUNT(*) FROM SinglePosNotification")
    suspend fun count(): Long
}
