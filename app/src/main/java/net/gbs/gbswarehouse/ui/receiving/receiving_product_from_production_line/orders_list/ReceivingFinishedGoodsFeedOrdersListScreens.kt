package net.gbs.gbswarehouse.ui.receiving.receiving_product_from_production_line.orders_list

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import net.gbs.gbswarehouse.BottomSheetDialog
import net.gbs.gbswarehouse.DatePickerField
import net.gbs.gbswarehouse.OutlineBtn
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.Screens
import net.gbs.gbswarehouse.TopBar
import net.gbs.gbswarehouse.domain.model.FinishedGoodsFeedProductionOrder
import net.gbs.gbswarehouse.domain.model.FinishedGoodsFeedProductionOrderItem
import net.gbs.gbswarehouse.ui.receiving.receiving_spare_parts_from_vendor.orders_list.SearchBox
import net.gbs.gbswarehouse.ui.theme.AppTheme

@Composable
fun ReceivingFinishedGoodFromProductionListScreen(
    navController: NavController,
) {
    val viewModel: ReceivingFinishedGoodsFeedListViewModel = hiltViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = AppTheme.colors
    val accent = colors.green

    LaunchedEffect(Unit) {
        viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.InitScreen)
    }

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        TopBar(
            title = stringResource(R.string.receiving),
            subtitle = stringResource(R.string.finished_good_from_production_feed),
            accent = accent,
            onBack = { navController.popBackStack() }
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SearchBox(
                value = state.searchText,
                onValueChange = { viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnSearchTextChanged(it)) },
                onSearchButtonClicked = { },
                placeholder = stringResource(R.string.search_by_number),
                modifier = Modifier.weight(1f)
            )

            val hasActiveFilter = !state.startDate.isNullOrBlank() || !state.endDate.isNullOrBlank()
            IconButton(
                onClick = { viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnToggleFilterDialog) },
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, if (hasActiveFilter) accent else colors.border, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Default.FilterList,
                    contentDescription = stringResource(R.string.filter),
                    tint = if (hasActiveFilter) accent else colors.muted,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = { viewModel.syncData() },
                enabled = !viewModel.isSyncing,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(1.dp, colors.border, CircleShape)
            ) {
                if (viewModel.isSyncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Sync",
                        tint = accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${state.orderFilteredList.size} ${stringResource(R.string.items)}", color = colors.muted, fontSize = 11.sp)
            Text(stringResource(R.string.production_orders), color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        }

        when (val status = state.loadingStatus) {
            is LoadingFinishedGoodsFeedOrdersListStatus.LOADING -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            }
            is LoadingFinishedGoodsFeedOrdersListStatus.ERROR -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(status.statusMessage, color = colors.text, modifier = Modifier.padding(horizontal = 20.dp))
                        Spacer(Modifier.height(10.dp))
                        OutlineBtn(stringResource(R.string.retry), accent) {
                            viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.InitScreen)
                        }
                    }
                }
            }
            is LoadingFinishedGoodsFeedOrdersListStatus.SUCCESS, LoadingFinishedGoodsFeedOrdersListStatus.IDLE -> {
                val list = state.orderFilteredList
                if (list.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("📂", fontSize = 36.sp)
                            Spacer(Modifier.height(10.dp))
                            Text(stringResource(R.string.no_results), color = colors.muted, fontSize = 13.sp)
                            Spacer(Modifier.height(10.dp))
                            OutlineBtn(stringResource(R.string.reload), accent) {
                                viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.InitScreen)
                            }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 20.dp)) {
                        itemsIndexed(list) { index, ord ->
                            FinishedGoodsFeedProductionOrderCard(order = ord, accent = accent,
                                onClick = {
                                    navController.navigate(Screens.ReceivingFinishedGoodFromProductionDetailsScreen.createRoute(ord.orderNumber))
                                }, onItemsNumberButtonClicked = {

                                }, isItemsShowed = true)
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        }
    }

    if (state.showFilterDialog) {
        BottomSheetDialog(
            title = stringResource(R.string.filter),
            onClose = { viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnToggleFilterDialog) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(stringResource(R.string.start_date), color = colors.muted, fontSize = 12.sp)
                DatePickerField(
                    value = state.startDate,
                    onDateSelected = { viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnStartDateSelected(it)) },
                    label = stringResource(R.string.select_start_date),
                    hint = stringResource(R.string.select_start_date)
                )

                Spacer(Modifier.height(4.dp))

                Text(stringResource(R.string.end_date), color = colors.muted, fontSize = 12.sp)
                DatePickerField(
                    value = state.endDate,
                    onDateSelected = { viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnEndDateSelected(it)) },
                    label = stringResource(R.string.select_end_date),
                    hint = stringResource(R.string.select_end_date)
                )

                Spacer(Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlineBtn(
                        label = stringResource(R.string.clear),
                        color = colors.danger,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnClearFilter)
                    }

                    OutlineBtn(
                        label = stringResource(R.string.cancel),
                        color = accent,
                        modifier = Modifier.weight(1f)
                    ) {
                        viewModel.onEvent(ReceivingFinishedGoodsFeedOrdersListEvent.OnToggleFilterDialog)
                    }
                }
            }
        }
    }
}

@Composable
fun FinishedGoodsFeedProductionOrderCard(
    order: FinishedGoodsFeedProductionOrder,
    accent: Color,
    onClick: () -> Unit,
    onItemsNumberButtonClicked: () -> Unit,
    isItemsShowed: Boolean = false
) {
    var hovered by remember { mutableStateOf(false) }
    val colors = AppTheme.colors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick(); hovered = false },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (hovered) colors.card2 else colors.card
        ),
        border = BorderStroke(1.dp, if (hovered) colors.border2 else colors.border)
    ) {
        Column(modifier = Modifier.padding(14.dp).fillMaxWidth(), horizontalAlignment = Alignment.Start) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "#${order.orderNumber}",
                    color = accent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Start
                )

                Text(
                    "${order.orderDescription}",
                    color = accent,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(6.dp))
            // User said no vendor name
//            if (isItemsShowed){
                order.productionOrderItems.forEachIndexed { index, material ->
                    FinishedGoodsFeedItemInfoCard(material, index == order.productionOrderItems.lastIndex)
                }
//            }
//            if(!isItemsShowed){
//                OutlineBtn(
//                    "${order.productionOrderItems.size} ${stringResource(R.string.items)}",
//                    accent
//                ) {
//                    onItemsNumberButtonClicked()
//                }
//            }
        }
    }
}

@Composable
fun FinishedGoodsFeedItemInfoCard(
    itemInfo: FinishedGoodsFeedProductionOrderItem,
    last: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween

    ) {
        Text(
            text = itemInfo.materialCode ?: "",
            color = AppTheme.colors.text,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = itemInfo.materialDescription ?: "",
            modifier = Modifier.weight(1f),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            fontSize = 10.sp,
            color = AppTheme.colors.text
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.remaining_quantity_)+" ${itemInfo.remainingQuantity} ${itemInfo.uom ?: ""}",
            color = AppTheme.colors.muted,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
    if (!last) {
        Spacer(Modifier.height(1.dp))
    }
}
