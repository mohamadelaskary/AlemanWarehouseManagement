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
import net.gbs.gbswarehouse.domain.model.BlindReceiveMaterial
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.model.StorageBinLocation
import net.gbs.gbswarehouse.domain.usecase.issuing.CreateBlindIssueUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetBlindIssueTypesUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetMaterialOnHandStockUseCase
import net.gbs.gbswarehouse.domain.usecase.issuing.GetStorageBinLocationIssuingUseCase
import net.gbs.gbswarehouse.domain.usecase.receiving.SearchBlindReceiveMaterialsUseCase
import javax.inject.Inject

@HiltViewModel
class IssueWithoutOrderViewModel @Inject constructor(
    private val getBlindIssueTypesUseCase: GetBlindIssueTypesUseCase,
    private val searchBlindReceiveMaterialsUseCase: SearchBlindReceiveMaterialsUseCase,
    private val getStorageBinLocationIssuingUseCase: GetStorageBinLocationIssuingUseCase,
    private val getMaterialOnHandStockUseCase: GetMaterialOnHandStockUseCase,
    private val createBlindIssueUseCase: CreateBlindIssueUseCase
) : ViewModel() {

    var blindIssueTypesList by mutableStateOf<List<BlindIssueType>>(emptyList())
    var selectedBlindIssueType by mutableStateOf<BlindIssueType?>(null)

    var materialCodeInput by mutableStateOf("")
    var materialDescription by mutableStateOf("")
    var searchedMaterials by mutableStateOf<List<BlindReceiveMaterial>>(emptyList())
    var selectedMaterial by mutableStateOf<BlindReceiveMaterial?>(null)

    var binInput by mutableStateOf("")
    var selBinData by mutableStateOf<StorageBinLocation?>(null)
    var binCodeError by mutableStateOf<Message?>(null)
    var isBinLoading by mutableStateOf(false)

    var stockOnHandList by mutableStateOf<List<MaterialOnHandStock>>(emptyList())
    var selectedOnHandStock by mutableStateOf<MaterialOnHandStock?>(null)
    var stockSearchText by mutableStateOf("")
    var isStockLoading by mutableStateOf(false)
    var availableQty by mutableStateOf(0.0)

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

    fun onMaterialCodeChanged(code: String) {
        materialCodeInput = code
        if (code.isBlank()) {
            materialDescription = ""
            selectedMaterial = null
            searchedMaterials = emptyList()
            clearStock()
        } else {
            searchMaterials(code)
        }
    }

    private fun searchMaterials(filter: String) {
        viewModelScope.launch {
            when (val res = searchBlindReceiveMaterialsUseCase(filter)) {
                is NetworkResult.Success -> {
                    val list = res.data
                    val exactMatch = list.find { it.materialCode.equals(filter, ignoreCase = true) }
                    if (exactMatch != null) {
                        selectMaterial(exactMatch)
                    } else if (list.size == 1) {
                        selectMaterial(list.first())
                    } else {
                        searchedMaterials = list
                    }
                }
                else -> {
                    searchedMaterials = emptyList()
                }
            }
        }
    }

    fun selectMaterial(material: BlindReceiveMaterial) {
        selectedMaterial = material
        materialCodeInput = material.materialCode
        materialDescription = material.materialDescription
        searchedMaterials = emptyList()
        if (selBinData != null) {
            loadStock(selBinData!!.storageBinCode, material.materialCode)
        }
    }

    fun onBarcodeScanned(barcode: String) {
        if (materialCodeInput.isBlank() || selectedMaterial == null) {
            onMaterialCodeChanged(barcode)
        } else if (selBinData == null) {
            onBinInputChanged(barcode)
            scanBin(barcode)
        } else {
            // If material and bin are set, maybe scan barcode as material or quantity
            onMaterialCodeChanged(barcode)
        }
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
            when (val result = getStorageBinLocationIssuingUseCase(binCode)) {
                is NetworkResult.Success -> {
                    val bin = result.data
                    selBinData = bin
                    binInput = bin?.storageBinCode ?: binCode
                    binCodeError = null
                    if (materialCodeInput.isNotBlank()) {
                        loadStock(binInput, materialCodeInput)
                    }
                }
                is NetworkResult.BusinessError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                }
                is NetworkResult.HttpError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                }
                is NetworkResult.NetworkError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
                }
                is NetworkResult.UnknownError -> {
                    binCodeError = Message.real(result.message)
                    selBinData = null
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
        clearStock()
    }

    private fun loadStock(binCode: String, materialCode: String) {
        viewModelScope.launch {
            isStockLoading = true
            when (val res = getMaterialOnHandStockUseCase(binCode, materialCode)) {
                is NetworkResult.Success -> {
                    stockOnHandList = res.data ?: emptyList()
                    if (stockOnHandList.size == 1) {
                        selectOnHandStock(stockOnHandList.first())
                    } else if (stockOnHandList.isEmpty()) {
                        availableQty = 0.0
                        selectedOnHandStock = null
                    }
                }
                else -> {
                    stockOnHandList = emptyList()
                    availableQty = 0.0
                    selectedOnHandStock = null
                }
            }
            isStockLoading = false
        }
    }

    fun selectOnHandStock(stock: MaterialOnHandStock) {
        selectedOnHandStock = stock
        availableQty = stock.availableQty ?: 0.0
    }

    fun onStockSearchTextChanged(text: String) {
        stockSearchText = text
    }

    fun clearStock() {
        stockOnHandList = emptyList()
        selectedOnHandStock = null
        binCodeError = null
        stockSearchText = ""
        availableQty = 0.0
        quantity = ""
        quantityError = null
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
        val stockValid = if (stockOnHandList.isNotEmpty()) selectedOnHandStock != null else true
        return selectedBlindIssueType != null &&
                materialCodeInput.isNotBlank() &&
                materialDescription.isNotBlank() &&
                selBinData != null &&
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
            materialCode = materialCodeInput,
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
        materialCodeInput = ""
        materialDescription = ""
        selectedMaterial = null
        searchedMaterials = emptyList()
        clearBin()
        reference = ""
        recipient = ""
        notes = ""
    }
}
