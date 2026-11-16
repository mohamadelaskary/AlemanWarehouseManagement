package net.gbs.gbswarehouse.data.remote.dto.response

import com.google.gson.annotations.SerializedName

data class BlindIssueTypeDto(
    @SerializedName("movementType") val movementType: String?,
    @SerializedName("issueType") val issueType: String?,
    @SerializedName("name") val name: String?
)
