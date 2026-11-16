package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.orders_list

sealed class IssueOrdersListPlasticEvent {
    data object Refresh : IssueOrdersListPlasticEvent()
    data class OnSearchTextChanged(val text: String) : IssueOrdersListPlasticEvent()
    data class OnToggleOrderItems(val carNo: String) : IssueOrdersListPlasticEvent()
}
