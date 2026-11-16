package net.gbs.gbswarehouse.ui.issue.issue_without_order

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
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

                    Spacer(Modifier.height(8.dp))
                    Section(label = stringResource(R.string.item_data), accent = accent) {
                        Text(stringResource(R.string.material_code_required), color = colors.muted, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Field(
                            label = "",
                            hint = stringResource(R.string.search_material_code_hint),
                            value = viewModel.materialCodeInput,
                            onValueChange = { viewModel.onMaterialCodeChanged(it) }
                        )

                        if (viewModel.searchedMaterials.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.card, RoundedCornerShape(8.dp))
                                    .border(1.dp, colors.border2, RoundedCornerShape(8.dp))
                                    .padding(8.dp)
                            ) {
                                Text(stringResource(R.string.select_item), color = colors.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(4.dp))
                                viewModel.searchedMaterials.forEach { mat ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.dark)
                                            .clickable { viewModel.selectMaterial(mat) }
                                            .padding(10.dp)
                                    ) {
                                        Text("${mat.materialCode} - ${mat.materialDescription} (${mat.uom})", color = colors.text, fontSize = 12.sp)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                            }
                        }

                        if (viewModel.materialDescription.isNotBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = viewModel.materialDescription,
                                color = accent,
                                textAlign = TextAlign.Center,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().padding(4.dp)
                            )
                        }
                    }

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
                            Text(viewModel.binCodeError!!.text, color = colors.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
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

                    if (viewModel.selBinData != null && viewModel.materialCodeInput.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Section(label = stringResource(R.string.available_stock_and_qty), accent = accent) {
                            OnHandStockSection(
                                stockList = viewModel.stockOnHandList,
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
                                label = "${stringResource(R.string.qty_)} (${stringResource(R.string.available_qty_label, viewModel.availableQty)})",
                                hint = stringResource(R.string.enter_quantity),
                                value = viewModel.quantity,
                                onValueChange = { viewModel.onQuantityChanged(it) },
                                isNumber = true,
                                withLabel = true
                            )
                            if (viewModel.quantityError != null) {
                                Text(viewModel.quantityError!!.text, color = colors.danger, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }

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
