package net.gbs.gbswarehouse.ui.issue.issue_without_order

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import net.gbs.gbswarehouse.*
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.ui.MaterialImageButton
import net.gbs.gbswarehouse.ui.issue.OnHandStockSection
import net.gbs.gbswarehouse.ui.issue.issuing_direct_transfer.BinCodeInput
import net.gbs.gbswarehouse.ui.issue.issuing_direct_transfer.IssuingSelectedBinCard
import net.gbs.gbswarehouse.ui.theme.AppTheme
import net.gbs.honeywellscanner.ScannerEffect

@Composable
fun IssueWithoutOrderScreen(
    navController: NavController
) {
    val viewModel: IssueWithoutOrderViewModel = hiltViewModel()
    val colors = AppTheme.colors
    val accent = colors.orange

    ScannerEffect(onScan = viewModel::onBarcodeScanned)

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                title = stringResource(R.string.issuing),
                subtitle = stringResource(R.string.issue_without_order),
                accent = accent,
                onBack = { navController.popBackStack() }
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                // 1. Blind Issue Type Section
                item {
                    Spacer(Modifier.height(12.dp))
                    Section(label = stringResource(R.string.blind_issue_type), accent = accent) {
                        SearchableSpinner(
                            hint = stringResource(R.string.select_blind_issue_type),
                            items = viewModel.blindIssueTypesList,
                            itemLabel = { it.spinnerLabel() },
                            onItemSelected = { viewModel.selectBlindIssueType(it) },
                            searchText = viewModel.selectedBlindIssueType?.spinnerLabel() ?: ""
                        )
                    }
                }

                // 2. Storage Bin Selection Section (Shown only when Blind Issue Type is selected)
                if (viewModel.selectedBlindIssueType != null) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Section(label = stringResource(R.string.issued_from_warehouse_location_data), accent = accent) {
                            BinCodeInput(
                                value = viewModel.binInput,
                                onValueChange = {
                                    viewModel.onBinInputChanged(it)
                                    if (it.length >= 4) viewModel.scanBin(it)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (viewModel.binCodeError != null) {
                                Text(
                                    viewModel.binCodeError!!.text,
                                    color = colors.danger,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            if (viewModel.selBinData != null) {
                                Spacer(Modifier.height(8.dp))
                                IssuingSelectedBinCard(
                                    bin = viewModel.selBinData!!,
                                    accent = accent,
                                    onClear = { viewModel.clearBin() }
                                )
                            }
                        }
                    }
                }

                // 3. Item Data Section (Shown only when Storage Bin is selected & loaded)
                if (viewModel.selectedBlindIssueType != null && viewModel.selBinData != null) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Section(label = stringResource(R.string.item_data), accent = accent) {
                            if (viewModel.selectedMaterial == null) {
                                // Trigger box to open Material Bottom Sheet
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.dark)
                                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                        .clickable { viewModel.showMaterialBottomSheet = true }
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(R.string.select_material),
                                            color = colors.text,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Select Material",
                                            tint = accent
                                        )
                                    }
                                }

                                if (viewModel.isStockLoading) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        CircularProgressIndicator(color = accent)
                                    }
                                }

                                if (viewModel.matErrorMessage != null) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = viewModel.matErrorMessage!!.text,
                                        color = colors.danger,
                                        fontSize = 12.sp
                                    )
                                }
                            } else {
                                // Material Selected Card
                                val mat = viewModel.selectedMaterial!!
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.08f))
                                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(14.dp)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = mat.materialCode,
                                                    color = accent,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                MaterialImageButton(materialCode = mat.materialCode, accent = accent)
                                            }
                                            IconButton(
                                                onClick = { viewModel.clearMaterial() },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = "Clear",
                                                    tint = colors.danger
                                                )
                                            }
                                        }
                                        if (mat.materialDescription.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = mat.materialDescription,
                                                color = colors.text,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${stringResource(R.string.available_quantity)}: ${mat.totalAvailableQty}",
                                                color = colors.muted,
                                                fontSize = 12.sp
                                            )
                                            if (!mat.uom.isNullOrBlank()) {
                                                Text(
                                                    text = "${stringResource(R.string.select_or_enter_uom)}: ${mat.uom}",
                                                    color = colors.muted,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Stock / Valuation / Batch & Quantity Section (Shown only when Material is selected)
                if (viewModel.selectedBlindIssueType != null && viewModel.selBinData != null && viewModel.selectedMaterial != null) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Section(label = stringResource(R.string.available_stock_and_qty), accent = accent) {
                            OnHandStockSection(
                                stockList = viewModel.selectedMaterial!!.stocks,
                                selectedStock = viewModel.selectedOnHandStock,
                                availableQty = viewModel.availableQty,
                                isStockLoading = viewModel.isStockLoading,
                                stockError = null,
                                stockSearchText = viewModel.stockSearchText,
                                onSearchTextChanged = { viewModel.onStockSearchTextChanged(it) },
                                onStockSelected = { viewModel.selectOnHandStock(it) },
                                accent = accent
                            )

                            Spacer(Modifier.height(10.dp))
                            Field(
                                label = "${stringResource(R.string.qty_)} (${stringResource(R.string.available_qty_label, viewModel.availableQty.toString())})",
                                hint = stringResource(R.string.enter_quantity),
                                value = viewModel.quantity,
                                onValueChange = { viewModel.onQuantityChanged(it) },
                                isNumber = true,
                                withLabel = true
                            )
                            if (viewModel.quantityError != null) {
                                Text(
                                    viewModel.quantityError!!.text,
                                    color = colors.danger,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // 5. Additional Data Section & Execute Issue (Shown only when Material & Quantity are validly filled)
                if (viewModel.isValid) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        Section(label = stringResource(R.string.additional_data), accent = accent) {
                            Field(
                                label = stringResource(R.string.reference_optional),
                                hint = stringResource(R.string.enter_reference),
                                value = viewModel.reference,
                                onValueChange = { viewModel.reference = it }
                            )
                            Spacer(Modifier.height(10.dp))
                            Field(
                                label = stringResource(R.string.recipient_optional),
                                hint = stringResource(R.string.enter_recipient),
                                value = viewModel.recipient,
                                onValueChange = { viewModel.recipient = it }
                            )
                            Spacer(Modifier.height(10.dp))
                            Field(
                                label = stringResource(R.string.notes_optional),
                                hint = stringResource(R.string.enter_notes),
                                value = viewModel.notes,
                                onValueChange = { viewModel.notes = it }
                            )
                        }

                        Spacer(Modifier.height(20.dp))
                        FullBtn(
                            label = stringResource(R.string.execute_issue),
                            color = accent,
                            onClick = { viewModel.saveBlindIssue() },
                            saving = viewModel.isSaving,
                            enabled = viewModel.isValid
                        )
                    }
                }
            }
        }

        // Materials Bottom Sheet Dialog
        if (viewModel.showMaterialBottomSheet) {
            val filteredList = remember(viewModel.materialsInBin, viewModel.materialSearchText) {
                if (viewModel.materialSearchText.isBlank()) {
                    viewModel.materialsInBin
                } else {
                    viewModel.materialsInBin.filter {
                        it.materialCode.contains(viewModel.materialSearchText, ignoreCase = true) ||
                                it.materialDescription.contains(viewModel.materialSearchText, ignoreCase = true)
                    }
                }
            }
            BottomSheetDialog(
                title = stringResource(R.string.select_material),
                onClose = { viewModel.showMaterialBottomSheet = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Field(
                        label = "",
                        hint = stringResource(R.string.search_material_code_hint),
                        value = viewModel.materialSearchText,
                        onValueChange = { viewModel.materialSearchText = it }
                    )
                    Spacer(Modifier.height(12.dp))
                    if (filteredList.isEmpty()) {
                        Text(
                            text = stringResource(R.string.no_items_found),
                            color = colors.muted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(filteredList) { matItem ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(colors.dark)
                                        .border(1.dp, colors.border2, RoundedCornerShape(10.dp))
                                        .clickable { viewModel.selectMaterial(matItem) }
                                        .padding(12.dp)
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = matItem.materialCode,
                                                color = accent,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp
                                            )
                                            Text(
                                                text = "${stringResource(R.string.available_quantity)}: ${matItem.totalAvailableQty}",
                                                color = accent,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                        if (matItem.materialDescription.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = matItem.materialDescription,
                                                color = colors.text,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (viewModel.successResult != null) {
            SuccessDialog(
                accent = accent,
                message = viewModel.successResult?.text ?: stringResource(R.string.success_save_issue),
                onClose = {
                    viewModel.successResult = null
                }
            )
        }

        if (viewModel.errorMessage != null) {
            ErrorDialog(
                accent = colors.danger,
                message = viewModel.errorMessage!!.text,
                onClose = {
                    viewModel.errorMessage = null
                }
            )
        }
    }
}
