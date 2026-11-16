package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.orders_list

import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticOrder

data class IssueOrdersListPlasticState(
    val orders: List<FinishedGoodsPlasticOrder> = emptyList(),
    val filteredOrders: List<FinishedGoodsPlasticOrder> = emptyList(),
    val orderSearch: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val expandedCarNumbers: Set<String> = emptySet()
)
