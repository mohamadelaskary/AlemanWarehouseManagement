package net.gbs.gbswarehouse.ui.issue.issuing_sales_orders_plastic.details_screen

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import net.gbs.gbswarehouse.BottomSheetDialog
import net.gbs.gbswarehouse.ErrorDialog
import net.gbs.gbswarehouse.Field
import net.gbs.gbswarehouse.FullBtn
import net.gbs.gbswarehouse.OutlineBtn
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.SearchBox
import net.gbs.gbswarehouse.SearchableSpinner
import net.gbs.gbswarehouse.Section
import net.gbs.gbswarehouse.SuccessDialog
import net.gbs.gbswarehouse.TopBar
import net.gbs.gbswarehouse.WorkersGroupsSpinner
import net.gbs.gbswarehouse.batchSpinnerLabel
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticItem
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticIssueLine
import net.gbs.gbswarehouse.domain.model.MaterialOnHandStock
import net.gbs.gbswarehouse.domain.model.Message
import net.gbs.gbswarehouse.formatQty
import net.gbs.gbswarehouse.ui.MaterialImageButton
import net.gbs.gbswarehouse.ui.issue.OnHandStockSection
import net.gbs.gbswarehouse.ui.issue.issuing_cost_center.details_screen.IssuingSelectedBinCard
import net.gbs.gbswarehouse.ui.issue.issuing_cost_center.details_screen.MatCodeInput
import net.gbs.gbswarehouse.ui.receiving.ReceivingInfoCell
import net.gbs.gbswarehouse.ui.receiving.receiving_spare_parts_from_vendor.details_screen.BinCodeInput
import net.gbs.gbswarehouse.ui.theme.AppTheme
import net.gbs.honeywellscanner.ScannerEffect

data class GroupedIssuePlasticLine(
    val itemNumber: String,
    val materialCode: String,
    val materialDescription: String,
    val totalQuantity: Double,
    val uom: String,
    val storageBinCode: String?,
    val workerGroupName: String?,
    val lines: List<FinishedGoodsPlasticIssueLine>
)

