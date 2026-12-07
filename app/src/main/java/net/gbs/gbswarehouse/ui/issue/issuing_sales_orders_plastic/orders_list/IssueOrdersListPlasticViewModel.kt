package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.orders_list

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
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticOrder
import net.gbs.gbswarehouse.domain.usecase.GetFinishedGoodsPlasticOrdersUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.SyncSAPSalesOrderPlasticItemsUseCase
import javax.inject.Inject

@HiltViewModel
class IssueOrdersListPlasticViewModel @Inject constructor(
    private val getFinishedGoodsPlasticOrdersUseCase: GetFinishedGoodsPlasticOrdersUseCase,
    private val syncSAPSalesOrderPlasticItemsUseCase: SyncSAPSalesOrderPlasticItemsUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(IssueOrdersListPlasticState())
    val state = _state.asStateFlow()

    var isSyncing by mutableStateOf(false)
        private set

    init {
        onEvent(IssueOrdersListPlasticEvent.Refresh)
    }

    fun syncData() {
        viewModelScope.launch {
            isSyncing = true
            try {
                syncSAPSalesOrderPlasticItemsUseCase()
            } catch (_: Exception) {
            }
            isSyncing = false
            getOrders()
        }
    }

    fun onEvent(event: IssueOrdersListPlasticEvent) {
        when (event) {
            is IssueOrdersListPlasticEvent.Refresh -> getOrders()
            is IssueOrdersListPlasticEvent.OnSearchTextChanged -> {
                _state.update { it.copy(orderSearch = event.text) }
                filterOrders()
            }
            is IssueOrdersListPlasticEvent.OnToggleOrderItems -> {
                _state.update {
                    val current = it.expandedCarNumbers
                    val newSet = if (current.contains(event.carNo)) {
                        current - event.carNo
                    } else {
                        current + event.carNo
                    }
                    it.copy(expandedCarNumbers = newSet)
                }
            }
        }
    }

    private fun getOrders() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = getFinishedGoodsPlasticOrdersUseCase()) {
                is NetworkResult.Success -> {
                    val orders = result.data
                    _state.update {
                        it.copy(
                            isLoading = false,
                            orders = orders,
                            filteredOrders = orders
                        )
                    }
                    filterOrders()
                }
                is NetworkResult.BusinessError -> {
                    _state.update { it.copy(isLoading = false, error = result.message) }
                }
                is NetworkResult.HttpError -> {
                    _state.update { it.copy(isLoading = false, error = result.message) }
                }
                is NetworkResult.NetworkError -> {
                    _state.update { it.copy(isLoading = false, error = result.message) }
                }
                is NetworkResult.UnknownError -> {
                    _state.update { it.copy(isLoading = false, error = result.message) }
                }
                is NetworkResult.Loading -> {
                    _state.update { it.copy(isLoading = true) }
                }
            }
        }
    }

    private fun filterOrders() {
        val query = _state.value.orderSearch
        val filtered = if (query.isEmpty()) {
            _state.value.orders
        } else {
            _state.value.orders.filter { matchesSearch(it, query) }
        }
        _state.update { it.copy(filteredOrders = filtered) }
    }

    private fun matchesSearch(order: FinishedGoodsPlasticOrder, query: String): Boolean {
        return order.carNo?.contains(query, ignoreCase = true) == true ||
                order.factoryCarDescription?.contains(query, ignoreCase = true) == true ||
                order.customerName?.contains(query, ignoreCase = true) == true ||
                order.customerCode?.contains(query, ignoreCase = true) == true ||
                order.lines.any {
                    it.salesOrder?.contains(query, ignoreCase = true) == true ||
                            it.materialCode?.contains(query, ignoreCase = true) == true ||
                            it.materialDescription?.contains(query, ignoreCase = true) == true
                }
    }
}
