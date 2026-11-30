package net.gbs.gbswarehouse.ui.issue.bin_transfer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import net.gbs.gbswarehouse.*
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.ui.issue.issuing_direct_transfer.BinCodeInput
import net.gbs.gbswarehouse.ui.theme.AppTheme
import net.gbs.honeywellscanner.ScannerEffect

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BinTransferScreen(
    navController: NavController,
    viewModel: BinTransferViewModel = hiltViewModel()
) {
    val colors = AppTheme.colors
    val accent = YELLOW // Put away accent color

    ScannerEffect(onScan = viewModel::onBarcodeScanned)

    if (viewModel.errorMessage != null) {
        ErrorDialog(
            accent = colors.danger,
            message = viewModel.errorMessage!!.text,
            onClose = { viewModel.errorMessage = null }
        )
    }

    if (viewModel.successMessage != null) {
        SuccessDialog(
            accent = accent,
            message = viewModel.successMessage!!.text,
            onClose = { viewModel.successMessage = null }
        )
    }

    Scaffold(
        topBar = {
            TopBar(
                title = stringResource(R.string.putaway),
                subtitle = stringResource(R.string.bin_transfer_title),
                accent = accent,
                onBack = { navController.popBackStack() },
                navController = navController
            )
        },
        containerColor = colors.bg
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // From Bin Section
            item {
                Section(label = stringResource(R.string.from_bin_label), accent = accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BinCodeInput(
                            value = viewModel.fromBinCode,
                            onValueChange = {
                                viewModel.onFromBinChanged(it)
                                if (it.length >= 3) viewModel.scanOrEnterFromBin(it)
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (viewModel.fromBinCode.isNotBlank()) {
                            IconButton(
                                onClick = { viewModel.clearFromBin() },
                                modifier = Modifier
                                    .padding(top = 20.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.dark)
                            ) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear Bin", tint = DANGER)
                            }
                        }
                    }

                    if (viewModel.isStockLoading) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            CircularProgressIndicator(color = accent)
                        }
                    }

                    if (viewModel.stockList.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.card, RoundedCornerShape(8.dp))
                                .border(1.dp, colors.border2, RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(stringResource(R.string.plant_label, viewModel.stockList.first().plantCode ?: ""), color = colors.text, fontSize = 12.sp)
                            Text(stringResource(R.string.warehouse_label, viewModel.stockList.first().warehouseCode ?: ""), color = colors.text, fontSize = 12.sp)
                            Text(stringResource(R.string.items_count_label, viewModel.stockList.size), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Material Section (Only enabled if From Bin has stock)
            if (viewModel.stockList.isNotEmpty()) {
                item {
                    Section(label = stringResource(R.string.material_details), accent = accent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Field(
                                label = stringResource(R.string.material_code),
                                hint = stringResource(R.string.scan_or_enter_material_code),
                                value = viewModel.materialInput,
                                onValueChange = {
                                    viewModel.materialInput = it
                                    val match = viewModel.stockList.find { l -> l.materialCode == it }
                                    if (match != null) viewModel.selectMaterial(match)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.showMaterialBottomSheet = true },
                                modifier = Modifier
                                    .padding(top = 20.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.dark)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search Material", tint = accent)
                            }
                        }

                        val stock = viewModel.selectedStock
                        if (stock != null) {
                            Spacer(Modifier.height(12.dp))
                            BinTransferMaterialCard(stock = stock, accent = accent, onClear = { viewModel.clearMaterial() })
                        }
                    }
                }
            }

            // Quantity & Destination Section (Only when material is selected)
            val currentStock = viewModel.selectedStock
            if (currentStock != null) {
                item {
                    Section(label = stringResource(R.string.destination_and_qty), accent = accent) {
                        // Destination Bin Selection
                        Text(stringResource(R.string.to_bin_label), color = colors.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = viewModel.selectedToBin?.let { "${it.storageBinCode} - ${it.storageBinName ?: ""}" } ?: "",
                                onValueChange = {},
                                readOnly = true,
                                placeholder = { Text(stringResource(R.string.select_bin), color = colors.muted) },
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { viewModel.showDestBottomSheet = true },
                                shape = RoundedCornerShape(8.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = accent,
                                    unfocusedBorderColor = colors.border2,
                                    focusedTextColor = colors.text,
                                    unfocusedTextColor = colors.text
                                )
                            )
                            IconButton(
                                onClick = { viewModel.showDestBottomSheet = true },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(colors.dark)
                            ) {
                                Icon(Icons.Default.Search, contentDescription = "Search Bin", tint = accent)
                            }
                        }

                        if (viewModel.isDestLoading) {
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(color = accent, modifier = Modifier.fillMaxWidth())
                        }

                        Spacer(Modifier.height(12.dp))
                        // Quantity input
                        Field(
                            label = "${stringResource(R.string.qty_)} (Available: ${currentStock.availableQty} ${currentStock.uom ?: ""})",
                            hint = stringResource(R.string.enter_quantity),
                            value = viewModel.quantity,
                            onValueChange = { viewModel.quantity = it },
                            isNumber = true,
                            withLabel = true
                        )

                        Spacer(Modifier.height(12.dp))
                        // Notes input
                        Field(
                            label = stringResource(R.string.notes_optional),
                            hint = stringResource(R.string.enter_notes),
                            value = viewModel.notes,
                            onValueChange = { viewModel.notes = it }
                        )
                    }
                }

                item {
                    Spacer(Modifier.height(10.dp))
                    FullBtn(
                        label = stringResource(R.string.execute_transfer),
                        color = accent,
                        onClick = { viewModel.saveTransfer() },
                        saving = viewModel.isSaving,
                        enabled = viewModel.isValid
                    )
                }
            }
        }
    }

    // Material Selection Bottom Sheet
    if (viewModel.showMaterialBottomSheet) {
        BottomSheetDialog(
            title = stringResource(R.string.select_item),
            onClose = { viewModel.showMaterialBottomSheet = false }
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Field(
                    label = "",
                    hint = stringResource(R.string.search_material_code_hint),
                    value = viewModel.materialSearch,
                    onValueChange = { viewModel.materialSearch = it }
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(viewModel.filteredMaterials) { stock ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.card2)
                                .border(1.dp, colors.border2, RoundedCornerShape(8.dp))
                                .clickable { viewModel.selectMaterial(stock) }
                                .padding(12.dp)
                        ) {
                            Column {
                                Text("${stock.materialCode} - ${stock.materialDescription ?: ""}", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${stringResource(R.string.batch)}: ${stock.batch ?: "N/A"}", color = colors.muted, fontSize = 12.sp)
                                    stock.availableQty?.let {
                                        Text(
                                            stringResource(
                                                R.string.avail,
                                                it,
                                                stock.uom ?: ""
                                            ), color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Destination Bin Selection Bottom Sheet
    if (viewModel.showDestBottomSheet) {
        BottomSheetDialog(
            title = stringResource(R.string.select_bin),
            onClose = { viewModel.showDestBottomSheet = false }
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Field(
                    label = "",
                    hint = stringResource(R.string.search_for_bin),
                    value = viewModel.destinationSearch,
                    onValueChange = { viewModel.destinationSearch = it }
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(viewModel.filteredDestinations) { dest ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.card2)
                                .border(1.dp, colors.border2, RoundedCornerShape(8.dp))
                                .clickable { viewModel.selectToBin(dest) }
                                .padding(12.dp)
                        ) {
                            Column {
                                Text("📍 ${dest.storageBinCode} - ${dest.storageBinName ?: ""}", color = colors.text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(stringResource(R.string.area_label, dest.logisticsAreaName ?: ""), color = colors.muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BinTransferMaterialCard(stock: net.gbs.gbswarehouse.domain.model.BinTransferStock, accent: Color, onClear: () -> Unit) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stock.materialCode ?: "", color = accent, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                IconButton(onClick = onClear, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = DANGER)
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(stock.materialDescription ?: "", color = colors.text, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${stringResource(R.string.batch)}: ${stock.batch ?: "N/A"}", color = colors.muted, fontSize = 12.sp)
                Text(stringResource(R.string.uom_label, stock.uom ?: ""), color = colors.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.on_hand_qty_label, stock.onHandQty ?: 0.0), color = colors.text, fontSize = 12.sp)
                Text("Available: ${stock.availableQty ?: 0.0}", color = accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