@Composable
fun IssueSalesOrdersDetailsPlasticScreen(
    navController: NavController,
    carNo: String
) {
    val viewModel: IssueDetailsPlasticViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    val accent = colors.orange

    LaunchedEffect(carNo) {
        viewModel.onEvent(IssueDetailsPlasticEvent.LoadOrderDetails(carNo))
    }

    ScannerEffect(onScan = viewModel::onBarcodeScanned)

    var showExitDialog by remember { mutableStateOf(false) }
    val onBackPressed = {
        if (state.addedItems.isNotEmpty()) {
            showExitDialog = true
        } else {
            navController.popBackStack()
            Unit
        }
    }
    androidx.activity.compose.BackHandler {
        onBackPressed()
    }

    if (showExitDialog) {
        net.gbs.gbswarehouse.ExitConfirmationDialog(
            accent = accent,
            onExit = {
                showExitDialog = false
                navController.popBackStack()
            },
            onContinueAdding = { showExitDialog = false },
            onClose = { showExitDialog = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                title = stringResource(R.string.issuing),
                subtitle = stringResource(R.string.finished_goods_plastic_issuing),
                accent = accent,
                onBack = onBackPressed
            )

            if (state.isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (state.error != null && state.order == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.error!!.text, color = colors.text)
                        Spacer(Modifier.height(10.dp))
                        OutlineBtn(stringResource(R.string.retry), accent) {
                            viewModel.onEvent(IssueDetailsPlasticEvent.LoadOrderDetails(carNo))
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 14.dp, end = 14.dp, top = 10.dp,
                        bottom = if (state.addedItems.isNotEmpty()) 90.dp else 20.dp
                    )
                ) {
                    // Header
                    item {
                        state.order?.let { order ->
                            Section(label = stringResource(R.string.order_data), accent = accent) {
                                val fields = listOf(
                                    Triple(stringResource(R.string.car_number), order.carNo ?: order.salesOrderNumber ?: "", null),
                                    Triple(stringResource(R.string.items_count), "${order.lines.size} " + stringResource(R.string.items), null),
                                    Triple(stringResource(R.string.customer), "${order.customerCode} - ${order.customerName}", null),
                                    Triple(stringResource(R.string.shipping_point), order.lines.firstOrNull()?.shippingPointCode ?: "", null),
                                )
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = colors.card),
                                    border = BorderStroke(1.dp, colors.border.copy(alpha = 0.5f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = stringResource(R.string.car_number),
                                                    color = colors.muted,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = order.carNo ?: order.salesOrderNumber ?: "",
                                                    color = accent,
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = accent.copy(alpha = 0.1f)
                                            ) {
                                                Text(
                                                    text = order.lines.firstOrNull()?.orderType ?: stringResource(R.string.sales_order),
                                                    color = accent,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }

                                        Spacer(Modifier.height(12.dp))
                                        for (i in fields.indices step 2) {
                                            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                val f1 = fields[i]
                                                val f2 = if (i + 1 < fields.size) fields[i + 1] else null
                                                ReceivingInfoCell(f1.first, f1.second, f1.third ?: colors.text, modifier = Modifier.weight(1f))
                                                if (f2 != null) {
                                                    ReceivingInfoCell(f2.first, f2.second, f2.third ?: colors.text, modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                        if (!order.factoryCarDescription.isNullOrBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            ReceivingInfoCell(stringResource(R.string.factory_car_description), order.factoryCarDescription ?: "", colors.text)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(10.dp))
                        WorkersGroupsSpinner(
                            accent= colors.orange,
                            hint = stringResource(R.string.select_workers_group),
                            items = state.workersGroups,
                            onItemSelected = { viewModel.onEvent(IssueDetailsPlasticEvent.OnWorkersGroupSelected(it)) },
                            searchText = state.workersGroupSearchText,
                            onSearchTextChanged = { viewModel.onEvent(IssueDetailsPlasticEvent.OnWorkersGroupSearchTextChanged(it)) }
                        )
                    }

                    // Material Selection Section
                    item {
                        Section(label = stringResource(R.string.item_data), accent = accent) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    MatCodeInput(
                                        value = state.materialCodeInput,
                                        onValueChange = {
                                            viewModel.onEvent(IssueDetailsPlasticEvent.OnMaterialCodeInputChanged(it))
                                        },
                                        colors = colors
                                    )
                                    if (state.error != null && state.selectedMaterial == null) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(state.error!!.text, color = colors.danger, fontSize = 10.sp)
                                    }
                                }
                                OutlineBtn(stringResource(R.string.select_material), accent) {
                                    viewModel.onEvent(IssueDetailsPlasticEvent.OnToggleMaterialDialog)
                                }
                            }

                            if (state.selectedMaterial != null) {
                                Spacer(Modifier.height(8.dp))
                                SelectedIssuePlasticMaterialCard(
                                    state = state,
                                    accent = accent,
                                    onBinInputChanged = { viewModel.onEvent(IssueDetailsPlasticEvent.OnBinInputChanged(it)) },
                                    onScanBin = { viewModel.onEvent(IssueDetailsPlasticEvent.OnScanBin(it)) },
                                    onClearBin = { viewModel.onEvent(IssueDetailsPlasticEvent.OnClearBin) },
                                    onStockSearchChanged = { viewModel.onEvent(IssueDetailsPlasticEvent.OnStockSearchTextChanged(it)) },
                                    onStockSelected = { viewModel.onEvent(IssueDetailsPlasticEvent.OnOnHandStockSelected(it)) },
                                    onBatchSelected = { viewModel.onEvent(IssueDetailsPlasticEvent.OnBatchSelected(it)) },
                                    onBatchQuantityChanged = { viewModel.onEvent(IssueDetailsPlasticEvent.OnBatchQuantityChanged(it)) },
                                    onAddBatchItem = { viewModel.onEvent(IssueDetailsPlasticEvent.OnAddBatchItem) },
                                    onDeleteBatchItem = { viewModel.onEvent(IssueDetailsPlasticEvent.OnDeleteBatchItem(it)) },
                                    onQtyChange = { viewModel.onEvent(IssueDetailsPlasticEvent.OnQuantityChanged(it)) },
                                    onAdd = { viewModel.onEvent(IssueDetailsPlasticEvent.OnAddLine) },
                                    onClear = { viewModel.onEvent(IssueDetailsPlasticEvent.OnClearMaterial) },
                                    qtyError = state.quantityError
                                )
                            }
                        }
                    }

                    // Added Items Section (Grouped by Material Code)
                    if (state.addedItems.isNotEmpty()) {
                        item {
                            val groupedItems = remember(state.addedItems) {
                                state.addedItems.groupBy { it.itemNumber }.map { (itemNo, lines) ->
                                    val first = lines.first()
                                    GroupedIssuePlasticLine(
                                        itemNumber = itemNo,
                                        materialCode = first.materialCode,
                                        materialDescription = first.materialDescription,
                                        totalQuantity = lines.sumOf { it.receivedQuantity },
                                        uom = first.uom,
                                        storageBinCode = first.storageBinCode,
                                        workerGroupName = first.workerGroupName,
                                        lines = lines
                                    )
                                }
                            }

                            Section(label = stringResource(R.string.added_items), accent = accent) {
                                groupedItems.forEach { group ->
                                    AddedIssuePlasticGroupItem(
                                        group = group,
                                        accent = accent,
                                        onDelete = { viewModel.onEvent(IssueDetailsPlasticEvent.OnDeleteItemLine(group.itemNumber)) },
                                        onEdit = { viewModel.onEvent(IssueDetailsPlasticEvent.OnEditItemLine(group.itemNumber)) }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Save Button
        if (state.addedItems.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.35f to colors.bg))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                FullBtn(
                    stringResource(R.string.save),
                    accent,
                    { viewModel.onEvent(IssueDetailsPlasticEvent.OnSave) },
                    saving = state.isSaving
                )
            }
        }

        // Dialogs
        if (state.savingSuccess) {
            SuccessDialog(
                accent = colors.succ,
                message = state.successMessage?.text ?: "",
                onClose = {
                    viewModel.onEvent(IssueDetailsPlasticEvent.OnDismissDialogs)
                }
            )
        }
        if (state.savingError != null) {
            ErrorDialog(colors.danger, state.savingError!!.text) {
                viewModel.onEvent(IssueDetailsPlasticEvent.OnDismissDialogs)
            }
        }
    }
    if (state.isSaving) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
                .clickable(enabled = false) { },
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = accent)
        }
    }
    if (state.showMaterialDialog) {
        BottomSheetDialog(
            title = stringResource(R.string.select_material),
            onClose = { viewModel.onEvent(IssueDetailsPlasticEvent.OnToggleMaterialDialog) }
        ) {
            SearchBox(
                state.materialSearchText,
                { viewModel.onEvent(IssueDetailsPlasticEvent.OnMaterialSearchTextChanged(it)) },
                stringResource(R.string.search_for_item),
                Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            )
            LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp)) {
                itemsIndexed(state.filteredMaterials) { _, m ->
                    FinishedGoodsPlasticItemDialogItem(
                        m, accent,
                        isAdded = state.addedItems.any { it.itemNumber == m.itemNo }
                    ) {
                        viewModel.onEvent(IssueDetailsPlasticEvent.OnMaterialSelected(m))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
fun SelectedIssuePlasticMaterialCard(
    state: IssueDetailsPlasticState,
    accent: Color,
    onBinInputChanged: (String) -> Unit,
    onScanBin: (String) -> Unit,
    onClearBin: () -> Unit,
    onStockSearchChanged: (String) -> Unit,
    onStockSelected: (MaterialOnHandStock) -> Unit,
    onBatchSelected: (MaterialOnHandStock) -> Unit,
    onBatchQuantityChanged: (String) -> Unit,
    onAddBatchItem: () -> Unit,
    onDeleteBatchItem: (Int) -> Unit,
    onQtyChange: (String) -> Unit,
    onAdd: () -> Unit,
    onClear: () -> Unit,
    qtyError: Message? = null
) {
    val colors = AppTheme.colors
    val item = state.selectedMaterial ?: return
    val dims = AppTheme.dims
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(accent.copy(0.06f))
            .border(1.dp, accent.copy(0.22f), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val matCode = item.materialCode
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(matCode ?: "", color = accent, fontSize = dims.fontSizeHeader, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(8.dp))
                if (!matCode.isNullOrEmpty()) {
                    MaterialImageButton(materialCode = matCode, accent = accent)
                }
            }
            Text("✕", color = colors.text, fontSize = dims.fontSizeBody,
                modifier = Modifier.clickable { onClear() }.padding(4.dp))
        }
        Text(item.materialDescription ?: "", color = colors.text, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ReceivingInfoCell(stringResource(R.string.required), formatQty(item.quantity ?: 0.0), accent, Modifier.weight(1f))
            ReceivingInfoCell(stringResource(R.string.remaining_quantity_), formatQty(state.remainingMaterialQty), accent, Modifier.weight(1f))
            ReceivingInfoCell(stringResource(R.string.unit), item.uom ?: "", accent, Modifier.weight(1f))
        }

        Spacer(Modifier.height(10.dp))
        Text(stringResource(R.string.issuing_location_data), color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        BinCodeInput(
            value = state.binInput,
            onValueChange = {
                onBinInputChanged(it)
                if (it.length >= 4) {
                    onScanBin(it)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        if (state.binCodeError != null) {
            Text(state.binCodeError!!.text, color = colors.danger, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
        }

        if (state.binData != null) {
            Spacer(Modifier.height(8.dp))
            IssuingSelectedBinCard(
                bin = state.binData,
                accent = accent,
                colors = colors,
                onClear = onClearBin
            )
        }

        if (state.binData != null) {
            if (state.isStockLoading) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator(color = accent)
                }
            } else if (state.stockOnHandList.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                if (state.hasBatches) {
                    Column(modifier = Modifier.padding(bottom = 10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(bottom = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp).height(12.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent)
                            )
                            Text(
                                stringResource(R.string.batch),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }

                        val availableBatches = state.stockOnHandList.filter { b ->
                            val used = state.addedBatchItems.filter { it.stock.batch == b.batch }.sumOf { it.quantity }
                            (b.availableQty ?: 0.0) - used > 0
                        }

                        BatchSearchableSpinner(
                            hint = stringResource(R.string.select_a_batch),
                            items = availableBatches,
                            itemLabel = { it.batchSpinnerLabel() },
                            onItemSelected = onBatchSelected,
                            searchText = state.stockSearch,
                            onSearchTextChanged = onStockSearchChanged,
                            isEnabled = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Field(
                                label = stringResource(R.string.issued_qty),
                                hint = "0",
                                value = state.batchQuantity,
                                onValueChange = onBatchQuantityChanged,
                                isNumber = true,
                                center = true,
                                withLabel = false,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .height(42.dp)
                                    .width(50.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(accent)
                                    .clickable { onAddBatchItem() },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        if (state.batchStockError != null) {
                            Text(state.batchStockError!!.text, color = colors.danger, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                        if (state.batchQuantityError != null) {
                            Text(state.batchQuantityError!!.text, color = colors.danger, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                        }

                        if (state.addedBatchItems.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.added_items) + " (${state.addedBatchItems.size}):",
                                color = colors.muted,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(Modifier.height(4.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                state.addedBatchItems.forEachIndexed { index, batchItem ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(colors.card)
                                            .border(1.dp, colors.border, RoundedCornerShape(6.dp))
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                batchItem.stock.batchSpinnerLabel(),
                                                color = accent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "${formatQty(batchItem.quantity)} ${batchItem.stock.uom ?: item.uom ?: ""}",
                                                color = colors.text,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { onDeleteBatchItem(index) }
                                                    .padding(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Delete,
                                                    contentDescription = stringResource(R.string.delete),
                                                    tint = colors.danger,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OnHandStockSection(
                        stockList = state.stockOnHandList,
                        selectedStock = state.selectedOnHandStock,
                        availableQty = state.availableStock,
                        isStockLoading = state.isStockLoading,
                        stockError = state.stockError,
                        stockSearchText = state.stockSearch,
                        onSearchTextChanged = onStockSearchChanged,
                        onStockSelected = onStockSelected,
                        accent = accent,
                        colors = colors
                    )

                    Spacer(Modifier.height(10.dp))
                    Field(stringResource(R.string.issued_qty), "0", state.quantity, onQtyChange, isNumber = true, center = true)
                    if (qtyError != null) {
                        Text(qtyError!!.text, color = colors.danger, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            } else if (state.stockError != null) {
                Spacer(Modifier.height(8.dp))
                Text(state.stockError!!.text, color = colors.danger, fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        FullBtn(stringResource(R.string.add), accent, onAdd)
    }
}

@Composable
fun AddedIssuePlasticGroupItem(
    group: GroupedIssuePlasticLine,
    accent: Color,
    onDelete: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = AppTheme.colors
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = colors.card),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(group.materialCode, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = accent.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = "#${group.itemNumber}",
                                color = accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (group.materialDescription.isNotEmpty()) {
                        Text(group.materialDescription, color = colors.text, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Text("${formatQty(group.totalQuantity)} ${group.uom}", color = colors.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (!group.storageBinCode.isNullOrEmpty()) {
                        Chip(stringResource(R.string.bin) + ": " + group.storageBinCode)
                    }
                    if (group.workerGroupName != null) {
                        Chip(stringResource(R.string.workers_group) + ": " + group.workerGroupName)
                    }
                    group.lines.forEach { line ->
                        if (!line.batch.isNullOrEmpty()) {
                            Chip("${line.batch}: ${formatQty(line.receivedQuantity)}")
                        } else if (!line.valuationType.isNullOrEmpty()) {
                            Chip("${line.valuationType}: ${formatQty(line.receivedQuantity)}")
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = stringResource(R.string.edit), tint = colors.text)
                    }
                    IconButton(onClick = onDelete) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = stringResource(R.string.delete), tint = colors.danger)
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String) {
    Surface(shape = RoundedCornerShape(50), color = AppTheme.colors.orange.copy(.10f)) {
        Text(text = text, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            fontSize = 10.sp, color = AppTheme.colors.orange, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun FinishedGoodsPlasticItemDialogItem(item: FinishedGoodsPlasticItem, accent: Color, isAdded: Boolean = false, onClick: () -> Unit) {
    val colors = AppTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(if (isAdded) colors.succ.copy(alpha = 0.10f) else colors.card)
            .border(1.dp, if (isAdded) colors.succ else colors.border, RoundedCornerShape(10.dp))
            .clickable { onClick() }.padding(11.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (isAdded) Text("✓", color = colors.succ, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(item.materialCode ?: "", color = if (isAdded) colors.succ else accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!item.itemNo.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = accent.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = "#${item.itemNo}",
                            color = accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Text("#${item.salesOrder ?: ""}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(item.materialDescription ?: "", color = colors.text, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text("${stringResource(R.string.remaining_quantity_)}: ${formatQty(item.remainingQuantity ?: 0.0)}", color = colors.muted, fontSize = 10.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> BatchSearchableSpinner(
    hint: String,
    items: List<T>,
    itemLabel: (T) -> String,
    onItemSelected: (T) -> Unit,
    modifier: Modifier = Modifier,
    searchText: String = "",
    onSearchTextChanged: (String) -> Unit = {},
    isEnabled: Boolean = true,
) {
    val colors = AppTheme.colors
    var expanded by remember { mutableStateOf(false) }
    var isKeyboardEnabled by remember { mutableStateOf(false) }
    var isFocused by remember { mutableStateOf(false) }

    val readOnly = isFocused && !isKeyboardEnabled
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(isFocused, isKeyboardEnabled) {
        if (isFocused && !isKeyboardEnabled) {
            keyboardController?.hide()
        }
    }

    val filteredItems = remember(searchText, items) {
        when {
            searchText.isBlank() -> items
            items.any { itemLabel(it).equals(searchText, ignoreCase = true) } -> items
            else -> items.filter { itemLabel(it).contains(searchText, ignoreCase = true) }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { 
                expanded = it
                if (!it) {
                    keyboardController?.hide()
                }
            }
        ) {
            OutlinedTextField(
                value = searchText,
                onValueChange = {
                    if (!readOnly && isEnabled) {
                        onSearchTextChanged(it)
                        if (!expanded) expanded = true
                    }
                },
                readOnly = readOnly,
                enabled = isEnabled,
                placeholder = { Text(text = hint, color = colors.text.copy(alpha = 0.5f), fontSize = 13.sp) },
                trailingIcon = {
                    IconButton(
                        onClick = {
                            if (isEnabled) {
                                expanded = !expanded
                                keyboardController?.hide()
                            }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = colors.text,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(fontSize = 13.sp, color = colors.text),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.dark,
                    unfocusedContainerColor = colors.dark,
                    focusedBorderColor = colors.border2,
                    unfocusedBorderColor = colors.border2,
                    cursorColor = colors.text,
                    disabledContainerColor = colors.dark.copy(alpha = 0.5f),
                    disabledBorderColor = colors.dim
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
                    .height(52.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        isFocused = it.isFocused
                        if (!it.isFocused) {
                            isKeyboardEnabled = false
                            keyboardController?.hide()
                        }
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (isEnabled) {
                            isKeyboardEnabled = true
                            expanded = true
                        }
                    }
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(colors.card)
            ) {
                if (filteredItems.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.no_items_found), color = colors.muted, fontSize = 11.sp) },
                        onClick = { expanded = false }
                    )
                } else {
                    filteredItems.forEach { item ->
                        DropdownMenuItem(
                            text = { Text(itemLabel(item), color = colors.text, fontSize = 11.sp) },
                            onClick = {
                                onItemSelected(item)
                                expanded = false
                                keyboardController?.hide()
                            }
                        )
                    }
                }
            }
        }
    }
}
