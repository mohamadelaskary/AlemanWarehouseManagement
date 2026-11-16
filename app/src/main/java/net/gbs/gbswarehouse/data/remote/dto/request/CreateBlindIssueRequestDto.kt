package net.gbs.gbswarehouse.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class CreateBlindIssueRequestDto(
    @SerializedName("movementType") val movementType: String?,
    @SerializedName("plantCode") val plantCode: String?,
    @SerializedName("warehouseCode") val warehouseCode: String?,
    @SerializedName("storageBinCode") val storageBinCode: String?,
    @SerializedName("materialCode") val materialCode: String?,
    @SerializedName("batch") val batch: String?,
    @SerializedName("valuationType") val valuationType: String?,
    @SerializedName("quantity") val quantity: Double,
    @SerializedName("reference") val reference: String?,
    @SerializedName("recipient") val recipient: String?,
    @SerializedName("notes") val notes: String?
)
