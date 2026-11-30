package net.gbs.gbswarehouse.ui.issue.issue_without_order

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.CreateBlindIssueRequestDto
import net.gbs.gbswarehouse.domain.model.BlindIssueType
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.model.StorageBinLocation
import net.gbs.gbswarehouse.domain.usecase.issuing.CreateBlindIssueUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetBlindIssueTypesUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetMaterialOnHandStockUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetStorageBinLocationIssuingUseCase
import javax.inject.Inject

data class BinMaterialItem(
    val materialCode: String,
    val materialDescription: String,
    val uom: String? = null,
    val totalAvailableQty: Double,
    val stocks: List<MaterialOnHandStock>
)

@HiltViewModel
class IssueWithoutOrderViewModel @Inject constructor(
    private val getBlindIssueTypesUseCase: GetBlindIssueTypesUseCase,
    private val getStorageBinLocationIssuingUseCase: GetStorageBinLocationIssuingUseCase,
    private val getMaterialOnHandStockUseCase: GetMaterialOnHandStockUseCase,
    private val createBlindIssueUseCase: CreateBlindIssueUseCase
) : ViewModel() {

    var blindIssueTypesList by mutableStateOf<List<BlindIssueType>>(emptyList())
    var selectedBlindIssueType by mutableStateOf<BlindIssueType?>(null)

    var binInput by mutableStateOf("")
    var selBinData by mutableStateOf<StorageBinLocation?>(null)
    var binCodeError by mutableStateOf<Message?>(null)
    var isBinLoading by mutableStateOf(false)

    var allStockOnHandList by mutableStateOf<List<MaterialOnHandStock>>(emptyList())
    var materialsInBin by mutableStateOf<List<BinMaterialItem>>(emptyList())
    var selectedMaterial by mutableStateOf<BinMaterialItem?>(null)
    var selectedOnHandStock by mutableStateOf<MaterialOnHandStock?>(null)
    var stockSearchText by mutableStateOf("")
    var isStockLoading by mutableStateOf(false)
    var matErrorMessage by mutableStateOf<Message?>(null)

    var showMaterialBottomSheet by mutableStateOf(false)
    var materialSearchText by mutableStateOf("")

    var availableQty by androidx.compose.runtime.mutableDoubleStateOf(0.0)

    var quantity by mutableStateOf("")
    var quantityError by mutableStateOf<Message?>(null)

    var reference by mutableStateOf("")
    var recipient by mutableStateOf("")
    var notes by mutableStateOf("")

    var isLoading by mutableStateOf(false)
    var isSaving by mutableStateOf(false)
    var errorMessage by mutableStateOf<Message?>(null)
    var successResult by mutableStateOf<Message?>(null)

    init {
        loadBlindIssueTypes()
    }

    private fun loadBlindIssueTypes() {
        viewModelScope.launch {
            isLoading = true
            when (val res = getBlindIssueTypesUseCase()) {
                is NetworkResult.Success -> {
                    blindIssueTypesList = res.data
                    if (blindIssueTypesList.size == 1) {
                        selectedBlindIssueType = blindIssueTypesList.first()
                    }
                }
                is NetworkResult.BusinessError -> errorMessage = Message.real(res.message)
                is NetworkResult.HttpError -> errorMessage = Message.real(res.message)
                is NetworkResult.NetworkError -> errorMessage = Message.real(res.message)
                is NetworkResult.UnknownError -> errorMessage = Message.real(res.message)
                is NetworkResult.Loading -> {}
            }
            isLoading = false
        }
    }

    fun selectBlindIssueType(type: BlindIssueType) {
        selectedBlindIssueType = type
    }

    fun onBinInputChanged(text: String) {
        binInput = text
        binCodeError = null
    }

    fun scanBin(binCode: String) {
        if (binCode.isBlank()) return
        viewModelScope.launch {
            isBinLoading = true
            binCodeError = null
            clearMaterial()
            when (val result = getStorageBinLocationIssuingUseCase(binCode)) {
                is NetworkResult.Success -> {
                    val bin = result.data
                    selBinData = bin
                    binInput = bin.storageBinCode
                    binCodeError = null
                    loadStockForBin(binInput)
                }
                is NetworkResult.BusinessError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                    clearStockData()
                }
                is NetworkResult.HttpError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                    clearStockData()
                }
                is NetworkResult.NetworkError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                    clearStockData()
                }
                is NetworkResult.UnknownError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                    clearStockData()
                }
                else -> {}
            }
            isBinLoading = false
        }
    }

    fun clearBin() {
        selBinData = null
        binInput = ""
        binCodeError = null
        clearStockData()
    }

    private fun loadStockForBin(storageBinCode: String) {
        viewModelScope.launch {
            isStockLoading = true
            matErrorMessage = null
            when (val res = getMaterialOnHandStockUseCase(storageBinCode = storageBinCode)) {
                is NetworkResult.Success -> {
                    val rawList = res.data
                    allStockOnHandList = rawList
                    if (rawList.isEmpty()) {
                        materialsInBin = emptyList()
                        matErrorMessage = Message.Resource(R.string.no_stock_in_bin)
                    } else {
                        val groupedMap = rawList.groupBy { it.materialCode ?: "" }
                        val groupedList = groupedMap.map { (code, stocks) ->
                            val desc = stocks.firstOrNull { !it.materialDescription.isNullOrEmpty() }?.materialDescription ?: ""
                            val uom = stocks.firstOrNull { !it.uom.isNullOrEmpty() }?.uom
                            val totalQty = stocks.sumOf { it.availableQty ?: 0.0 }
                            BinMaterialItem(
                                materialCode = code,
                                materialDescription = desc,
                                uom = uom,
                                totalAvailableQty = totalQty,
                                stocks = stocks
                            )
                        }
                        materialsInBin = groupedList
                        matErrorMessage = null
                        if (groupedList.size == 1) {
                            selectMaterial(groupedList.first())
                        }
                    }
                }
                is NetworkResult.BusinessError -> matErrorMessage = Message.real(res.message)
                is NetworkResult.HttpError -> matErrorMessage = Message.real(res.message)
                is NetworkResult.NetworkError -> matErrorMessage = Message.real(res.message)
                is NetworkResult.UnknownError -> matErrorMessage = Message.real(res.message)
                else -> {}
            }
            isStockLoading = false
        }
    }

    fun selectMaterial(material: BinMaterialItem) {
        selectedMaterial = material
        showMaterialBottomSheet = false
        materialSearchText = ""
        matErrorMessage = null
        val stocks = material.stocks
        if (stocks.size == 1) {
            selectOnHandStock(stocks.first())
        } else {
            val isBatchManaged = stocks.any { it.isBatchManaged == true }
            val hasValuationType = !isBatchManaged && stocks.any { !it.valuationType.isNullOrEmpty() }
            if (!isBatchManaged && !hasValuationType) {
                selectOnHandStock(stocks.first())
            } else {
                selectedOnHandStock = null
                availableQty = 0.0
                quantity = ""
                quantityError = null
            }
        }
    }

    fun selectOnHandStock(stock: MaterialOnHandStock) {
        selectedOnHandStock = stock
        availableQty = stock.availableQty ?: 0.0
        if (quantity.isNotBlank()) {
            onQuantityChanged(quantity)
        }
    }

    fun onStockSearchTextChanged(text: String) {
        stockSearchText = text
    }

    fun clearMaterial() {
        selectedMaterial = null
        selectedOnHandStock = null
        stockSearchText = ""
        availableQty = 0.0
        quantity = ""
        quantityError = null
    }

    private fun clearStockData() {
        allStockOnHandList = emptyList()
        materialsInBin = emptyList()
        matErrorMessage = null
        clearMaterial()
    }

    fun onBarcodeScanned(barcode: String) {
        if (selBinData == null) {
            onBinInputChanged(barcode)
            scanBin(barcode)
        } else if (selectedMaterial == null) {
            val match = materialsInBin.find { it.materialCode.equals(barcode, ignoreCase = true) }
            if (match != null) {
                selectMaterial(match)
            } else {
                matErrorMessage = Message.Resource(R.string.material_not_found_in_selected_bin)
            }
        } else {
            val match = materialsInBin.find { it.materialCode.equals(barcode, ignoreCase = true) }
            if (match != null) {
                selectMaterial(match)
            }
        }
    }

    fun onQuantityChanged(qty: String) {
        quantity = qty
        val qtyVal = qty.toDoubleOrNull() ?: 0.0
        quantityError = if (qtyVal > availableQty) {
            Message.Resource(R.string.qty_exceed_max_qty)
        } else null
    }

    val isValid: Boolean get() {
        val qtyVal = quantity.toDoubleOrNull() ?: 0.0
        val stocks = selectedMaterial?.stocks ?: emptyList()
        val isBatchManaged = stocks.any { it.isBatchManaged == true }
        val hasValuationType = !isBatchManaged && stocks.any { !it.valuationType.isNullOrEmpty() }
        val stockValid = if (isBatchManaged || hasValuationType) selectedOnHandStock != null else (selectedMaterial != null)

        return selectedBlindIssueType != null &&
                selBinData != null &&
                selectedMaterial != null &&
                stockValid &&
                qtyVal > 0.0 &&
                qtyVal <= availableQty
    }

    fun saveBlindIssue() {
        if (!isValid) return
        val qtyVal = quantity.toDoubleOrNull() ?: 0.0

        val request = CreateBlindIssueRequestDto(
            movementType = selectedBlindIssueType?.movementType,
            plantCode = selBinData?.plantCode,
            warehouseCode = selBinData?.warehouseCode,
            storageBinCode = selBinData?.storageBinCode ?: binInput,
            materialCode = selectedMaterial?.materialCode,
            batch = selectedOnHandStock?.batch,
            valuationType = selectedOnHandStock?.valuationType,
            quantity = qtyVal,
            reference = reference.takeIf { it.isNotBlank() },
            recipient = recipient.takeIf { it.isNotBlank() },
            notes = notes.takeIf { it.isNotBlank() }
        )

        viewModelScope.launch {
            isSaving = true
            errorMessage = null
            when (val res = createBlindIssueUseCase(request)) {
                is NetworkResult.Success -> {
                    successResult = Message.real(res.data.ifBlank { "تم حفظ الصرف بنجاح" })
                    clearAll()
                }
                is NetworkResult.BusinessError -> errorMessage = Message.real(res.message)
                is NetworkResult.HttpError -> errorMessage = Message.real(res.message)
                is NetworkResult.NetworkError -> errorMessage = Message.real(res.message)
                is NetworkResult.UnknownError -> errorMessage = Message.real(res.message)
                else -> {}
            }
            isSaving = false
        }
    }

    fun clearAll() {
        selectedBlindIssueType = blindIssueTypesList.firstOrNull()
        clearBin()
        reference = ""
        recipient = ""
        notes = ""
    }
}
