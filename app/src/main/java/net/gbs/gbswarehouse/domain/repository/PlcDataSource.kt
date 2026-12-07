package net.gbs.gbswarehouse.domain.repository

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.response.LoadingRunDto
import net.gbs.gbswarehouse.domain.model.Conveyor
import net.gbs.gbswarehouse.domain.model.DamageReason
import net.gbs.gbswarehouse.domain.model.LoadingEvent
import net.gbs.gbswarehouse.domain.model.LoadingOperation
import net.gbs.gbswarehouse.domain.model.LoadingOrder
import net.gbs.gbswarehouse.domain.model.OrderItem
import net.gbs.gbswarehouse.domain.model.StreamStatus

/**
 * PLC abstraction. Live conveyor statuses arrive through the
 * `api/Conveyors/Stream` push channel (SignalR / SSE) and are cached here.
 */
interface PlcDataSource {

    val conveyors: StateFlow<List<Conveyor>>
    val operations: StateFlow<List<LoadingOperation>>
    val events: SharedFlow<LoadingEvent>

    /** Connection state of the live conveyor stream. */
    val streamStatus: StateFlow<StreamStatus>

    val loadingOrders: StateFlow<List<LoadingOrder>>
    val ordersStreamStatus: StateFlow<StreamStatus>

    suspend fun getConveyors(): NetworkResult<List<Conveyor>>
    suspend fun getOrders(): NetworkResult<List<LoadingOrder>>

    suspend fun startLoading(
        order: LoadingOrder,
        item: OrderItem,
        conveyor: Conveyor,
        qty: Int
    ): NetworkResult<LoadingOperation>

    suspend fun pauseLoading(operationId: String): NetworkResult<LoadingOperation>
    suspend fun resumeLoading(operationId: String): NetworkResult<LoadingOperation>
    suspend fun manualStart(conveyorId: Int): NetworkResult<Conveyor>
    suspend fun manualStop(conveyorId: Int): NetworkResult<Conveyor>
    suspend fun stopConveyor(conveyorId: String): NetworkResult<Unit>
    suspend fun manualReverse(conveyorId: Int): NetworkResult<Conveyor>
    suspend fun reverse(conveyorId: Int): NetworkResult<Conveyor>
    suspend fun stopReverse(conveyorId: Int): NetworkResult<Conveyor>
    suspend fun pauseConveyor(conveyorId: String): NetworkResult<Unit>
    suspend fun resumeConveyor(conveyorId: String): NetworkResult<Unit>
    suspend fun resetConveyorFault(conveyorId: String): NetworkResult<Unit>
    suspend fun incrementDamagedBags(runId: String): NetworkResult<Unit>
    suspend fun decrementDamagedBags(runId: String): NetworkResult<Unit>
    suspend fun getDamageReasons(): NetworkResult<List<DamageReason>>
    suspend fun confirmDamagedBags(runId: String, damagedQty: Int, reason: String, note: String): NetworkResult<Unit>
    suspend fun startReplacement(runId: String): NetworkResult<LoadingRunDto>
    suspend fun skipReplacement(runId: String): NetworkResult<LoadingRunDto>
    suspend fun addOnePack(operationId: String): NetworkResult<LoadingOperation>
    suspend fun reportFailure(operationId: String, reason: String): NetworkResult<LoadingOperation>

    fun getOperation(operationId: String): LoadingOperation?
    fun getActiveOperation(): LoadingOperation?
}
