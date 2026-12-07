package net.gbs.gbswarehouse.data.fake

import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.core.network.safeApiCall
import net.gbs.gbswarehouse.data.remote.api.ApiService
import net.gbs.gbswarehouse.data.remote.dto.response.ConfirmDamagedBagsRequestDto
import net.gbs.gbswarehouse.data.remote.dto.response.ConveyorStatusDto
import net.gbs.gbswarehouse.data.remote.dto.response.LoadingOrderDto
import net.gbs.gbswarehouse.data.remote.dto.response.LoadingRunDto
import net.gbs.gbswarehouse.data.remote.dto.response.StartLoadingRequestDto
import net.gbs.gbswarehouse.domain.model.DamageReason
import net.gbs.gbswarehouse.data.remote.mapper.toDomain
import net.gbs.gbswarehouse.data.remote.stream.ConveyorStreamClient
import net.gbs.gbswarehouse.domain.model.Conveyor
import net.gbs.gbswarehouse.domain.model.ConveyorStatus
import net.gbs.gbswarehouse.domain.model.LoadingEvent
import net.gbs.gbswarehouse.domain.model.LoadingOperation
import net.gbs.gbswarehouse.domain.model.LoadingOrder
import net.gbs.gbswarehouse.domain.model.OrderItem
import net.gbs.gbswarehouse.domain.model.StreamStatus
import net.gbs.gbswarehouse.domain.repository.PlcDataSource
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Server-backed PLC data source.
 *
 * Live conveyor statuses are pushed through `api/Conveyors/Stream`
 * while loading orders / details are pulled from `api/Conveyors/GetLoadingOrders`
 * alongside API snapshots and fallback polling.
 */
