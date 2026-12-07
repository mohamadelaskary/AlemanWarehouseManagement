package net.gbs.gbswarehouse.data.fake

import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.core.network.safeApiCall
import net.gbs.gbswarehouse.data.remote.api.ApiService
import net.gbs.gbswarehouse.data.remote.dto.response.LoadingRunDto
import net.gbs.gbswarehouse.data.remote.mapper.toDomain
import net.gbs.gbswarehouse.data.remote.mapper.toDto
import net.gbs.gbswarehouse.domain.model.BagType
import net.gbs.gbswarehouse.domain.model.Conveyor
import net.gbs.gbswarehouse.domain.model.ConveyorSettings
import net.gbs.gbswarehouse.domain.model.DamageReason
import net.gbs.gbswarehouse.domain.model.LoadingOperation
import net.gbs.gbswarehouse.domain.model.LoadingOrder
import net.gbs.gbswarehouse.domain.model.OrderItem
import net.gbs.gbswarehouse.domain.repository.LoadingRepository
import net.gbs.gbswarehouse.domain.repository.PlcDataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orders come from `api/Conveyors/GetLoadingOrders`.
 * Conveyor and operation state is streamed from `api/Conveyors/Stream`.
 */
@Singleton
class LoadingRepositoryImpl @Inject constructor(
    private val plcDataSource: PlcDataSource,
    private val api: ApiService
) : LoadingRepository {

    override val conveyors = plcDataSource.conveyors
    override val operations = plcDataSource.operations
    override val events = plcDataSource.events
    override val streamStatus = plcDataSource.streamStatus
    override val loadingOrders = plcDataSource.loadingOrders
    override val ordersStreamStatus = plcDataSource.ordersStreamStatus

    override suspend fun getOrders(): NetworkResult<List<LoadingOrder>> =
        plcDataSource.getOrders()

    override fun getCachedOrders(): List<LoadingOrder>? {
        val cached = loadingOrders.value
        return if (cached.isEmpty()) null else cached.map(::withLiveProgress)
    }

    override suspend fun getOrderDetails(orderId: Int): NetworkResult<LoadingOrder> {
        val refreshed = getOrders()
        if (refreshed is NetworkResult.Success) {
            val order = refreshed.data.firstOrNull { it.id == orderId.toLong() || it.id.toInt() == orderId }
                ?: loadingOrders.value.firstOrNull { it.id == orderId.toLong() || it.id.toInt() == orderId }
            return order?.let { NetworkResult.Success(withLiveProgress(it)) }
                ?: NetworkResult.BusinessError("Loading order not found")
        }
        val cached = loadingOrders.value.firstOrNull { it.id == orderId.toLong() || it.id.toInt() == orderId }
        if (cached != null) return NetworkResult.Success(withLiveProgress(cached))
        return when (refreshed) {
            is NetworkResult.Success -> NetworkResult.BusinessError("Loading order not found")
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(refreshed.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(refreshed.code, refreshed.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(refreshed.message)
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(refreshed.message)
            is NetworkResult.Loading -> NetworkResult.Loading
        }
    }

    private fun withLiveProgress(order: LoadingOrder): LoadingOrder = order.copy(
        items = order.items.map { item ->
            val operations = plcDataSource.operations.value
            val live = operations
                .filter { op ->
                    (op.orderId > 0 && (op.orderId.toLong() == order.id || op.orderId == order.id.toInt())) ||
                        (op.orderNumber.isNotBlank() && op.orderNumber == order.orderNumber)
                }
                .filter { op ->
                    (op.itemId > 0 && op.itemId == item.id) ||
                        (op.salesOrderItem != null && op.salesOrderItem == item.salesOrderItem) ||
                        (op.materialCode != null && op.materialCode == item.materialCode)
                }
                .maxByOrNull { it.requiredQuantity }
                ?: operations.firstOrNull {
                    (it.orderId.toLong() == order.id || it.orderId == order.id.toInt()) && it.itemId == item.id
                }
            if (live == null) {
                item
            } else {
                item.copy(
                    requiredQuantity = live.requiredQuantity,
                    loadedQuantity = live.loadedQuantity.coerceIn(0, live.requiredQuantity)
                )
            }
        }
    )

    override suspend fun startLoading(
        order: LoadingOrder,
        item: OrderItem,
        conveyor: Conveyor,
        qty: Int
    ): NetworkResult<LoadingOperation> = plcDataSource.startLoading(order, item, conveyor, qty)

    override suspend fun pauseLoading(operationId: String): NetworkResult<LoadingOperation> =
        plcDataSource.pauseLoading(operationId)

    override suspend fun resumeLoading(operationId: String): NetworkResult<LoadingOperation> =
        plcDataSource.resumeLoading(operationId)

    override suspend fun manualStart(conveyorId: Int): NetworkResult<Conveyor> =
        plcDataSource.manualStart(conveyorId)

    override suspend fun manualStop(conveyorId: Int): NetworkResult<Conveyor> =
        plcDataSource.manualStop(conveyorId)

    override suspend fun stopConveyor(conveyorId: String): NetworkResult<Unit> =
        plcDataSource.stopConveyor(conveyorId)

    override suspend fun manualReverse(conveyorId: Int): NetworkResult<Conveyor> =
        plcDataSource.manualReverse(conveyorId)

    override suspend fun reverse(conveyorId: Int): NetworkResult<Conveyor> =
        plcDataSource.reverse(conveyorId)

    override suspend fun stopReverse(conveyorId: Int): NetworkResult<Conveyor> =
        plcDataSource.stopReverse(conveyorId)

    override suspend fun pauseConveyor(conveyorId: String): NetworkResult<Unit> =
        plcDataSource.pauseConveyor(conveyorId)

    override suspend fun resumeConveyor(conveyorId: String): NetworkResult<Unit> =
        plcDataSource.resumeConveyor(conveyorId)

    override suspend fun incrementDamagedBags(runId: String): NetworkResult<Unit> =
        plcDataSource.incrementDamagedBags(runId)

    override suspend fun decrementDamagedBags(runId: String): NetworkResult<Unit> =
        plcDataSource.decrementDamagedBags(runId)

    override suspend fun getDamageReasons(): NetworkResult<List<DamageReason>> =
        plcDataSource.getDamageReasons()

    override suspend fun confirmDamagedBags(runId: String, damagedQty: Int, reason: String, note: String): NetworkResult<Unit> =
        plcDataSource.confirmDamagedBags(runId, damagedQty, reason, note)

    override suspend fun startReplacement(runId: String): NetworkResult<LoadingRunDto> =
        plcDataSource.startReplacement(runId)

    override suspend fun skipReplacement(runId: String): NetworkResult<LoadingRunDto> =
        plcDataSource.skipReplacement(runId)

    override suspend fun addOnePack(operationId: String): NetworkResult<LoadingOperation> =
        plcDataSource.addOnePack(operationId)

    override suspend fun reportFailure(
        operationId: String,
        reason: String
    ): NetworkResult<LoadingOperation> = plcDataSource.reportFailure(operationId, reason)

    override suspend fun getConveyors(): NetworkResult<List<Conveyor>> =
        plcDataSource.getConveyors()

    override suspend fun getConveyor(conveyorId: String): NetworkResult<Conveyor> =
        safeApiCall { api.getConveyor(conveyorId) }
            .map { response -> response.data?.toDomain() ?: throw IllegalStateException("Conveyor not found") }

    override suspend fun resetConveyorFault(conveyorId: String): NetworkResult<Unit> =
        plcDataSource.resetConveyorFault(conveyorId)

    override suspend fun getConveyorSettings(conveyorId: String): NetworkResult<ConveyorSettings> =
        safeApiCall { api.getConveyorSettings(conveyorId) }
            .map { response -> response.data?.toDomain() ?: throw IllegalStateException("Settings not found") }

    override suspend fun updateConveyorSettings(
        conveyorId: String,
        settings: ConveyorSettings
    ): NetworkResult<ConveyorSettings> =
        safeApiCall { api.updateConveyorSettings(conveyorId, settings.toDto()) }
            .map { response -> response.data?.toDomain() ?: settings }

    override suspend fun getBagTypes(): NetworkResult<List<BagType>> =
        safeApiCall { api.getBagTypes() }
            .map { response -> response.data?.map { it.toDomain() } ?: emptyList() }

    override suspend fun getLoadingRunsReport(): NetworkResult<List<LoadingRunDto>> =
        safeApiCall { api.getLoadingRunsReport() }
            .map { response -> response.data ?: emptyList() }

    override fun getOperation(operationId: String): LoadingOperation? =
        plcDataSource.getOperation(operationId)

    override fun getActiveOperation(): LoadingOperation? =
        plcDataSource.getActiveOperation()
}
