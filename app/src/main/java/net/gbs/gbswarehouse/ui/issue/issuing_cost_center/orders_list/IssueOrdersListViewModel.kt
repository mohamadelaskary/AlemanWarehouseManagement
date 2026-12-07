package net.gbs.gbswarehouse.ui.issue.issuing_cost_center.orders_list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.model.SparePartsReturnReservationOrder
import net.gbs.gbswarehouse.domain.usecase.issuing.GetDirectIssueOnCostCenterReservationsUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.SyncSAPReturnOrderSparePartsUseCase
import javax.inject.Inject

@HiltViewModel
class IssueOrdersListViewModel @Inject constructor(
    private val getDirectIssueOnCostCenterReservationsUseCase: GetDirectIssueOnCostCenterReservationsUseCase,
    private val syncSAPReturnOrderSparePartsUseCase: SyncSAPReturnOrderSparePartsUseCase
): ViewModel() {
    var orders by mutableStateOf<List<SparePartsReturnReservationOrder>>(emptyList())
    var isLoading by mutableStateOf(false)
    var isSyncing by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<Message?>(null)
    var expandedOrderNumbers by mutableStateOf<Set<String>>(emptySet())

    init {
        loadOrders()
    }

    fun syncData() {
        viewModelScope.launch {
            isSyncing = true
            try {
                syncSAPReturnOrderSparePartsUseCase()
            } catch (_: Exception) {
            }
            isSyncing = false
            loadOrders()
        }
    }

    fun loadOrders() {
        viewModelScope.launch {
            isLoading = true
            errorMessage = null
            when (val result = getDirectIssueOnCostCenterReservationsUseCase()) {
                is NetworkResult.Success -> {
                    orders = result.data ?: emptyList()
                }
                is NetworkResult.BusinessError -> errorMessage = Message.Real(result.message)
                is NetworkResult.HttpError -> errorMessage = Message.res(R.string.error_in_connection)
                is NetworkResult.NetworkError -> errorMessage = Message.res(R.string.error_in_connection)
                is NetworkResult.UnknownError -> errorMessage = Message.res(R.string.error_in_connection)
                else -> errorMessage = Message.res(R.string.error_in_connection)
            }
            isLoading = false
        }
    }

    fun toggleOrderExpanded(reservationNumber: String) {
        expandedOrderNumbers = if (expandedOrderNumbers.contains(reservationNumber)) {
            expandedOrderNumbers - reservationNumber
        } else {
            expandedOrderNumbers + reservationNumber
        }
    }

    var orderSearch by mutableStateOf("")

    val filteredOrders: List<SparePartsReturnReservationOrder> get() {
        return if (orderSearch.isBlank()) orders
        else orders.filter { 
            it.reservationNumber?.contains(orderSearch, ignoreCase = true) == true || 
            it.orderDescription?.contains(orderSearch, ignoreCase = true) == true ||
            it.costCenterDescription?.contains(orderSearch, ignoreCase = true) == true ||
            it.costCenterCode?.contains(orderSearch, ignoreCase = true) == true
        }
    }
}
