package net.gbs.gbswarehouse.domain.usecase.receiving

import net.gbs.gbswarehouse.domain.repository.ReceivingRepository
import javax.inject.Inject

class SyncSAPPurchaseOrderRawMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPPurchaseOrderRawMaterial()
}

class SyncSAPPurchaseOrderSparePartsUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPPurchaseOrderSpareParts()
}

class SyncSAPPurchaseOrderPackagingMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPPurchaseOrderPackagingMaterial()
}

class SyncSAPPurchaseOrderPoultryMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPPurchaseOrderPoultryMaterial()
}

class SyncSAPProductionOrderFeedMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPProductionOrderFeedMaterial()
}

class SyncSAPProductionOrderPlasticMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPProductionOrderPlasticMaterial()
}

class SyncSAPReturnOrderSparePartsUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPReturnOrderSpareParts()
}

class SyncSAPTransitOrderMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPTransitOrderMaterial()
}

class SyncSAPSalesOrderFeedItemsUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPSalesOrderFeedItems()
}

class SyncSAPSalesOrderPlasticItemsUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPSalesOrderPlasticItems()
}

class SyncSAPTransferOrderMaterialUseCase @Inject constructor(
    private val repository: ReceivingRepository
) {
    suspend operator fun invoke() = repository.syncSAPTransferOrderMaterial()
}
