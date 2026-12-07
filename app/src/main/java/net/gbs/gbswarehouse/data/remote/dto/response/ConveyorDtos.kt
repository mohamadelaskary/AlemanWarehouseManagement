package net.gbs.gbswarehouse.data.remote.dto.response

data class ConveyorStatusDto(
    val conveyorId: String = "",
    val name: String = "",
    val online: Boolean = false,
    val state: String = "Offline",
    val motorRunning: Boolean = false,
    val reverseRunning: Boolean = false,
    val loadedQty: Int = 0,
    val targetQty: Int = 0,
    val damagedQty: Int = 0,
    val faultCode: Int = 0,
    val faultName: String? = null,
    val faultText: String? = null,
    val sensorBlocked: Boolean = false,
    val remoteEnabled: Boolean = false,
    val runId: String? = null,
    val salesOrder: String? = null,
    val salesOrderItem: String? = null,
    val materialCode: String? = null,
    val runStatus: String? = null,
    val awaitingDamageConfirmation: Boolean = false,
    val parentRunId: String? = null,
    val glitchCount: Int = 0,
    val mergeCount: Int = 0,
    val returnStatus: String? = null,
    val returnedQty: Int = 0,
    val awaitingReplacement: Boolean = false
)

data class StartLoadingRequestDto(
    val goodsReceiptLineId: Int,
    val qty: Int
)

data class ConveyorSettingsDto(
    val beltSpeedMmPerSec: Int = 0,
    val stopDelaySec: Int = 0,
    val minGapMm: Int = 0,
    val sensorOffFilterMs: Int? = null,
    val mergeWindowMs: Int? = null,
    val noiseMaxMs: Int? = null,
    val jogMaxRunSec: Int? = null
)

data class LoadingRunDto(
    val runId: String = "",
    val conveyorId: String = "",
    val receiptNo: String = "",
    val salesOrder: String? = null,
    val salesOrderItem: String? = null,
    val materialCode: String? = null,
    val awaitingDamageConfirmation: Boolean = false,
    val targetQty: Int = 0,
    val loadedQty: Int = 0,
    val status: String = "",
    val faultCode: Int = 0,
    val faultText: String? = null,
    val startedBy: String? = null,
    val startedByUserName: String? = null,
    val startedAt: String? = null,
    val endedAt: String? = null,
    val damagedQty: Int = 0,
    val netLoadedQty: Int = 0,
    val parentRunId: String? = null,
    val glitchCount: Int = 0,
    val mergeCount: Int = 0,
    val returnStatus: String? = null,
    val returnedQty: Int = 0,
    val returnStartedBy: String? = null,
    val returnStartedAt: String? = null,
    val returnEndedAt: String? = null,
    val replacementRunId: String? = null,
    val awaitingReplacement: Boolean = false
)

data class BagTypeDto(
    val id: Int = 0,
    val materialCode: String = "",
    val name: String? = null,
    val lengthMm: Int = 0,
    val widthMm: Int? = null,
    val lengthToleranceUpMm: Int? = null,
    val lengthToleranceDownMm: Int? = null,
    val weightKg: Double? = null
)

data class DamageReasonDto(
    val code: String = "",
    val text: String = ""
)

data class ConfirmDamagedBagsRequestDto(
    val damagedQty: Int,
    val reason: String,
    val note: String
)
