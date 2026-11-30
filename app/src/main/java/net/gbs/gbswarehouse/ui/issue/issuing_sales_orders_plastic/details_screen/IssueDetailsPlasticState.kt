package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.details_screen

import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticItem
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticOrder
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticIssueLine
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.model.StorageBinLocation
import net.gbs.gbswarehouse.domain.model.WorkersGroup

data class SelectedBatchItem(
    val stock: MaterialOnHandStock,
    val quantity: Double
)

data class IssueDetailsPlasticState(
    val order: FinishedGoodsPlasticOrder? = null,
    val isLoading: Boolean = false,
    val error: Message? = null,

    val binInput: String = "",
    val binData: StorageBinLocation? = null,
    val isBinLoading: Boolean = false,
    val binCodeError: Message? = null,

    val stockOnHandList: List<MaterialOnHandStock> = emptyList(),
    val selectedOnHandStock: MaterialOnHandStock? = null,
    val isStockLoading: Boolean = false,
    val stockError: Message? = null,
    val stockSearch: String = "",
    val availableStock: Double = 0.0,
    val maxQty: Double = 0.0,

    val materialCodeInput: String = "",
    val selectedMaterial: FinishedGoodsPlasticItem? = null,
    val materialSearchText: String = "",
    val filteredMaterials: List<FinishedGoodsPlasticItem> = emptyList(),
    val showMaterialDialog: Boolean = false,

    val quantity: String = "",
    val quantityError: Message? = null,

    // Batch management within material card
    val addedBatchItems: List<SelectedBatchItem> = emptyList(),
    val batchQuantity: String = "",
    val batchStockError: Message? = null,
    val batchQuantityError: Message? = null,

    val workersGroups: List<WorkersGroup> = emptyList(),
    val selectedWorkersGroup: WorkersGroup? = null,
    val isWorkersGroupsLoading: Boolean = false,
    val workersGroupSearchText: String = "",

    val addedItems: List<FinishedGoodsPlasticIssueLine> = emptyList(),

    val editingItemNumber: String? = null,

    val isSaving: Boolean = false,
    val savingSuccess: Boolean = false,
    val savingError: Message? = null,
    val successMessage: Message? = null,
) {
    val hasBatches: Boolean
        get() = stockOnHandList.isNotEmpty() && stockOnHandList.any { it.isBatchManaged == true || !it.batch.isNullOrEmpty() }

    val totalAlreadyAddedForMaterial: Double
        get() {
            val mat = selectedMaterial ?: return 0.0
            val itemNo = mat.itemNo ?: return 0.0
            return addedItems.filter { it.itemNumber == itemNo && it.itemNumber != editingItemNumber }.sumOf { it.receivedQuantity }
        }

    val remainingMaterialQty: Double
        get() {
            val mat = selectedMaterial ?: return 0.0
            val initial = mat.remainingQuantity?.takeIf { it > 0.0 }
                ?: mat.quantity?.takeIf { it > 0.0 }
                ?: 0.0
            val batchSum = if (hasBatches) addedBatchItems.sumOf { it.quantity } else 0.0
            return (initial - totalAlreadyAddedForMaterial - batchSum).coerceAtLeast(0.0)
        }

    val unallocatedMaterialQty: Double
        get() = remainingMaterialQty
}
