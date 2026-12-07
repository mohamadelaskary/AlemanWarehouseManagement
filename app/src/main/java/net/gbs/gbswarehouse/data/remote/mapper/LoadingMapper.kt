package net.gbs.gbswarehouse.data.remote.mapper

import net.gbs.gbswarehouse.data.remote.dto.response.LoadingOrderDto
import net.gbs.gbswarehouse.data.remote.dto.response.LoadingOrderLineDto
import net.gbs.gbswarehouse.domain.model.LoadingOrder
import net.gbs.gbswarehouse.domain.model.OrderItem

/**
 * Mapping for `api/Conveyors/GetLoadingOrders`.
 *
 * suggestedBags -> requiredQuantity, loadedBags -> loadedQuantity,
 * materialDescription -> item name, carNo -> vehicle number.
 */
fun LoadingOrderDto.toDomain(): LoadingOrder = LoadingOrder(
    id = goodsReceiptId.toLong(),
    orderNumber = receiptNo,
    vehicleNumber = carNo,
    items = lines.map { it.toDomain() },
    status = status,
    shippingPointCode = shippingPointCode,
    workerGroupCode = workerGroupCode,
    createdAt = createdAt,
    orderType = orderType,
    loadingStatus = loadingStatus
)

fun LoadingOrderLineDto.toDomain(): OrderItem = OrderItem(
    id = goodsReceiptLineId,
    name = materialDescription ?: materialCode.orEmpty(),
    requiredQuantity = suggestedBags ?: 0,
    loadedQuantity = loadedBags,
    salesOrder = salesOrder,
    salesOrderItem = salesOrderItem,
    materialCode = materialCode,
    itemText = itemText,
    quantity = quantity,
    uom = uom,
    plantCode = plantCode,
    bagLengthMm = bagLengthMm ?: 0,
    bagWeightKg = bagWeightKg ?: 0.0,
    remainingSuggestedBags = remainingSuggestedBags ?: 0,
    availableBags = availableBags,
    loadingStatus = loadingStatus
)
