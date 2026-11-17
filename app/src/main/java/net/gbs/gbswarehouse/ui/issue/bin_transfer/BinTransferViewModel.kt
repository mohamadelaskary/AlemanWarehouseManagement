package net.gbs.gbswarehouse.ui.issue.bin_transfer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.CreateBinTransferRequestDto
import net.gbs.gbswarehouse.domain.model.BinTransferDestination
import net.gbs.gbswarehouse.domain.model.BinTransferStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.domain.usecase.issuing.IssuingUseCases
import javax.inject.Inject

@HiltViewModel
class BinTransferViewModel @Inject constructor(
    private val issuingUseCases: IssuingUseCases
) : ViewModel() {

    var fromBinCode by mutableStateOf("")
    var isStockLoading by mutableStateOf(false)
    var stockList by mutableStateOf<List<BinTransferStock>>(emptyList())

    var materialInput by mutableStateOf("")
    var materialSearch by mutableStateOf("")
    var showMaterialBottomSheet by mutableStateOf(false)
    var selectedStock by mutableStateOf<BinTransferStock?>(null)

    var quantity by mutableStateOf("")
    var notes by mutableStateOf("")

    var destinationBins by mutableStateOf<List<BinTransferDestination>>(emptyList())
    var isDestLoading by mutableStateOf(false)
    var destinationSearch by mutableStateOf("")
    var showDestBottomSheet by mutableStateOf(false)
    var selectedToBin by mutableStateOf<BinTransferDestination?>(null)

    var isSaving by mutableStateOf(false)
    var errorMessage by mutableStateOf<Message?>(null)
    var successMessage by mutableStateOf<Message?>(null)

    val filteredMaterials: List<BinTransferStock> get() {
        return if (materialSearch.isBlank()) stockList
        else stockList.filter {
            (it.materialCode?.lowercase()?.contains(materialSearch.lowercase()) == true) ||
            (it.materialDescription?.contains(materialSearch) == true) ||
            (it.batch?.lowercase()?.contains(materialSearch.lowercase()) == true)
        }
    }

    val filteredDestinations: List<BinTransferDestination> get() {
        return if (destinationSearch.isBlank()) destinationBins
        else destinationBins.filter {
            (it.storageBinCode?.lowercase()?.contains(destinationSearch.lowercase()) == true) ||
            (it.storageBinName?.contains(destinationSearch) == true) ||
            (it.logisticsAreaName?.contains(destinationSearch) == true)
        }
    }

    val isValid: Boolean get() {
        val qty = quantity.toDoubleOrNull() ?: 0.0
        val avail = selectedStock?.availableQty ?: 0.0
        return fromBinCode.isNotBlank() &&
                selectedStock != null &&
                selectedToBin != null &&
                qty > 0 &&
                qty <= avail
    }

    fun onFromBinChanged(code: String) {
        fromBinCode = code
        if (code.isBlank()) {
            clearFromBin()
        }
    }

    fun scanOrEnterFromBin(code: String) {
        if (code.isBlank()) return
        fromBinCode = code
        clearFromBinDataKeepBin(code)
        isStockLoading = true
        errorMessage = null

        viewModelScope.launch {
            when (val result = issuingUseCases.getBinTransferStockUseCase(code)) {
                is NetworkResult.Success -> {
                    isStockLoading = false
                    stockList = result.data ?: emptyList()
                    if (stockList.isEmpty()) {
                        errorMessage = Message.res(R.string.no_stock_in_bin)
                    } else {
                        val first = stockList.first()
                        if (!first.plantCode.isNullOrBlank() && !first.warehouseCode.isNullOrBlank()) {
                            loadDestinations(first.plantCode, first.warehouseCode)
                        }
                    }
                }
                is NetworkResult.BusinessError -> {
                    isStockLoading = false
                    errorMessage = Message.Real(result.message)
                }
                else -> {
                    isStockLoading = false
                    errorMessage = Message.res(R.string.error_in_connection)
                }
            }
        }
    }

    private fun loadDestinations(plantCode: String, warehouseCode: String) {
        isDestLoading = true
        viewModelScope.launch {
            when (val result = issuingUseCases.getBinTransferDestinationsUseCase(plantCode, warehouseCode)) {
                is NetworkResult.Success -> {
                    isDestLoading = false
                    destinationBins = result.data ?: emptyList()
                }
                is NetworkResult.BusinessError -> {
                    isDestLoading = false
                    errorMessage = Message.Real(result.message)
                }
                else -> {
                    isDestLoading = false
                }
            }
        }
    }

    fun selectMaterial(stock: BinTransferStock) {
        selectedStock = stock
        materialInput = stock.materialCode ?: ""
        showMaterialBottomSheet = false
        materialSearch = ""
        quantity = ""
    }

    fun clearMaterial() {
        selectedStock = null
        materialInput = ""
        quantity = ""
    }

    fun clearFromBin() {
        fromBinCode = ""
        stockList = emptyList()
        selectedStock = null
        materialInput = ""
        quantity = ""
        notes = ""
        destinationBins = emptyList()
        selectedToBin = null
    }

    private fun clearFromBinDataKeepBin(bin: String) {
        fromBinCode = bin
        stockList = emptyList()
        selectedStock = null
        materialInput = ""
        quantity = ""
        destinationBins = emptyList()
        selectedToBin = null
    }

    fun selectToBin(dest: BinTransferDestination) {
        selectedToBin = dest
        showDestBottomSheet = false
        destinationSearch = ""
    }

    fun clearToBin() {
        selectedToBin = null
    }

    fun onBarcodeScanned(barcode: String) {
        if (barcode.isBlank()) return
        if (fromBinCode.isBlank()) {
            scanOrEnterFromBin(barcode)
        } else if (selectedStock == null) {
            val match = stockList.find { it.materialCode == barcode || it.batch == barcode }
            if (match != null) {
                selectMaterial(match)
            } else {
                scanOrEnterFromBin(barcode)
            }
        } else if (selectedToBin == null) {
            val dest = destinationBins.find { it.storageBinCode == barcode }
            if (dest != null) {
                selectedToBin = dest
            } else {
                scanOrEnterFromBin(barcode)
            }
        } else {
            scanOrEnterFromBin(barcode)
        }
    }

    fun saveTransfer() {
        if (!isValid) return
        isSaving = true
        errorMessage = null

        viewModelScope.launch {
            val request = CreateBinTransferRequestDto(
                plantCode = selectedStock?.plantCode,
                warehouseCode = selectedStock?.warehouseCode,
                fromStorageBinCode = fromBinCode,
                toStorageBinCode = selectedToBin?.storageBinCode,
                materialCode = selectedStock?.materialCode,
                batch = selectedStock?.batch,
                valuationType = selectedStock?.valuationType,
                quantity = quantity.toDoubleOrNull(),
                notes = notes.ifBlank { null }
            )

            when (val result = issuingUseCases.createBinTransferUseCase(request)) {
                is NetworkResult.Success -> {
                    isSaving = false
                    successMessage = Message.of(result.data, R.string.transfer_success)
                    clearFromBin()
                }
                is NetworkResult.BusinessError -> {
                    isSaving = false
                    errorMessage = Message.Real(result.message)
                }
                else -> {
                    isSaving = false
                    errorMessage = Message.res(R.string.error_in_connection)
                }
            }
        }
    }
}
