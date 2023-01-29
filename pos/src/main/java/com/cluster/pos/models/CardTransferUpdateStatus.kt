package com.cluster.pos.models

import androidx.room.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Created by Ifedayo Adekoya <iadekoya@appzonegroup.com> on 26/01/2023.
 * Appzone Ltd
 */

@Entity
@Serializable
class CardTransferUpdateStatus {
    @PrimaryKey(autoGenerate = true)
    var id: Long = 0

    @SerialName("Reference")
    var reference: String = ""

    @SerialName("InstitutionCode")
    var institutionCode: String = ""

    @SerialName("ResponseCode")
    var responseCode: String = ""
}

@Dao
interface CardTransferUpdateStatusDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveAll(requestLog: List<CardTransferUpdateStatus>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(cardTransferUpdateStatus: CardTransferUpdateStatus)

    @Delete
    fun delete(cardTransferUpdateStatus: CardTransferUpdateStatus)

    @Query("SELECT * FROM CardTransferUpdateStatus")
    fun all(): List<CardTransferUpdateStatus>
}