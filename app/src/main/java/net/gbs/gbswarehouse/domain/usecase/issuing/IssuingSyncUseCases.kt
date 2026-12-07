package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class SyncSAPReturnOrderSparePartsUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke() = repository.syncSAPReturnOrderSpareParts()
}

class SyncSAPSalesOrderFeedItemsUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke() = repository.syncSAPSalesOrderFeedItems()
}

class SyncSAPSalesOrderPlasticItemsUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke() = repository.syncSAPSalesOrderPlasticItems()
}

class SyncSAPTransferOrderMaterialUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke() = repository.syncSAPTransferOrderMaterial()
}
