package net.gbs.gbswarehouse.data.remote.dto.request

import com.google.gson.annotations.SerializedName

data class CreateBinTransferRequestDto(
    @SerializedName("plantCode") val plantCode: String?,
    @SerializedName("warehouseCode") val warehouseCode: String?,
    @SerializedName("fromStorageBinCode") val fromStorageBinCode: String?,
    @SerializedName("toStorageBinCode") val toStorageBinCode: String?,
    @SerializedName("materialCode") val materialCode: String?,
    @SerializedName("batch") val batch: String?,
    @SerializedName("valuationType") val valuationType: String?,
    @SerializedName("quantity") val quantity: Double?,
    @SerializedName("notes") val notes: String?
)
