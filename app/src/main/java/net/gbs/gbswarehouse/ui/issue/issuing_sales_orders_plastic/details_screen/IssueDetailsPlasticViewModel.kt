package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.details_screen

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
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
import net.gbs.gbswarehouse.StockSelectionRestore
import net.gbs.gbswarehouse.resolveStockSelection
import net.gbs.gbswarehouse.spinnerLabel
import net.gbs.gbswarehouse.formatQty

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

    private var pendingStockRestore: StockSelectionRestore? = null

    fun onBarcodeScanned(code: String) {
        onEvent(IssueDetailsPlasticEvent.OnBarcodeScanned(code))
    }

    fun onEvent(event: IssueDetailsPlasticEvent) {
        when (event) {
            is IssueDetailsPlasticEvent.LoadOrderDetails -> loadOrderDetails(event.carNo)
            is IssueDetailsPlasticEvent.OnBarcodeScanned -> {
                if (_state.value.selectedMaterial == null) {
                    val material = _state.value.order?.lines?.find { it.materialCode == event.code }
                    if (material != null) {
                        onEvent(IssueDetailsPlasticEvent.OnMaterialSelected(material))
                    } else {
                        _state.update {
                            it.copy(
                                error = Message.Resource(R.string.material_not_found_in_list),
                                showMaterialDialog = false
                            )
                        }
                    }
                } else if (_state.value.binData == null || _state.value.binInput.isEmpty()) {
                    scanBin(event.code)
                } else {
                    val material = _state.value.order?.lines?.find { it.materialCode == event.code }
                    if (material != null) {
                        onEvent(IssueDetailsPlasticEvent.OnMaterialSelected(material))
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

            is IssueDetailsPlasticEvent.OnMaterialCodeInputChanged -> _state.update { it.copy(materialCodeInput = event.text) }
            is IssueDetailsPlasticEvent.OnMaterialSelected -> selectMaterial(event.item)
            is IssueDetailsPlasticEvent.OnMaterialSearchTextChanged -> {
                _state.update { it.copy(materialSearchText = event.text) }
                filterMaterials()
            }
            is IssueDetailsPlasticEvent.OnToggleMaterialDialog -> _state.update { it.copy(showMaterialDialog = !it.showMaterialDialog) }
            is IssueDetailsPlasticEvent.OnClearMaterial -> clearMaterial()
            is IssueDetailsPlasticEvent.OnQuantityChanged -> {
                val maxQty = _state.value.maxQty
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
            is IssueDetailsPlasticEvent.OnSave -> save()
            is IssueDetailsPlasticEvent.OnDismissDialogs -> _state.update { it.copy(savingSuccess = false, savingError = null) }
        }
    }

    private fun editLine(index: Int) {
        val line = _state.value.addedItems.getOrNull(index) ?: return
        _state.update { it.copy(addedItems = it.addedItems.toMutableList().apply { removeAt(index) }) }

        val mat = _state.value.order?.lines.orEmpty()
            .firstOrNull { it.materialCode == line.materialCode }
        if (mat == null) return
        selectMaterial(mat)

        val group = _state.value.workersGroups.find { it.workerGroupCode == line.workerGroupCode }
        _state.update {
            it.copy(
                binInput = line.storageBinCode ?: "",
                quantity = formatQty(line.receivedQuantity),
                selectedWorkersGroup = group,
                workersGroupSearchText = group?.spinnerLabel() ?: "",
                quantityError = null,
                stockError = null
            )
        }

        if (line.storageBinCode.isNullOrEmpty()) return
        pendingStockRestore = StockSelectionRestore(
            batch = line.batch,
            valuationType = line.valuationType,
            qty = formatQty(line.receivedQuantity)
        )
        scanBin(line.storageBinCode)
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

    private fun selectMaterial(item: FinishedGoodsPlasticItem) {
        val alreadyAdded = _state.value.addedItems.any { it.materialCode == item.materialCode }
        if (alreadyAdded) {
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
                maxQty = item.remainingQuantity ?: item.quantity ?: 0.0,
                quantity = formatQty(item.remainingQuantity ?: item.quantity ?: 0.0),
                quantityError = null,
                stockError = null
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
                maxQty = 0.0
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
                        val remainingQty = material.remainingQuantity ?: 0.0
                        val resolved = resolveStockSelection(stockList, remainingQty, pendingStockRestore)
                        pendingStockRestore = null
                        _state.update {
                            it.copy(
                                stockOnHandList = stockList,
                                selectedOnHandStock = resolved.selected,
                                availableStock = resolved.availableQty,
                                maxQty = resolved.maxQty,
                                quantity = resolved.qty,
                                stockSearch = resolved.searchText,
                                quantityError = null,
                                stockError = null,
                                isStockLoading = false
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
        val remainingQty = _state.value.selectedMaterial?.remainingQuantity ?: 0.0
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
                stockError = null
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
        val stock = st.selectedOnHandStock
        if (stock == null) {
            _state.update { it.copy(stockError = Message.Resource(R.string.please_select_a_valuation_type)) }
            return
        }
        val qty = st.quantity.toDoubleOrNull() ?: 0.0
        if (qty <= 0) {
            _state.update { it.copy(quantityError = Message.Resource(R.string.please_enter_a_valid_quantity)) }
            return
        }
        if (qty > st.maxQty) {
            _state.update { it.copy(quantityError = Message.Resource(R.string.qty_exceed_max_qty) + formatQty(st.maxQty)) }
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
            receivedQuantity = qty,
            workerGroupCode = st.selectedWorkersGroup?.workerGroupCode,
            workerGroupName = st.selectedWorkersGroup?.spinnerLabel(),
            storageBinCode = bin.storageBinCode,
            batch = stock.batch,
            valuationType = stock.valuationType,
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
                stockError = null
            )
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
