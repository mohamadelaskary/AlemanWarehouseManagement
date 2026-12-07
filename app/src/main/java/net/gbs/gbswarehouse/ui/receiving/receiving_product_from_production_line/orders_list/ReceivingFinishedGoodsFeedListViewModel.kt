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
                _uiState.update { it.copy(searchText = event.text) }
                filterOrders(event.text)
            }
//            is ReceivingFinishedGoodsFeedOrdersListEvent.OnShowItemsButtonClicked -> {
//                _uiState.update {
//                    if (it.showItemsClickedCardIndex == event.currentIndex) {
//                        it.copy(isItemsShowed = !it.isItemsShowed)
//                    } else {
//                        it.copy(
//                            isItemsShowed = true,
//                            showItemsClickedCardIndex = event.currentIndex
//                        )
//                    }
//                }
//            }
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
                                orderFilteredList = if (it.searchText.isBlank()) orders else orders.filter { order ->
                                    order.orderNumber.contains(it.searchText, ignoreCase = true) ||
                                            order.orderDescription?.contains(it.searchText, ignoreCase = true) == true ||
                                            order.productionOrderItems.any { item ->
                                                item.materialCode?.contains(it.searchText, ignoreCase = true) == true ||
                                                        item.materialDescription?.contains(it.searchText, ignoreCase = true) == true
                                            }
                                },
                                loadingStatus = LoadingFinishedGoodsFeedOrdersListStatus.SUCCESS(orders)
                            )
                        }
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

    private fun filterOrders(query: String) {
        _uiState.update { state ->
            val filteredList = if (query.isBlank()) {
                state.orderList
            } else {
                state.orderList.filter {
                    it.orderNumber.contains(query, ignoreCase = true) ||
                            it.orderDescription?.contains(query, ignoreCase = true) == true ||
                            it.productionOrderItems.any { item ->
                                item.materialCode?.contains(query, ignoreCase = true) == true ||
                                        item.materialDescription?.contains(query, ignoreCase = true) == true
                            }
                }
            }
            state.copy(orderFilteredList = filteredList)
        }
    }
}