@Singleton
class PlcDataSourceImpl @Inject constructor(
    private val api: ApiService,
    private val streamClient: ConveyorStreamClient
) : PlcDataSource {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val gson = Gson()

    private val _conveyors = MutableStateFlow<List<Conveyor>>(emptyList())
    override val conveyors: StateFlow<List<Conveyor>> = _conveyors.asStateFlow()

    private val _operations = MutableStateFlow<List<LoadingOperation>>(emptyList())
    override val operations: StateFlow<List<LoadingOperation>> = _operations.asStateFlow()

    private val _events = MutableSharedFlow<LoadingEvent>(extraBufferCapacity = 64)
    override val events: SharedFlow<LoadingEvent> = _events.asSharedFlow()

    private val _streamStatus = MutableStateFlow(StreamStatus.OFFLINE)
    override val streamStatus: StateFlow<StreamStatus> = _streamStatus.asStateFlow()

    private val _loadingOrders = MutableStateFlow<List<LoadingOrder>>(emptyList())
    override val loadingOrders: StateFlow<List<LoadingOrder>> = _loadingOrders.asStateFlow()

    private val _ordersStreamStatus = MutableStateFlow(StreamStatus.OFFLINE)
    override val ordersStreamStatus: StateFlow<StreamStatus> = _ordersStreamStatus.asStateFlow()

    init {
        refreshConveyors()
        refreshOrders()
        observeStream()
        observeLoadingOrdersStream()
        observeStreamStatus()
        startFallbackPolling()
    }

    private fun observeStreamStatus() {
        scope.launch {
            streamClient.status.collect { status ->
                _streamStatus.value = when (status) {
                    ConveyorStreamClient.Status.LIVE -> StreamStatus.LIVE
                    ConveyorStreamClient.Status.CONNECTING -> StreamStatus.CONNECTING
                    ConveyorStreamClient.Status.DISCONNECTED -> StreamStatus.OFFLINE
                }
            }
        }
    }

    private fun observeStream() {
        scope.launch {
            streamClient.conveyorUpdates().collect { update ->
                applyStreamUpdate(update)
            }
        }
    }

    private fun observeLoadingOrdersStream() {
        scope.launch {
            streamClient.loadingOrdersStream().collect { payload ->
                applyOrdersStreamUpdate(payload)
            }
        }
    }

    private fun applyOrdersStreamUpdate(payload: String) {
        val root = runCatching { JsonParser.parseString(payload) }.getOrNull() ?: return
        if (!root.isJsonObject) return
        val obj = root.asJsonObject
        val type = obj.get("type")?.asString ?: ""
        val currentOrders = _loadingOrders.value.toMutableList()

        when (type) {
            "loadingOrders" -> {
                val ordersArray = obj.getAsJsonArray("orders")
                if (ordersArray != null) {
                    val parsed = ordersArray.mapNotNull {
                        runCatching { gson.fromJson(it, LoadingOrderDto::class.java).toDomain() }.getOrNull()
                    }
                    _loadingOrders.value = parsed
                    _ordersStreamStatus.value = StreamStatus.LIVE
                }
            }
            "loadingOrder" -> {
                val orderObj = obj.getAsJsonObject("order")
                if (orderObj != null) {
                    val order = runCatching { gson.fromJson(orderObj, LoadingOrderDto::class.java).toDomain() }.getOrNull()
                    if (order != null) {
                        val index = currentOrders.indexOfFirst { it.id == order.id }
                        if (index >= 0) {
                            currentOrders[index] = order
                        } else {
                            currentOrders.add(order)
                        }
                        _loadingOrders.value = currentOrders
                        _ordersStreamStatus.value = StreamStatus.LIVE
                    }
                }
            }
            "loadingOrderRemoved" -> {
                val id = obj.get("goodsReceiptId")?.asLong ?: obj.get("goodsReceiptId")?.asInt?.toLong() ?: 0L
                if (id > 0L) {
                    currentOrders.removeAll { it.id == id }
                    _loadingOrders.value = currentOrders
                    _ordersStreamStatus.value = StreamStatus.LIVE
                }
            }
        }
    }

    /** Keeps data fresh while the push stream is reconnecting. */
    private fun startFallbackPolling() {
        scope.launch {
            while (true) {
                delay(FALLBACK_POLL_INTERVAL_MS)
                if (_streamStatus.value != StreamStatus.LIVE) {
                    getConveyors()
                }
                if (_ordersStreamStatus.value != StreamStatus.LIVE) {
                    getOrders()
                }
            }
        }
    }

    private fun refreshConveyors() {
        scope.launch {
            getConveyors()
        }
    }

    private fun refreshOrders() {
        scope.launch {
            getOrders()
        }
    }

    /** Upserts one streamed conveyor and derives operations/events from the change. */
    private fun applyStreamUpdate(update: ConveyorStatusDto) {
        val incoming = update.toDomain()
        val current = _conveyors.value
        val existing = current.firstOrNull {
            it.conveyorId.equals(incoming.conveyorId, ignoreCase = true)
        }
        val updated = if (existing == null) {
            current + incoming
        } else {
            current.map {
                if (it.conveyorId.equals(incoming.conveyorId, ignoreCase = true)) incoming else it
            }
        }
        _conveyors.value = updated
        _operations.value = updated.mapNotNull { it.currentOperation }

        val previous = existing?.currentOperation
        val operation = incoming.currentOperation
        if (operation != null) {
            if (previous != null && operation.loadedQuantity > previous.loadedQuantity) {
                _events.tryEmit(LoadingEvent.BagCounted(operation.operationId, operation.loadedQuantity))
            }
            if (operation.status == ConveyorStatus.COMPLETED && previous?.status != ConveyorStatus.COMPLETED) {
                _events.tryEmit(LoadingEvent.Completed(operation))
            }
            if (operation.status == ConveyorStatus.ERROR && previous?.status != ConveyorStatus.ERROR) {
                _events.tryEmit(LoadingEvent.Failed(operation))
            }
        }
        _events.tryEmit(LoadingEvent.ConveyorStatusChanged(incoming))
    }

    override suspend fun getConveyors(): NetworkResult<List<Conveyor>> {
        val result = safeApiCall { api.getConveyors() }
        return when (result) {
            is NetworkResult.Success -> {
                val list = result.data.data?.map { it.toDomain() } ?: emptyList()
                _conveyors.value = list
                val ops = list.mapNotNull { conv -> conv.currentOperation }
                _operations.value = ops
                NetworkResult.Success(list)
            }
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun getOrders(): NetworkResult<List<LoadingOrder>> {
        _ordersStreamStatus.value = StreamStatus.CONNECTING
        val result = safeApiCall { api.getLoadingOrders() }
            .map { response -> response.data?.map { it.toDomain() } ?: emptyList() }
        if (result is NetworkResult.Success) {
            _loadingOrders.value = result.data
            _ordersStreamStatus.value = StreamStatus.LIVE
        } else {
            _ordersStreamStatus.value = StreamStatus.OFFLINE
        }
        return result
    }

    private fun findConveyorIdForOperation(operationId: String): String {
        val op = _operations.value.firstOrNull { it.operationId == operationId }
        if (op != null) {
            val conv = _conveyors.value.firstOrNull { it.id == op.conveyorId }
            if (conv != null) return conv.conveyorId
            return "C${op.conveyorId}"
        }
        return "C1"
    }

    override suspend fun startLoading(
        order: LoadingOrder,
        item: OrderItem,
        conveyor: Conveyor,
        qty: Int
    ): NetworkResult<LoadingOperation> {
        val req = StartLoadingRequestDto(
            goodsReceiptLineId = item.id,
            qty = qty
        )
        val result = safeApiCall { api.startConveyor(conveyor.conveyorId, req) }
        refreshConveyors()
        refreshOrders()
        val run = (result as? NetworkResult.Success)?.data?.data
        val op = LoadingOperation(
            operationId = run?.runId ?: "OP-${conveyor.id}",
            orderId = order.id.toInt(),
            orderNumber = order.orderNumber,
            vehicleNumber = order.vehicleNumber,
            itemId = item.id,
            itemName = item.name,
            conveyorId = conveyor.id,
            conveyorName = conveyor.name,
            requiredQuantity = qty,
            loadedQuantity = run?.loadedQty ?: 0,
            status = ConveyorStatus.RUNNING,
            salesOrderItem = item.salesOrderItem,
            materialCode = item.materialCode
        )
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(op)
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun pauseLoading(operationId: String): NetworkResult<LoadingOperation> {
        val conveyorId = findConveyorIdForOperation(operationId)
        val result = safeApiCall { api.pauseConveyor(conveyorId) }
        refreshConveyors()
        val op = getOperation(operationId) ?: LoadingOperation(
            operationId = operationId, orderId = 0, orderNumber = "", vehicleNumber = "",
            itemId = 0, itemName = "", conveyorId = 1, conveyorName = "",
            requiredQuantity = 0, loadedQuantity = 0, status = ConveyorStatus.PAUSED
        )
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(op.copy(status = ConveyorStatus.PAUSED))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun resumeLoading(operationId: String): NetworkResult<LoadingOperation> {
        val conveyorId = findConveyorIdForOperation(operationId)
        val result = safeApiCall { api.resumeConveyor(conveyorId) }
        refreshConveyors()
        val op = getOperation(operationId) ?: LoadingOperation(
            operationId = operationId, orderId = 0, orderNumber = "", vehicleNumber = "",
            itemId = 0, itemName = "", conveyorId = 1, conveyorName = "",
            requiredQuantity = 0, loadedQuantity = 0, status = ConveyorStatus.RUNNING
        )
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(op.copy(status = ConveyorStatus.RUNNING))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun manualStart(conveyorId: Int): NetworkResult<Conveyor> {
        val result = safeApiCall { api.manualStartConveyor("C$conveyorId") }
        refreshConveyors()
        val conv = _conveyors.value.firstOrNull { it.id == conveyorId }
            ?: Conveyor(id = conveyorId, name = "Conveyor $conveyorId", status = ConveyorStatus.MANUAL)
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(conv.copy(status = ConveyorStatus.MANUAL))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun manualStop(conveyorId: Int): NetworkResult<Conveyor> {
        val result = safeApiCall { api.manualStopConveyor("C$conveyorId") }
        refreshConveyors()
        val conv = _conveyors.value.firstOrNull { it.id == conveyorId }
            ?: Conveyor(id = conveyorId, name = "Conveyor $conveyorId", status = ConveyorStatus.IDLE)
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(conv.copy(status = ConveyorStatus.IDLE))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun stopConveyor(conveyorId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.stopConveyor(conveyorId) }
        refreshConveyors()
        return result.map { }
    }

    override suspend fun manualReverse(conveyorId: Int): NetworkResult<Conveyor> {
        val result = safeApiCall { api.manualReverseConveyor("C$conveyorId") }
        refreshConveyors()
        val conv = _conveyors.value.firstOrNull { it.id == conveyorId }
            ?: Conveyor(id = conveyorId, name = "Conveyor $conveyorId", status = ConveyorStatus.MANUAL_REVERSE)
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(conv.copy(status = ConveyorStatus.MANUAL_REVERSE))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun reverse(conveyorId: Int): NetworkResult<Conveyor> {
        refreshConveyors()
        val conv = _conveyors.value.firstOrNull { it.id == conveyorId }
            ?: Conveyor(id = conveyorId, name = "Conveyor $conveyorId", status = ConveyorStatus.REVERSE)
        return NetworkResult.Success(conv.copy(status = ConveyorStatus.REVERSE))
    }

    override suspend fun stopReverse(conveyorId: Int): NetworkResult<Conveyor> {
        val result = safeApiCall { api.stopReverseConveyor("C$conveyorId") }
        refreshConveyors()
        val conv = _conveyors.value.firstOrNull { it.id == conveyorId }
            ?: Conveyor(id = conveyorId, name = "Conveyor $conveyorId", status = ConveyorStatus.IDLE)
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(conv.copy(status = ConveyorStatus.IDLE))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override suspend fun pauseConveyor(conveyorId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.pauseConveyor(conveyorId) }
        refreshConveyors()
        return result.map { }
    }

    override suspend fun resumeConveyor(conveyorId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.resumeConveyor(conveyorId) }
        refreshConveyors()
        return result.map { }
    }

    override suspend fun resetConveyorFault(conveyorId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.resetConveyorFault(conveyorId) }
        refreshConveyors()
        val current = _conveyors.value
        _conveyors.value = current.map { conv ->
            if (conv.conveyorId.equals(conveyorId, ignoreCase = true) && conv.hasFault) {
                val updatedOp = conv.currentOperation?.copy(status = ConveyorStatus.PAUSED, failureReason = null)
                conv.copy(status = ConveyorStatus.PAUSED, faultCode = 0, faultText = null, faultName = null, currentOperation = updatedOp)
            } else conv
        }
        return result.map { }
    }

    override suspend fun incrementDamagedBags(runId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.incrementDamagedBags(runId) }
        refreshConveyors()
        return result.map { }
    }

    override suspend fun decrementDamagedBags(runId: String): NetworkResult<Unit> {
        val result = safeApiCall { api.decrementDamagedBags(runId) }
        refreshConveyors()
        return result.map { }
    }

    override suspend fun getDamageReasons(): NetworkResult<List<DamageReason>> =
        safeApiCall { api.getDamageReasons() }.map { response -> response.data?.map { it.toDomain() } ?: emptyList() }

    override suspend fun confirmDamagedBags(runId: String, damagedQty: Int, reason: String, note: String): NetworkResult<Unit> =
        safeApiCall { api.confirmDamagedBags(runId, ConfirmDamagedBagsRequestDto(damagedQty, reason, note)) }.map { }

    override suspend fun startReplacement(runId: String): NetworkResult<LoadingRunDto> {
        val result = safeApiCall { api.startReplacement(runId) }.map { it.data ?: LoadingRunDto() }
        refreshConveyors()
        refreshOrders()
        return result
    }

    override suspend fun skipReplacement(runId: String): NetworkResult<LoadingRunDto> {
        val result = safeApiCall { api.skipReplacement(runId) }.map { it.data ?: LoadingRunDto() }
        refreshConveyors()
        refreshOrders()
        return result
    }

    override suspend fun addOnePack(operationId: String): NetworkResult<LoadingOperation> {
        refreshConveyors()
        val op = getOperation(operationId) ?: LoadingOperation(
            operationId = operationId, orderId = 0, orderNumber = "", vehicleNumber = "",
            itemId = 0, itemName = "", conveyorId = 1, conveyorName = "",
            requiredQuantity = 10, loadedQuantity = 1, status = ConveyorStatus.RUNNING
        )
        return NetworkResult.Success(op)
    }

    override suspend fun reportFailure(operationId: String, reason: String): NetworkResult<LoadingOperation> {
        val conveyorId = findConveyorIdForOperation(operationId)
        val result = safeApiCall { api.stopConveyor(conveyorId) }
        refreshConveyors()
        val op = getOperation(operationId) ?: LoadingOperation(
            operationId = operationId, orderId = 0, orderNumber = "", vehicleNumber = "",
            itemId = 0, itemName = "", conveyorId = 1, conveyorName = "",
            requiredQuantity = 0, loadedQuantity = 0, status = ConveyorStatus.ERROR, failureReason = reason
        )
        return when (result) {
            is NetworkResult.Success -> NetworkResult.Success(op.copy(status = ConveyorStatus.ERROR, failureReason = reason))
            is NetworkResult.BusinessError -> NetworkResult.BusinessError(result.message)
            is NetworkResult.HttpError -> NetworkResult.HttpError(result.code, result.message)
            is NetworkResult.NetworkError -> NetworkResult.NetworkError(result.message)
            is NetworkResult.Loading -> NetworkResult.Loading
            is NetworkResult.UnknownError -> NetworkResult.UnknownError(result.message)
        }
    }

    override fun getOperation(operationId: String): LoadingOperation? =
        _operations.value.firstOrNull { it.operationId == operationId }

    override fun getActiveOperation(): LoadingOperation? =
        _operations.value.firstOrNull { !it.isFinished }

    companion object {
        private const val FALLBACK_POLL_INTERVAL_MS = 5_000L
    }
}
