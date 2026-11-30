package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.details_screen

import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticItem
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.WorkersGroup

sealed class IssueDetailsPlasticEvent {
    data class LoadOrderDetails(val carNo: String) : IssueDetailsPlasticEvent()

    data class OnBarcodeScanned(val code: String) : IssueDetailsPlasticEvent()
    data class OnBinInputChanged(val text: String) : IssueDetailsPlasticEvent()
    data class OnScanBin(val binCode: String) : IssueDetailsPlasticEvent()
    data object OnClearBin : IssueDetailsPlasticEvent()

    data class OnStockSearchTextChanged(val text: String) : IssueDetailsPlasticEvent()
    data class OnOnHandStockSelected(val stock: MaterialOnHandStock) : IssueDetailsPlasticEvent()

    // Batch management events
    data class OnBatchSelected(val stock: MaterialOnHandStock) : IssueDetailsPlasticEvent()
    data class OnBatchQuantityChanged(val text: String) : IssueDetailsPlasticEvent()
    data object OnAddBatchItem : IssueDetailsPlasticEvent()
    data class OnDeleteBatchItem(val index: Int) : IssueDetailsPlasticEvent()

    data class OnMaterialCodeInputChanged(val text: String) : IssueDetailsPlasticEvent()
    data class OnMaterialSelected(val item: FinishedGoodsPlasticItem) : IssueDetailsPlasticEvent()
    data class OnMaterialSearchTextChanged(val text: String) : IssueDetailsPlasticEvent()
    data object OnToggleMaterialDialog : IssueDetailsPlasticEvent()
    data object OnClearMaterial : IssueDetailsPlasticEvent()

    data class OnQuantityChanged(val text: String) : IssueDetailsPlasticEvent()
    data class OnWorkersGroupSelected(val workersGroup: WorkersGroup) : IssueDetailsPlasticEvent()
    data class OnWorkersGroupSearchTextChanged(val text: String) : IssueDetailsPlasticEvent()

    data object OnAddLine : IssueDetailsPlasticEvent()
    data class OnDeleteLine(val index: Int) : IssueDetailsPlasticEvent()
    data class OnEditLine(val index: Int) : IssueDetailsPlasticEvent()
    data class OnDeleteItemLine(val itemNumber: String) : IssueDetailsPlasticEvent()
    data class OnEditItemLine(val itemNumber: String) : IssueDetailsPlasticEvent()

    data object OnSave : IssueDetailsPlasticEvent()
    data object OnDismissDialogs : IssueDetailsPlasticEvent()
}
