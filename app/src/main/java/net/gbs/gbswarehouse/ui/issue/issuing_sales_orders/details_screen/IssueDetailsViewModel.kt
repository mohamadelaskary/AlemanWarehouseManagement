package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders.details_screen

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.IssueFinishedGoodsFeedBodyDto
import net.gbs.gbswarehouse.data.remote.dto.request.IssueFinishedGoodsFeedLineDto
import net.gbs.gbswarehouse.domain.model.FinishedGoodsFeedItem
import net.gbs.gbswarehouse.domain.model.FinishedGoodsFeedLine
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.usecase.GetAllWorkerGroupsUseCase
import net.gbs.gbswarehouse.domain.usecase.GetFinishedGoodsFeedOrderLinesUseCase
import net.gbs.gbswarehouse.domain.usecase.IssueFinishedGoodsFeedUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetMaterialOnHandStockUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetStorageBinLocationIssuingUseCase
import javax.inject.Inject
import net.gbs.gbswarehouse.StockSelectionRestore
import net.gbs.gbswarehouse.resolveStockSelection
import net.gbs.gbswarehouse.spinnerLabel

@HiltViewModel
class IssueDetailsViewModel @Inject constructor(
    private val getFinishedGoodsFeedOrderLinesUseCase: GetFinishedGoodsFeedOrderLinesUseCase,
    private val issueFinishedGoodsFeedUseCase: IssueFinishedGoodsFeedUseCase,
    private val getStorageBinLocationIssuingUseCase: GetStorageBinLocationIssuingUseCase,
    private val getMaterialOnHandStockUseCase: GetMaterialOnHandStockUseCase,
    private val getAllWorkerGroupsUseCase: GetAllWorkerGroupsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(IssueDetailsState())
    val state = _state.asStateFlow()

    /**
     * Quantity of the line being edited, held until the stock list for its bin has been
     * re-fetched by [loadBinStock] so the reload does not overwrite it with the maximum.
     */
    private var pendingStockRestore: StockSelectionRestore? = null

    fun onBarcodeScanned(code: String) {
        onEvent(IssueDetailsEvent.OnBarcodeScanned(code))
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
            matches.size == 1 -> onEvent(IssueDetailsEvent.OnMaterialSelected(matches.first()))
            else -> _state.update {
                it.copy(
                    showMaterialDialog = true,
                    materialSearchText = code,
                    filteredMaterials = matches
                )
            }
        }
    }

    fun onEvent(event: IssueDetailsEvent) {
        when (event) {
            is IssueDetailsEvent.LoadOrderDetails -> loadOrderDetails(event.carNo)
            is IssueDetailsEvent.OnBarcodeScanned -> {
                // Bin first: while no bin has been scanned every code is treated as a bin
                // code. Once a bin is loaded the code is treated as a material code and the
                // bin (and its stock) is kept until the user clears it.
                if (_state.value.binData == null) {
                    _state.update { it.copy(binInput = event.code) }
                    scanBin(event.code)
                } else {
                    handleScannedMaterial(event.code)
                }
            }
            is IssueDetailsEvent.OnBinInputChanged -> _state.update { it.copy(binInput = event.text, binCodeError = null) }
            is IssueDetailsEvent.OnScanBin -> scanBin(event.binCode)
            is IssueDetailsEvent.OnClearBin -> clearBin()
            is IssueDetailsEvent.OnStockSearchTextChanged -> _state.update { it.copy(stockSearch = event.text) }
            is IssueDetailsEvent.OnOnHandStockSelected -> onOnHandStockSelected(event.stock)

            is IssueDetailsEvent.OnMaterialCodeInputChanged -> _state.update { it.copy(materialCodeInput = event.text) }
            is IssueDetailsEvent.OnMaterialSelected -> selectMaterial(event.item)
            is IssueDetailsEvent.OnMaterialSearchTextChanged -> {
                _state.update { it.copy(materialSearchText = event.text) }
                filterMaterials()
            }
            is IssueDetailsEvent.OnToggleMaterialDialog -> _state.update { it.copy(showMaterialDialog = !it.showMaterialDialog) }
            is IssueDetailsEvent.OnClearMaterial -> clearMaterial()
            is IssueDetailsEvent.OnQuantityChanged -> {
                val maxQty = _state.value.maxQty
                val qtyValue = event.text.toDoubleOrNull() ?: 0.0
                val error = if (qtyValue > maxQty) {
                    Message.Resource(R.string.qty_exceed_max_qty) + formatQty(maxQty)
                } else null
                _state.update { it.copy(quantity = event.text, quantityError = error) }
            }
            is IssueDetailsEvent.OnWorkersGroupSelected -> _state.update { it.copy(selectedWorkersGroup = event.workersGroup) }
            is IssueDetailsEvent.OnWorkersGroupSearchTextChanged -> _state.update { it.copy(workersGroupSearchText = event.text) }
            is IssueDetailsEvent.OnAddLine -> addLine()
            is IssueDetailsEvent.OnDeleteLine -> {
                _state.update { it.copy(addedItems = it.addedItems.toMutableList().apply { removeAt(event.index) }) }
            }
            is IssueDetailsEvent.OnEditLine -> editLine(event.index)
            is IssueDetailsEvent.OnSave -> save()
            is IssueDetailsEvent.OnDismissDialogs -> _state.update { it.copy(savingSuccess = false, savingError = null) }
        }
    }

    private fun formatQty(qty: Double): String {
        return if (qty % 1.0 == 0.0) qty.toLong().toString() else qty.toString()
    }

    private fun editLine(index: Int) {
        val line = _state.value.addedItems.getOrNull(index) ?: return
        _state.update {
            it.copy(
                addedItems = it.addedItems.toMutableList().apply { removeAt(index) },
                selectedMaterial = null,
                materialCodeInput = "",
                quantity = "",
                quantityError = null,
                selectedOnHandStock = null,
                stockOnHandList = emptyList(),
                availableStock = 0.0,
                maxQty = 0.0,
                stockError = null,
                stockSearch = ""
            )
        }

        // Re-select the material so the stock / quantity section becomes usable again. Search
        // the unfiltered order items, otherwise this fails while a material search text is set.
        val mat = _state.value.order?.lines.orEmpty()
            .firstOrNull { it.itemNo == line.itemNumber } ?: return

        val group = _state.value.workersGroups.find { it.workerGroupCode == line.workerGroupCode }
        _state.update {
            it.copy(
                selectedMaterial = mat,
                materialCodeInput = mat.materialCode ?: "",
                quantity = formatQty(line.receivedQuantity),
                selectedWorkersGroup = group,
                workersGroupSearchText = group?.spinnerLabel() ?: "",
                quantityError = null,
                stockError = null,
                error = null
            )
        }

        if (line.storageBinCode.isNullOrEmpty()) {
            _state.update { it.copy(binData = null, binInput = "", binStockList = emptyList()) }
            return
        }

        // Re-scan the bin (which reloads all of its stock), then re-apply the saved batch /
        // valuation type and quantity once the stock list arrives.
        pendingStockRestore = StockSelectionRestore(
            batch = line.batch,
            valuationType = line.valuationType,
            qty = formatQty(line.receivedQuantity)
        )
        _state.update { it.copy(binInput = line.storageBinCode ?: "") }
        scanBin(line.storageBinCode ?: "")
    }

    private fun loadOrderDetails(carNo: String) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            when (val result = getFinishedGoodsFeedOrderLinesUseCase(carNo)) {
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
                    _state.update { it.copy(isLoading = false, error = Message.Real("Failed to load order items")) }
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

    private fun selectMaterial(item: FinishedGoodsFeedItem) {
        val st = _state.value
        if (st.binData == null) {
            _state.update {
                it.copy(
                    error = Message.Resource(R.string.please_scan_bin_code_first),
                    showMaterialDialog = false
                )
            }
            return
        }
        if (st.remainingOrderedQty(item) <= 0.0) {
            _state.update {
                it.copy(
                    error = Message.Resource(R.string.material_already_added),
                    showMaterialDialog = false
                )
            }
            return
        }

        pendingStockRestore = null
        _state.update {
            it.copy(
                selectedMaterial = item,
                materialCodeInput = item.materialCode ?: "",
                showMaterialDialog = false,
                error = null,
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = 0.0,
                quantity = "",
                quantityError = null,
                stockError = null,
                stockSearch = ""
            )
        }

        // The bin keeps its already loaded stock; just filter it for the new material.
        if (!st.isStockLoading) {
            applyStockForMaterial()
        }
    }

    private fun clearMaterial() {
        _state.update {
            it.copy(
                selectedMaterial = null,
                materialCodeInput = "",
                quantity = "",
                quantityError = null,
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = 0.0,
                stockError = null,
                stockSearch = "",
                error = null
            )
        }
    }

    private fun scanBin(code: String) {
        viewModelScope.launch {
            _state.update { it.copy(isBinLoading = true, binCodeError = null) }
            when (val result = getStorageBinLocationIssuingUseCase(code)) {
                is NetworkResult.Success -> {
                    val bin = result.data
                    _state.update {
                        it.copy(
                            isBinLoading = false,
                            binData = bin,
                            binInput = bin.storageBinCode ?: code,
                            binCodeError = null
                        )
                    }
                    // Bin was scanned first: load every stock row in it. If a material is
                    // already selected (e.g. while editing a line) its stock is resolved
                    // right after the list arrives.
                    loadBinStock(bin.storageBinCode ?: code)
                }
                is NetworkResult.BusinessError -> binScanFailed(Message.Real(result.message))
                is NetworkResult.HttpError -> binScanFailed(Message.Real(result.message))
                is NetworkResult.NetworkError -> binScanFailed(Message.Real(result.message))
                is NetworkResult.UnknownError -> binScanFailed(Message.Real(result.message))
                else -> binScanFailed(Message.Real("Invalid bin code"))
            }
        }
    }

    private fun binScanFailed(error: Message) {
        _state.update {
            it.copy(
                isBinLoading = false,
                binCodeError = error,
                binInput = "",
                binData = null,
                binStockList = emptyList(),
                selectedMaterial = null,
                materialCodeInput = "",
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = 0.0,
                quantity = "",
                quantityError = null,
                stockError = null,
                stockSearch = ""
            )
        }
    }

    private fun clearBin() {
        _state.update {
            it.copy(
                binData = null,
                binInput = "",
                binCodeError = null,
                binStockList = emptyList(),
                selectedMaterial = null,
                materialCodeInput = "",
                quantity = "",
                quantityError = null,
                selectedOnHandStock = null,
                stockOnHandList = emptyList(),
                availableStock = 0.0,
                maxQty = 0.0,
                stockError = null,
                stockSearch = "",
                error = null,
                isStockLoading = false
            )
        }
    }

    /** Loads every stock row that exists in the scanned bin (no material filter). */
    private suspend fun loadBinStock(storageBinCode: String) {
        _state.update { it.copy(isStockLoading = true, stockError = null) }
        when (val result = getMaterialOnHandStockUseCase(storageBinCode, null)) {
            is NetworkResult.Success -> {
                val rows = result.data ?: emptyList()
                _state.update { it.copy(binStockList = rows) }
                if (_state.value.selectedMaterial != null) {
                    applyStockForMaterial()
                } else {
                    _state.update { it.copy(isStockLoading = false) }
                }
            }
            is NetworkResult.BusinessError -> stockLoadFailed(Message.Real(result.message))
            is NetworkResult.HttpError -> stockLoadFailed(Message.Real(result.message))
            is NetworkResult.NetworkError -> stockLoadFailed(Message.Real(result.message))
            is NetworkResult.UnknownError -> stockLoadFailed(Message.Real(result.message))
            else -> stockLoadFailed(Message.Real("Failed to load stock"))
        }
    }

    private fun stockLoadFailed(error: Message) {
        _state.update {
            it.copy(
                isStockLoading = false,
                binStockList = emptyList(),
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = 0.0,
                quantity = "",
                stockError = error
            )
        }
    }

    /**
     * Filters the loaded bin stock for the selected material and works out the batch /
     * valuation selection and the maximum issue quantity (stock on hand vs order remaining).
     */
    private fun applyStockForMaterial() {
        val st = _state.value
        val material = st.selectedMaterial
        val bin = st.binData
        if (material == null || bin == null) {
            _state.update { it.copy(isStockLoading = false) }
            return
        }

        val rows = adjustedStockRows(
            allRows = st.binStockList,
            materialCode = material.materialCode ?: "",
            binCode = bin.storageBinCode ?: ""
        )
        if (rows.isEmpty()) {
            pendingStockRestore = null
            _state.update {
                it.copy(
                    isStockLoading = false,
                    stockOnHandList = emptyList(),
                    selectedOnHandStock = null,
                    availableStock = 0.0,
                    maxQty = 0.0,
                    quantity = "0",
                    stockSearch = "",
                    stockError = Message.Resource(R.string.no_stock_available)
                )
            }
            return
        }

        val resolved = resolveStockSelection(rows, st.remainingOrderedQty(material), pendingStockRestore)
        pendingStockRestore = null
        _state.update {
            it.copy(
                isStockLoading = false,
                stockOnHandList = rows,
                selectedOnHandStock = resolved.selected,
                availableStock = resolved.availableQty,
                maxQty = resolved.maxQty,
                quantity = resolved.qty,
                stockSearch = resolved.searchText,
                quantityError = null,
                stockError = null
            )
        }
    }

    /**
     * Returns the bin stock rows for [materialCode] with the quantity already added to lines
     * of this session subtracted, so the remaining quantity in the bin is used for validation.
     */
    private fun adjustedStockRows(
        allRows: List<MaterialOnHandStock>,
        materialCode: String,
        binCode: String
    ): List<MaterialOnHandStock> {
        val addedForMaterial = _state.value.addedItems.filter {
            it.materialCode == materialCode && it.storageBinCode == binCode
        }
        return allRows.filter { it.materialCode == materialCode }.map { row ->
            val used = addedForMaterial.filter {
                (it.batch ?: "") == (row.batch ?: "") &&
                    (it.valuationType ?: "") == (row.valuationType ?: "")
            }.sumOf { it.receivedQuantity }
            row.copy(availableQty = ((row.availableQty ?: 0.0) - used).coerceAtLeast(0.0))
        }
    }

    private fun onOnHandStockSelected(stock: MaterialOnHandStock) {
        val st = _state.value
        val availQty = stock.availableQty ?: 0.0
        val remainingQty = st.selectedMaterial?.let { st.remainingOrderedQty(it) } ?: 0.0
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

    private fun filterMaterials() {
        val query = _state.value.materialSearchText
        val items = _state.value.order?.lines ?: emptyList()
        val filtered = if (query.isEmpty()) {
            items
        } else {
            items.filter {
                it.materialCode?.contains(query, ignoreCase = true) == true ||
                        it.materialDescription?.contains(query, ignoreCase = true) == true
            }
        }
        _state.update { it.copy(filteredMaterials = filtered) }
    }

    private fun addLine() {
        val st = _state.value
        val bin = st.binData
        val material = st.selectedMaterial

        if (bin == null) {
            _state.update { it.copy(binCodeError = Message.Resource(R.string.please_scan_bin_code_first)) }
            return
        }
        if (material == null) {
            _state.update { it.copy(error = Message.Resource(R.string.please_select_material_first)) }
            return
        }

        val isBatchManaged = st.stockOnHandList.any { it.isBatchManaged == true }
        val hasValuationType = !isBatchManaged && st.stockOnHandList.any { !it.valuationType.isNullOrEmpty() }
        val isBatchOrValuationManaged = isBatchManaged || hasValuationType

        if (isBatchOrValuationManaged && st.selectedOnHandStock == null) {
            val err: Message = if (isBatchManaged) Message.Resource(R.string.select_a_batch) else Message.Resource(R.string.select_valuation_type)
            _state.update { it.copy(stockError = err) }
            return
        }

        val qty = st.quantity.toDoubleOrNull() ?: 0.0
        if (qty <= 0) {
            _state.update { it.copy(quantityError = Message.Resource(R.string.please_enter_valid_quantity)) }
            return
        }

        // Quantity must not exceed both the order remaining quantity and the stock left in
        // the bin (for the chosen batch / valuation type when the material is managed).
        val stockLeft = if (isBatchOrValuationManaged) {
            st.selectedOnHandStock?.availableQty ?: 0.0
        } else {
            st.stockOnHandList.sumOf { it.availableQty ?: 0.0 }
        }
        val maxAllowed = minOf(st.remainingOrderedQty(material), stockLeft)
        if (qty > maxAllowed) {
            _state.update { it.copy(quantityError = Message.Resource(R.string.qty_exceed_max_qty) + formatQty(maxAllowed)) }
            return
        }

        val newLine = FinishedGoodsFeedLine(
            materialCode = material.materialCode ?: "",
            materialDescription = material.materialDescription ?: "",
            plantCode = material.plantCode ?: "",
            warehouseCode = bin.warehouseCode ?: "",
            orderNumber = material.salesOrder ?: st.order?.salesOrder ?: "",
            itemNumber = material.itemNo ?: "",
            uom = material.uom ?: "",
            receivedQuantity = qty,
            workerGroupCode = st.selectedWorkersGroup?.workerGroupCode,
            workerGroupName = st.selectedWorkersGroup?.workerGroupDescription,
            storageBinCode = bin.storageBinCode,
            batch = st.selectedOnHandStock?.batch,
            valuationType = st.selectedOnHandStock?.valuationType
        )

        // Keep the bin and its stock so the user can add more lines in the same bin. Only
        // the material selection / quantity of the current line is cleared.
        _state.update {
            it.copy(
                addedItems = it.addedItems + newLine,
                selectedMaterial = null,
                materialCodeInput = "",
                quantity = "",
                quantityError = null,
                stockOnHandList = emptyList(),
                selectedOnHandStock = null,
                availableStock = 0.0,
                maxQty = 0.0,
                stockError = null,
                stockSearch = "",
                error = null
            )
        }
    }

    private fun save() {
        val st = _state.value
        if (st.addedItems.isEmpty()) {
            _state.update { it.copy(savingError = Message.Real("Please add items first")) }
            return
        }
        
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, savingError = null) }
            val request = IssueFinishedGoodsFeedBodyDto(
                shippingPointCode = st.order?.lines?.firstOrNull()?.shippingPointCode,
                carNo = st.order?.carNo,
                workerGroupCode = st.selectedWorkersGroup?.workerGroupCode,
                lines = ArrayList(st.addedItems.map {
                    IssueFinishedGoodsFeedLineDto(
                        salesOrder = it.orderNumber,
                        itemNo = it.itemNumber,
                        materialCode = it.materialCode,
                        quantity = it.receivedQuantity,
                        uom = it.uom,
                        plantCode = it.plantCode,
                        warehouseCode = it.warehouseCode,
                        storageBinCode = it.storageBinCode,
                        batch = it.batch,
                        valuationType = it.valuationType
                    )
                })
            )
            
            when (val result = issueFinishedGoodsFeedUseCase(request)) {
                is NetworkResult.Success -> {
                    val updatedItems = result.data
                    _state.update {
                        it.copy(
                            isSaving = false,
                            savingSuccess = true,
                            successMessage = Message.real(result.message),
                            addedItems = emptyList(),
                            order = it.order?.copy(lines = updatedItems),
                            filteredMaterials = updatedItems,
                            selectedMaterial = null,
                            materialCodeInput = "",
                            binData = null,
                            binInput = "",
                            binCodeError = null,
                            binStockList = emptyList(),
                            stockOnHandList = emptyList(),
                            selectedOnHandStock = null,
                            availableStock = 0.0,
                            maxQty = 0.0,
                            quantity = "",
                            quantityError = null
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
