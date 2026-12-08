package net.gbs.gbswarehouse.ui.receiving.receiving_product_from_production_line.orders_list

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.domain.usecase.receiving.GetAllFinishedGoodsFeedProductionOrdersUseCase
import net.gbs.gbswarehouse.domain.usecase.receiving.SyncSAPProductionOrderFeedMaterialUseCase
import javax.inject.Inject

@HiltViewModel
class ReceivingFinishedGoodsFeedListViewModel @Inject constructor(
    private val getAllFinishedGoodsFeedProductionOrdersUseCase: GetAllFinishedGoodsFeedProductionOrdersUseCase,
    private val syncSAPProductionOrderFeedMaterialUseCase: SyncSAPProductionOrderFeedMaterialUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceivingFinishedGoodsFeedOrdersListState())
    val uiState = _uiState.asStateFlow()

    var isSyncing by mutableStateOf(false)
        private set

    fun syncData() {
        viewModelScope.launch {
            isSyncing = true
            try {
                syncSAPProductionOrderFeedMaterialUseCase()
            } catch (_: Exception) {
            }
            isSyncing = false
            loadOrders()
        }
    }

    fun onEvent(event: ReceivingFinishedGoodsFeedOrdersListEvent) {
        when (event) {
            ReceivingFinishedGoodsFeedOrdersListEvent.InitScreen -> {
                loadOrders()
            }
            is ReceivingFinishedGoodsFeedOrdersListEvent.OnSearchTextChanged -> {
                filterOrders(event.text, _uiState.value.startDate, _uiState.value.endDate)
            }
            ReceivingFinishedGoodsFeedOrdersListEvent.OnToggleFilterDialog -> {
                _uiState.update { it.copy(showFilterDialog = !it.showFilterDialog) }
            }
            is ReceivingFinishedGoodsFeedOrdersListEvent.OnStartDateSelected -> {
                filterOrders(_uiState.value.searchText, event.date, _uiState.value.endDate)
            }
            is ReceivingFinishedGoodsFeedOrdersListEvent.OnEndDateSelected -> {
                filterOrders(_uiState.value.searchText, _uiState.value.startDate, event.date)
            }
            ReceivingFinishedGoodsFeedOrdersListEvent.OnClearFilter -> {
                filterOrders(_uiState.value.searchText, null, null)
            }
        }
    }

    private fun loadOrders() {
        viewModelScope.launch {
            _uiState.update { it.copy(loadingStatus = LoadingFinishedGoodsFeedOrdersListStatus.LOADING) }
            try {
                val result = getAllFinishedGoodsFeedProductionOrdersUseCase()
                when (result) {
                    is NetworkResult.Success -> {
                        val orders = result.data
                        _uiState.update {
                            it.copy(
                                orderList = orders,
                                loadingStatus = LoadingFinishedGoodsFeedOrdersListStatus.SUCCESS(orders)
                            )
                        }
                        filterOrders(_uiState.value.searchText, _uiState.value.startDate, _uiState.value.endDate)
                    }
                    else -> {
                        val message = when (result) {
                            is NetworkResult.BusinessError -> result.message
                            is NetworkResult.HttpError -> result.message
                            is NetworkResult.NetworkError -> result.message
                            is NetworkResult.UnknownError -> result.message
                            else -> "Unknown Error"
                        }
                        _uiState.update {
                            it.copy(loadingStatus = LoadingFinishedGoodsFeedOrdersListStatus.ERROR(message))
                        }
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(loadingStatus = LoadingFinishedGoodsFeedOrdersListStatus.ERROR(e.localizedMessage ?: "Error"))
                }
            }
        }
    }

    private fun filterOrders(query: String, startDate: String?, endDate: String?) {
        _uiState.update { state ->
            val filtered = state.orderList.filter { order ->
                val matchesSearch = query.isBlank() ||
                        order.orderNumber.contains(query, ignoreCase = true) ||
                        order.orderDescription?.contains(query, ignoreCase = true) == true ||
                        order.productionOrderItems.any { item ->
                            item.materialCode?.contains(query, ignoreCase = true) == true ||
                                    item.materialDescription?.contains(query, ignoreCase = true) == true
                        }

                val matchesDate = if (startDate.isNullOrBlank() && endDate.isNullOrBlank()) {
                    true
                } else {
                    order.productionOrderItems.any { item ->
                        val itemDate = item.basicStartDate?.take(10)
                        if (itemDate.isNullOrBlank()) {
                            false
                        } else {
                            when {
                                !startDate.isNullOrBlank() && !endDate.isNullOrBlank() ->
                                    itemDate in startDate..endDate
                                !startDate.isNullOrBlank() ->
                                    itemDate >= startDate
                                !endDate.isNullOrBlank() ->
                                    itemDate <= endDate
                                else -> true
                            }
                        }
                    }
                }

                matchesSearch && matchesDate
            }
            state.copy(
                searchText = query,
                startDate = startDate,
                endDate = endDate,
                orderFilteredList = filtered
            )
        }
    }
}
