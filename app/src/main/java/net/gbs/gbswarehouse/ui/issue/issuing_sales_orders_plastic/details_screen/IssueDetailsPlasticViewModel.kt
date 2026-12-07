package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.details_screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.batchSpinnerLabel
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.IssueFinishedGoodsPlasticBodyDto
import net.gbs.gbswarehouse.data.remote.dto.request.IssueFinishedGoodsPlasticLineDto
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticItem
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticIssueLine
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.usecase.GetAllWorkerGroupsUseCase
import net.gbs.gbswarehouse.domain.usecase.GetFinishedGoodsPlasticOrderLinesUseCase
import net.gbs.gbswarehouse.domain.usecase.IssueFinishedGoodsPlasticUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetMaterialOnHandStockUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetStorageBinLocationIssuingUseCase
import javax.inject.Inject
import net.gbs.gbswarehouse.spinnerLabel
import net.gbs.gbswarehouse.formatQty

data class BatchRestoreItem(
    val batch: String?,
    val valuationType: String?,
    val qty: Double
)

@HiltViewModel
class IssueDetailsPlasticViewModel @Inject constructor(
    private val getFinishedGoodsPlasticOrderLinesUseCase: GetFinishedGoodsPlasticOrderLinesUseCase,
    private val issueFinishedGoodsPlasticUseCase: IssueFinishedGoodsPlasticUseCase,
    private val getStorageBinLocationIssuingUseCase: GetStorageBinLocationIssuingUseCase,
    private val getMaterialOnHandStockUseCase: GetMaterialOnHandStockUseCase,
    private val getAllWorkerGroupsUseCase: GetAllWorkerGroupsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(IssueDetailsPlasticState())
    val state = _state.asStateFlow()

    private var pendingBatchRestores: List<BatchRestoreItem> = emptyList()

    fun onBarcodeScanned(code: String) {
        onEvent(IssueDetailsPlasticEvent.OnBarcodeScanned(code))
    }

    /**
     * Resolves a scanned material code against the order lines. When more than one line
     * shares the same material code the material picker is opened, pre-filled with the
     * scanned code, so the user can choose the required line.
     */
    private fun handleScannedMaterial(code: String) {
        val matches = _state.value.order?.lines.orEmpty().filter { it.materialCode == code }
        when {
            matches.isEmpty() -> _state.update {
                it.copy(
                    error = Message.Resource(R.string.material_not_found_in_list),
                    showMaterialDialog = false
                )
            }
            matches.size == 1 -> onEvent(IssueDetailsPlasticEvent.OnMaterialSelected(matches.first()))
            else -> _state.update {
                it.copy(
                    showMaterialDialog = true,
                    materialSearchText = code,
                    filteredMaterials = matches
                )
            }
        }
    }

    fun onEvent(event: IssueDetailsPlasticEvent) {
        when (event) {
            is IssueDetailsPlasticEvent.LoadOrderDetails -> loadOrderDetails(event.carNo)
            is IssueDetailsPlasticEvent.OnBarcodeScanned -> {
                val st = _state.value
                if (st.selectedMaterial == null) {
                    handleScannedMaterial(event.code)
                } else if (st.binData == null || st.binInput.isEmpty()) {
                    scanBin(event.code)
                } else if (st.hasBatches) {
                    val matchingBatch = st.stockOnHandList.find { it.batch == event.code }
                    if (matchingBatch != null) {
                        onBatchSelected(matchingBatch)
                    } else {
                        val hasMatch = st.order?.lines.orEmpty().any { it.materialCode == event.code }
                        if (hasMatch) {
                            handleScannedMaterial(event.code)
                        } else {
                            scanBin(event.code)
                        }
                    }
                } else {
                    val hasMatch = st.order?.lines.orEmpty().any { it.materialCode == event.code }
                    if (hasMatch) {
                        handleScannedMaterial(event.code)
                    } else {
                        scanBin(event.code)
                    }
                }
            }
            is IssueDetailsPlasticEvent.OnBinInputChanged -> _state.update { it.copy(binInput = event.text, binCodeError = null) }
            is IssueDetailsPlasticEvent.OnScanBin -> scanBin(event.binCode)
            is IssueDetailsPlasticEvent.OnClearBin -> clearBin()
            is IssueDetailsPlasticEvent.OnStockSearchTextChanged -> _state.update { it.copy(stockSearch = event.text) }
            is IssueDetailsPlasticEvent.OnOnHandStockSelected -> onOnHandStockSelected(event.stock)

            is IssueDetailsPlasticEvent.OnBatchSelected -> onBatchSelected(event.stock)
            is IssueDetailsPlasticEvent.OnBatchQuantityChanged -> onBatchQuantityChanged(event.text)
            is IssueDetailsPlasticEvent.OnAddBatchItem -> addBatchItem()
            is IssueDetailsPlasticEvent.OnDeleteBatchItem -> deleteBatchItem(event.index)

            is IssueDetailsPlasticEvent.OnMaterialCodeInputChanged -> _state.update { it.copy(materialCodeInput = event.text) }
            is IssueDetailsPlasticEvent.OnMaterialSelected -> selectMaterial(event.item)
            is IssueDetailsPlasticEvent.OnMaterialSearchTextChanged -> {
                _state.update { it.copy(materialSearchText = event.text) }
                filterMaterials()
            }
            is IssueDetailsPlasticEvent.OnToggleMaterialDialog -> _state.update { it.copy(showMaterialDialog = !it.showMaterialDialog) }
            is IssueDetailsPlasticEvent.OnClearMaterial -> clearMaterial()
            is IssueDetailsPlasticEvent.OnQuantityChanged -> {
                val maxQty = minOf(_state.value.remainingMaterialQty, _state.value.availableStock)
                val qtyValue = event.text.toDoubleOrNull() ?: 0.0
                val error = if (qtyValue > maxQty) {
                    Message.Resource(R.string.qty_exceed_max_qty) + formatQty(maxQty)
                } else null
                _state.update { it.copy(quantity = event.text, quantityError = error) }
            }
            is IssueDetailsPlasticEvent.OnWorkersGroupSelected -> _state.update { it.copy(selectedWorkersGroup = event.workersGroup, workersGroupSearchText = event.workersGroup.workerGroupCode) }
            is IssueDetailsPlasticEvent.OnWorkersGroupSearchTextChanged -> _state.update { it.copy(workersGroupSearchText = event.text) }
            is IssueDetailsPlasticEvent.OnAddLine -> addLine()
            is IssueDetailsPlasticEvent.OnDeleteLine -> {
                _state.update { it.copy(addedItems = it.addedItems.toMutableList().apply { removeAt(event.index) }) }
            }
            is IssueDetailsPlasticEvent.OnEditLine -> editLine(event.index)
            is IssueDetailsPlasticEvent.OnDeleteItemLine -> {
                _state.update { it.copy(addedItems = it.addedItems.filter { line -> line.itemNumber != event.itemNumber }) }
            }
            is IssueDetailsPlasticEvent.OnEditItemLine -> editItemLine(event.itemNumber)

            is IssueDetailsPlasticEvent.OnSave -> save()
            is IssueDetailsPlasticEvent.OnDismissDialogs -> _state.update { it.copy(savingSuccess = false, savingError = null) }
        }
    }

    private fun onBatchSelected(stock: MaterialOnHandStock) {
        val st = _state.value
        val batchAvail = stock.availableQty ?: 0.0
        val existingQtyInCard = st.addedBatchItems.filter { it.stock.batch == stock.batch }.sumOf { it.quantity }
        val remMatQty = (st.remainingMaterialQty + existingQtyInCard).coerceAtLeast(0.0)
        val maxAllowed = minOf(batchAvail, remMatQty)
        val fillQty = if (existingQtyInCard > 0) existingQtyInCard else maxAllowed
        _state.update {
            it.copy(
                selectedOnHandStock = stock,
                stockSearch = stock.batchSpinnerLabel(),
                batchQuantity = if (fillQty > 0) formatQty(fillQty) else "",
                batchStockError = null,
                batchQuantityError = null
            )
        }
    }

    private fun onBatchQuantityChanged(text: String) {
        val st = _state.value
        val stock = st.selectedOnHandStock ?: return
        val batchAvail = stock.availableQty ?: 0.0
        val existingQtyInCard = st.addedBatchItems.filter { it.stock.batch == stock.batch }.sumOf { it.quantity }
        val remMatQty = (st.remainingMaterialQty + existingQtyInCard).coerceAtLeast(0.0)
        val maxAllowed = minOf(batchAvail, remMatQty)

        val qtyValue = text.toDoubleOrNull() ?: 0.0
        val error = if (qtyValue > maxAllowed) {
            Message.Resource(R.string.qty_exceed_max_qty) + formatQty(maxAllowed)
        } else null

        _state.update {
            it.copy(
                batchQuantity = text,
                batchQuantityError = error
            )
        }
    }

    private fun addBatchItem() {
        val st = _state.value
        val stock = st.selectedOnHandStock
        if (stock == null) {
            _state.update { it.copy(batchStockError = Message.Resource(R.string.please_select_a_batch)) }
            return
        }

        val qty = st.batchQuantity.toDoubleOrNull() ?: 0.0
        if (qty <= 0) {
            _state.update { it.copy(batchQuantityError = Message.Resource(R.string.please_enter_a_valid_quantity)) }
            return
        }

        val batchAvail = stock.availableQty ?: 0.0
        if (qty > batchAvail) {
            _state.update { it.copy(batchQuantityError = Message.Resource(R.string.qty_exceed_max_qty) + formatQty(batchAvail)) }
            return
        }

        val existingQtyInCard = st.addedBatchItems.filter { it.stock.batch == stock.batch }.sumOf { it.quantity }
        val remMatQty = (st.remainingMaterialQty + existingQtyInCard).coerceAtLeast(0.0)

        if (qty > remMatQty) {
            _state.update { it.copy(batchQuantityError = Message.Resource(R.string.qty_exceed_max_qty) + formatQty(remMatQty)) }
            return
        }

        val existingIndex = st.addedBatchItems.indexOfFirst { it.stock.batch == stock.batch }
        val newBatchList = if (existingIndex >= 0) {
            st.addedBatchItems.toMutableList().apply {
                this[existingIndex] = SelectedBatchItem(stock, qty)
            }
        } else {
            st.addedBatchItems + SelectedBatchItem(stock, qty)
        }

        _state.update {
            it.copy(
                addedBatchItems = newBatchList,
                selectedOnHandStock = null,
                stockSearch = "",
                batchQuantity = "",
                batchStockError = null,
                batchQuantityError = null
            )
        }
    }

    private fun deleteBatchItem(index: Int) {
        _state.update {
            it.copy(
                addedBatchItems = it.addedBatchItems.toMutableList().apply { removeAt(index) }
            )
        }
    }

    private fun editItemLine(itemNumber: String) {
        val currentAdded = _state.value.addedItems
        val linesToEdit = currentAdded.filter { it.itemNumber == itemNumber }
        if (linesToEdit.isEmpty()) return

        _state.update {
            it.copy(
                addedItems = it.addedItems.filter { line -> line.itemNumber != itemNumber },
                editingItemNumber = itemNumber,
                error = null
            )
        }

        val mat = _state.value.order?.lines.orEmpty().firstOrNull { it.itemNo == itemNumber }
            ?: return

        selectMaterial(mat, isEditing = true)

        val firstLine = linesToEdit.first()
        val group = _state.value.workersGroups.find { it.workerGroupCode == firstLine.workerGroupCode }
        val editedTotalQty = linesToEdit.sumOf { it.receivedQuantity }

        _state.update {
            it.copy(
                binInput = firstLine.storageBinCode ?: "",
                selectedWorkersGroup = group,
                workersGroupSearchText = group?.spinnerLabel() ?: "",
                quantity = formatQty(editedTotalQty),
                quantityError = null,
                stockError = null,
                error = null,
                addedBatchItems = emptyList(),
                batchQuantity = "",
                batchStockError = null,
                batchQuantityError = null
            )
        }

        if (firstLine.storageBinCode.isNullOrEmpty()) return

        pendingBatchRestores = linesToEdit.map {
            BatchRestoreItem(batch = it.batch, valuationType = it.valuationType, qty = it.receivedQuantity)
        }
        scanBin(firstLine.storageBinCode)
    }

    private fun editLine(index: Int) {
        val line = _state.value.addedItems.getOrNull(index) ?: return
        editItemLine(line.itemNumber)
    }

    private fun loadOrderDetails(carNo: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = getFinishedGoodsPlasticOrderLinesUseCase(carNo)) {
                is NetworkResult.Success -> {
                    val order = result.data
                    _state.update {
                        it.copy(
                            isLoading = false,
                            order = order,
                            filteredMaterials = order.lines
                        )
                    }
                }
                else -> {
                    _state.update { it.copy(isLoading = false, error = Message.Resource(R.string.failed_to_load_order_items)) }
                }
            }

            when (val result = getAllWorkerGroupsUseCase()) {
                is NetworkResult.Success -> {
                    _state.update { it.copy(workersGroups = result.data) }
                }
                else -> {}
            }
        }
    }

    private fun selectMaterial(item: FinishedGoodsPlasticItem, isEditing: Boolean = false) {
        val totalAddedForMaterial = _state.value.addedItems
            .filter { it.itemNumber == item.itemNo && it.itemNumber != _state.value.editingItemNumber }
            .sumOf { it.receivedQuantity }
        val initialMax = item.remainingQuantity?.takeIf { it > 0.0 }
            ?: item.quantity?.takeIf { it > 0.0 }
            ?: 0.0
        val remainingMax = (initialMax - totalAddedForMaterial).coerceAtLeast(0.0)

        if (!isEditing && remainingMax <= 0.0) {
            _state.update {
                it.copy(
                    error = Message.Resource(R.string.material_already_added),
                    showMaterialDialog = false
                )
            }
            return
        }

        _state.update {
            it.copy(
                selectedMaterial = item,
                materialCodeInput = item.materialCode ?: "",
                showMaterialDialog = false,
                error = null,
                binData = null,
                binInput = "",
                binCodeError = null,
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = remainingMax,
                quantity = formatQty(remainingMax),
                quantityError = null,
                stockError = null,
                addedBatchItems = emptyList(),
                batchQuantity = "",
                batchStockError = null,
                batchQuantityError = null
            )
        }
    }

    private fun filterMaterials() {
        val query = _state.value.materialSearchText
        val lines = _state.value.order?.lines.orEmpty()
        val filtered = if (query.isEmpty()) lines else lines.filter {
            it.materialCode?.contains(query, ignoreCase = true) == true ||
                    it.materialDescription?.contains(query, ignoreCase = true) == true
        }
        _state.update { it.copy(filteredMaterials = filtered) }
    }

    private fun scanBin(code: String) {
        val material = _state.value.selectedMaterial
        if (material == null) {
            _state.update { it.copy(binCodeError = Message.Resource(R.string.please_scan_bin_code_first), binInput = "", binData = null) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isBinLoading = true, binCodeError = null) }
            when (val result = getStorageBinLocationIssuingUseCase(code)) {
                is NetworkResult.Success -> {
                    val bin = result.data
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binData = bin,
                            binInput = bin.storageBinCode,
                            binCodeError = null
                        )
                    }
                    loadStock(material, bin.storageBinCode)
                }
                is NetworkResult.BusinessError -> {
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binCodeError = Message.Real(result.message),
                            binInput = "",
                            binData = null,
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = ""
                        )
                    }
                }
                is NetworkResult.HttpError -> {
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binCodeError = Message.Real(result.message),
                            binInput = "",
                            binData = null,
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = ""
                        )
                    }
                }
                is NetworkResult.NetworkError -> {
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binCodeError = Message.Real(result.message),
                            binInput = "",
                            binData = null,
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = ""
                        )
                    }
                }
                is NetworkResult.UnknownError -> {
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binCodeError = Message.Real(result.message),
                            binInput = "",
                            binData = null,
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = ""
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binCodeError = Message.Resource(R.string.invalid_bin_code),
                            binInput = "",
                            binData = null,
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = ""
                        )
                    }
                }
            }
        }
    }

    private fun clearBin() {
        _state.update {
            it.copy(
                binData = null,
                binInput = "",
                binCodeError = null,
                quantity = "",
                selectedOnHandStock = null,
                stockOnHandList = emptyList(),
                availableStock = 0.0,
                maxQty = 0.0,
                addedBatchItems = emptyList(),
                batchQuantity = "",
                batchStockError = null,
                batchQuantityError = null
            )
        }
    }

    private fun loadStock(material: FinishedGoodsPlasticItem, storageBinCode: String) {
        viewModelScope.launch {
            _state.update { it.copy(isStockLoading = true, stockError = null) }
            when (val result = getMaterialOnHandStockUseCase(storageBinCode, material.materialCode ?: "")) {
                is NetworkResult.Success -> {
                    val stockList = result.data
                    if (stockList.isEmpty()) {
                        _state.update {
                            it.copy(
                                stockOnHandList = emptyList(),
                                selectedOnHandStock = null,
                                availableStock = 0.0,
                                maxQty = 0.0,
                                quantity = "0",
                                stockError = Message.Resource(R.string.no_stock_available)
                            )
                        }
                    } else {
                        val remainingQty = _state.value.remainingMaterialQty
                        val restores = pendingBatchRestores
                        pendingBatchRestores = emptyList()

                        val restoredBatchItems = mutableListOf<SelectedBatchItem>()
                        if (restores.isNotEmpty()) {
                            for (item in restores) {
                                val matchingStock = stockList.find { it.batch == item.batch }
                                    ?: stockList.find { it.valuationType == item.valuationType }
                                    ?: MaterialOnHandStock(
                                        plantCode = material.plantCode,
                                        warehouseCode = storageBinCode,
                                        storageBinCode = storageBinCode,
                                        materialCode = material.materialCode,
                                        materialDescription = material.materialDescription,
                                        batch = item.batch,
                                        batchDate = null,
                                        valuationType = item.valuationType,
                                        isBatchManaged = !item.batch.isNullOrEmpty(),
                                        availableQty = item.qty,
                                        uom = material.uom
                                    )
                                restoredBatchItems.add(SelectedBatchItem(stock = matchingStock, quantity = item.qty))
                            }
                        }

                        val totalRestoredQty = restoredBatchItems.sumOf { it.quantity }
                        val isBatchManaged = stockList.any { it.isBatchManaged == true || !it.batch.isNullOrEmpty() }
                        val firstRestored = restoredBatchItems.firstOrNull()

                        _state.update {
                            it.copy(
                                stockOnHandList = stockList,
                                selectedOnHandStock = if (isBatchManaged && restoredBatchItems.size == 1) firstRestored?.stock else null,
                                stockSearch = if (isBatchManaged && restoredBatchItems.size == 1 && firstRestored != null) firstRestored.stock.batchSpinnerLabel() else "",
                                batchQuantity = if (isBatchManaged && restoredBatchItems.size == 1 && firstRestored != null) formatQty(firstRestored.quantity) else "",
                                availableStock = stockList.firstOrNull()?.availableQty ?: 0.0,
                                maxQty = remainingQty,
                                quantity = if (!isBatchManaged && restoredBatchItems.isNotEmpty()) formatQty(totalRestoredQty) else formatQty(remainingQty),
                                quantityError = null,
                                stockError = null,
                                batchStockError = null,
                                batchQuantityError = null,
                                isStockLoading = false,
                                addedBatchItems = if (isBatchManaged) restoredBatchItems else emptyList()
                            )
                        }
                    }
                }
                is NetworkResult.BusinessError -> _state.update { it.copy(stockError = Message.Real(result.message)) }
                is NetworkResult.HttpError -> _state.update { it.copy(stockError = Message.Real(result.message)) }
                is NetworkResult.NetworkError -> _state.update { it.copy(stockError = Message.Real(result.message)) }
                is NetworkResult.UnknownError -> _state.update { it.copy(stockError = Message.Real(result.message)) }
                else -> {}
            }
            _state.update { it.copy(isStockLoading = false) }
        }
    }

    private fun onOnHandStockSelected(stock: MaterialOnHandStock) {
        val availQty = stock.availableQty ?: 0.0
        val remainingQty = _state.value.remainingMaterialQty
        val maxQty = minOf(remainingQty, availQty)
        _state.update {
            it.copy(
                selectedOnHandStock = stock,
                availableStock = availQty,
                maxQty = maxQty,
                quantity = if (maxQty > 0) formatQty(maxQty) else "0",
                stockError = null,
                quantityError = null
            )
        }
    }

    private fun clearMaterial() {
        _state.update {
            it.copy(
                selectedMaterial = null,
                materialCodeInput = "",
                binData = null,
                binInput = "",
                binCodeError = null,
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                quantity = "",
                quantityError = null,
                stockError = null,
                addedBatchItems = emptyList(),
                batchQuantity = "",
                batchStockError = null,
                batchQuantityError = null,
                editingItemNumber = null
            )
        }
    }

    private fun addLine() {
        val st = _state.value
        val bin = st.binData
        val material = st.selectedMaterial

        if (material == null) {
            _state.update { it.copy(error = Message.Resource(R.string.please_select_material_first)) }
            return
        }
        if (bin == null) {
            _state.update { it.copy(binCodeError = Message.Resource(R.string.please_scan_bin_code_first)) }
            return
        }

        if (st.hasBatches) {
            if (st.addedBatchItems.isEmpty()) {
                _state.update { it.copy(batchStockError = Message.Resource(R.string.please_add_at_least_one_batch)) }
                return
            }

            val newLines = st.addedBatchItems.map { batchItem ->
                FinishedGoodsPlasticIssueLine(
                    materialCode = material.materialCode ?: "",
                    materialDescription = material.materialDescription ?: "",
                    plantCode = material.plantCode ?: "",
                    warehouseCode = bin.warehouseCode ?: "",
                    orderNumber = material.salesOrder ?: "",
                    itemNumber = material.itemNo ?: "",
                    remainingQuantity = material.remainingQuantity,
                    uom = material.uom ?: "",
                    receivedQuantity = batchItem.quantity,
                    workerGroupCode = st.selectedWorkersGroup?.workerGroupCode,
                    workerGroupName = st.selectedWorkersGroup?.spinnerLabel(),
                    storageBinCode = bin.storageBinCode,
                    batch = batchItem.stock.batch,
                    valuationType = batchItem.stock.valuationType,
                    salesOrder = material.salesOrder,
                    itemNo = material.itemNo,
                    orderQuantity = material.quantity,
                )
            }

            _state.update {
                it.copy(
                    addedItems = it.addedItems + newLines,
                    selectedMaterial = null,
                    materialCodeInput = "",
                    binData = null,
                    binInput = "",
                    binCodeError = null,
                    stockOnHandList = emptyList(),
                    selectedOnHandStock = null,
                    availableStock = 0.0,
                    quantity = "",
                    quantityError = null,
                    stockError = null,
                    addedBatchItems = emptyList(),
                    batchQuantity = "",
                    batchStockError = null,
                    batchQuantityError = null,
                    editingItemNumber = null
                )
            }
        } else {
            val stock = st.selectedOnHandStock
            if (st.stockOnHandList.any { !it.valuationType.isNullOrEmpty() } && stock == null) {
                _state.update { it.copy(stockError = Message.Resource(R.string.please_select_a_valuation_type)) }
                return
            }

            val qty = st.quantity.toDoubleOrNull() ?: 0.0
            if (qty <= 0) {
                _state.update { it.copy(quantityError = Message.Resource(R.string.please_enter_a_valid_quantity)) }
                return
            }
            val maxAllowed = if (stock != null) minOf(st.remainingMaterialQty, stock.availableQty ?: 0.0) else st.remainingMaterialQty
            if (qty > maxAllowed) {
                _state.update { it.copy(quantityError = Message.Resource(R.string.qty_exceed_max_qty) + formatQty(maxAllowed)) }
                return
            }

            val newLine = FinishedGoodsPlasticIssueLine(
                materialCode = material.materialCode ?: "",
                materialDescription = material.materialDescription ?: "",
                plantCode = material.plantCode ?: "",
                warehouseCode = bin.warehouseCode ?: "",
                orderNumber = material.salesOrder ?: "",
                itemNumber = material.itemNo ?: "",
                uom = material.uom ?: "",
                orderQuantity = material.quantity,
                remainingQuantity = material.remainingQuantity,
                receivedQuantity = qty,
                workerGroupCode = st.selectedWorkersGroup?.workerGroupCode,
                workerGroupName = st.selectedWorkersGroup?.spinnerLabel(),
                storageBinCode = bin.storageBinCode,
                batch = stock?.batch,
                valuationType = stock?.valuationType,
                salesOrder = material.salesOrder,
                itemNo = material.itemNo
            )

            _state.update {
                it.copy(
                    addedItems = it.addedItems + newLine,
                    selectedMaterial = null,
                    materialCodeInput = "",
                    binData = null,
                    binInput = "",
                    binCodeError = null,
                    stockOnHandList = emptyList(),
                    selectedOnHandStock = null,
                    availableStock = 0.0,
                    quantity = "",
                    quantityError = null,
                    stockError = null,
                    addedBatchItems = emptyList(),
                    batchQuantity = "",
                    batchStockError = null,
                    batchQuantityError = null,
                    editingItemNumber = null
                )
            }
        }
    }

    private fun save() {
        val stateVal = _state.value
        if (stateVal.addedItems.isEmpty()) return

        val order = stateVal.order ?: return
        val firstLine = order.lines.firstOrNull()
        val shippingPointCode = firstLine?.shippingPointCode ?: ""
        val carNo = order.carNo ?: ""
        val workerGroupCode = stateVal.selectedWorkersGroup?.workerGroupCode ?: ""

        val linesDto = stateVal.addedItems.map { line ->
            IssueFinishedGoodsPlasticLineDto(
                salesOrder = line.salesOrder,
                itemNo = line.itemNo,
                materialCode = line.materialCode,
                quantity = line.receivedQuantity,
                uom = line.uom,
                plantCode = line.plantCode,
                warehouseCode = line.warehouseCode,
                storageBinCode = line.storageBinCode,
                batch = line.batch,
                valuationType = line.valuationType
            )
        }

        val request = IssueFinishedGoodsPlasticBodyDto(
            shippingPointCode = shippingPointCode,
            carNo = carNo,
            workerGroupCode = workerGroupCode,
            lines = ArrayList(linesDto)
        )

        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, savingError = null) }
            when (val result = issueFinishedGoodsPlasticUseCase(request)) {
                is NetworkResult.Success -> {
                    _state.update {
                        it.copy(
                            isSaving = false,
                            savingSuccess = true,
                            successMessage = Message.of(result.message, R.string.success_save_issue)
                        )
                    }
                }
                is NetworkResult.BusinessError -> {
                    _state.update { it.copy(isSaving = false, savingError = Message.Real(result.message)) }
                }
                is NetworkResult.HttpError -> {
                    _state.update { it.copy(isSaving = false, savingError = Message.Real(result.message)) }
                }
                is NetworkResult.NetworkError -> {
                    _state.update { it.copy(isSaving = false, savingError = Message.Real(result.message)) }
                }
                is NetworkResult.UnknownError -> {
                    _state.update { it.copy(isSaving = false, savingError = Message.Real(result.message)) }
                }
                else -> {
                    _state.update { it.copy(isSaving = false, savingError = Message.Resource(R.string.unknown_error)) }
                }
            }
        }
    }
}
