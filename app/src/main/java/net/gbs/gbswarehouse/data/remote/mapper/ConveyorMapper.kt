package net.gbs.gbswarehouse.data.remote.mapper

import net.gbs.gbswarehouse.data.remote.dto.response.*
import net.gbs.gbswarehouse.domain.model.*

fun ConveyorStatusDto.toDomain(): Conveyor {
    val numericId = conveyorId.filter { it.isDigit() }.toIntOrNull() ?: 1
    val normalizedState = state.lowercase().replace(" ", "").replace("_", "").replace("-", "")
    val mappedStatus = if (!online) {
        ConveyorStatus.OFFLINE
    } else when (normalizedState) {
        "idle" -> ConveyorStatus.IDLE
        "running" -> ConveyorStatus.RUNNING
        "paused" -> ConveyorStatus.PAUSED
        "stopping" -> ConveyorStatus.STOPPING
        "completed" -> ConveyorStatus.COMPLETED
        "fault", "error" -> ConveyorStatus.FAULT
        "manual", "manualfwd", "manualforward" -> ConveyorStatus.MANUAL
        "manualreverse", "manualrev", "reverse", "reversing" -> ConveyorStatus.MANUAL_REVERSE
        "jogforward", "jogfwd" -> ConveyorStatus.JOG_FORWARD
        "jogreverse", "jogrev" -> ConveyorStatus.JOG_REVERSE
        else -> if (normalizedState.contains("reverse")) ConveyorStatus.MANUAL_REVERSE else ConveyorStatus.IDLE
    }

    val operation = if (!runId.isNullOrEmpty()) {
        LoadingOperation(
            operationId = runId,
            orderId = 0,
            orderNumber = salesOrder ?: "",
            vehicleNumber = "",
            itemId = 0,
            itemName = materialCode ?: salesOrderItem ?: name,
            conveyorId = numericId,
            conveyorName = name,
            requiredQuantity = targetQty,
            loadedQuantity = loadedQty,
            status = mappedStatus,
            failureReason = if (mappedStatus == ConveyorStatus.FAULT) {
                faultText ?: faultName
            } else null,
            salesOrderItem = salesOrderItem,
            materialCode = materialCode,
            runStatus = runStatus,
            parentRunId = parentRunId,
            returnStatus = returnStatus,
            returnedQty = returnedQty,
            awaitingReplacement = awaitingReplacement
        )
    } else null

    return Conveyor(
        id = numericId,
        conveyorId = conveyorId,
        name = name,
        status = mappedStatus,
        currentOperation = operation,
        online = online,
        faultCode = faultCode,
        faultName = faultName,
        faultText = faultText,
        sensorBlocked = sensorBlocked,
        remoteEnabled = remoteEnabled,
        motorRunning = motorRunning,
        runId = runId,
        salesOrder = salesOrder,
        salesOrderItem = salesOrderItem,
        materialCode = materialCode,
        loadedQty = loadedQty,
        targetQty = targetQty,
        damagedQty = damagedQty,
        awaitingDamageConfirmation = awaitingDamageConfirmation,
        runStatus = runStatus,
        parentRunId = parentRunId,
        returnStatus = returnStatus,
        returnedQty = returnedQty,
        awaitingReplacement = awaitingReplacement
    )
}

fun ConveyorSettingsDto.toDomain(): ConveyorSettings = ConveyorSettings(
    beltSpeedMmPerSec = beltSpeedMmPerSec,
    stopDelaySec = stopDelaySec,
    minGapMm = minGapMm,
    sensorOffFilterMs = sensorOffFilterMs,
    mergeWindowMs = mergeWindowMs,
    noiseMaxMs = noiseMaxMs,
    jogMaxRunSec = jogMaxRunSec
)

fun ConveyorSettings.toDto(): ConveyorSettingsDto = ConveyorSettingsDto(
    beltSpeedMmPerSec = beltSpeedMmPerSec,
    stopDelaySec = stopDelaySec,
    minGapMm = minGapMm,
    sensorOffFilterMs = sensorOffFilterMs,
    mergeWindowMs = mergeWindowMs,
    noiseMaxMs = noiseMaxMs,
    jogMaxRunSec = jogMaxRunSec
)

fun BagTypeDto.toDomain(): BagType = BagType(
    id = id,
    materialCode = materialCode,
    name = name,
    lengthMm = lengthMm,
    widthMm = widthMm,
    lengthToleranceUpMm = lengthToleranceUpMm,
    lengthToleranceDownMm = lengthToleranceDownMm,
    weightKg = weightKg
)

fun DamageReasonDto.toDomain(): DamageReason = DamageReason(
    code = code,
    text = text
)
