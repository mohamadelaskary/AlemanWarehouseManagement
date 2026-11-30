package net.gbs.gbswarehouse.domain.model

data class FinishedGoodsPlasticOrder(
    val salesOrderNumber: String?,
    val customerCode: String?,
    val customerName: String?,
    val orderDescription: String?,
    val carNo: String?,
    val isFactoryCar: Boolean = false,
    val factoryCarDescription: String?,
    val itemCount: Int?,
    val lines: List<FinishedGoodsPlasticItem> = emptyList()
) {
    val salesOrder: String?
        get() = carNo ?: salesOrderNumber
}

data class FinishedGoodsPlasticItem(
    val customerCode: String?,
    val customerName: String?,
    val orderType: String?,
    val orderDescription: String?,
    val shippingPointCode: String?,
    val salesOrder: String?,
    val itemNo: String?,
    val materialCode: String?,
    val materialDescription: String?,
    val quantity: Double?,
    val receivedQuantity: Double?,
    val remainingQuantity: Double?,
    val uom: String?,
    val plantCode: String?,
    val carNo: String?,
    val scaleNo: String?,
    val factoryCarDescription: String?
)

data class FinishedGoodsPlasticIssueLine(
    val materialCode: String,
    val materialDescription: String,
    val plantCode: String,
    val warehouseCode: String,
    val orderNumber: String,
    val itemNumber: String,
    val remainingQuantity: Double?,
    val orderQuantity: Double?,
    val uom: String,
    val receivedQuantity: Double,
    val workerGroupCode: String? = null,
    val workerGroupName: String? = null,
    val storageBinCode: String? = null,
    val batch: String? = null,
    val valuationType: String? = null,
    val salesOrder: String? = null,
    val itemNo: String? = null
)
