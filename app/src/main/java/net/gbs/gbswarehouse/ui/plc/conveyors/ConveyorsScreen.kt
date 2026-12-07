package net.gbs.gbswarehouse.ui.plc.conveyors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import net.gbs.gbswarehouse.BottomSheetDialog
import net.gbs.gbswarehouse.DANGER
import net.gbs.gbswarehouse.ErrorCard
import net.gbs.gbswarehouse.ErrorDialog
import net.gbs.gbswarehouse.Field
import net.gbs.gbswarehouse.FullBtn
import net.gbs.gbswarehouse.GRAY
import net.gbs.gbswarehouse.GREEN
import net.gbs.gbswarehouse.InfoCell
import net.gbs.gbswarehouse.MarginVertical
import net.gbs.gbswarehouse.ORANGE
import net.gbs.gbswarehouse.OutlineBtn
import net.gbs.gbswarehouse.Pill
import net.gbs.gbswarehouse.R
import net.gbs.gbswarehouse.Screens
import net.gbs.gbswarehouse.TopBar
import net.gbs.gbswarehouse.domain.model.Conveyor
import net.gbs.gbswarehouse.domain.model.ConveyorSettings
import net.gbs.gbswarehouse.domain.model.ConveyorStatus
import net.gbs.gbswarehouse.domain.model.DamageReason
import net.gbs.gbswarehouse.domain.model.StreamStatus
import net.gbs.gbswarehouse.ui.plc.PLC_ACCENT
import net.gbs.gbswarehouse.ui.plc.color
import net.gbs.gbswarehouse.ui.plc.label
import net.gbs.gbswarehouse.ui.theme.AppTheme

data class ConveyorButtonVisibility(
    val showStart: Boolean = false,
    val showPause: Boolean = false,
    val showResume: Boolean = false,
    val showStop: Boolean = false,
    val showResetFault: Boolean = false,
    val showManualFwd: Boolean = false,
    val showManualRev: Boolean = false,
    val showManualStop: Boolean = false,
    val showSettings: Boolean = false,
    val showReplacement: Boolean = false,
    val showSkipReplacement: Boolean = false
)

fun getConveyorButtonVisibility(conveyor: Conveyor): ConveyorButtonVisibility {
    val status = if (!conveyor.online) ConveyorStatus.OFFLINE else conveyor.status
    val holds = conveyor.holdsConveyor
    val awaitingReplacement = conveyor.awaitingReplacement

    return when (status) {
        ConveyorStatus.OFFLINE -> ConveyorButtonVisibility(showSettings = true)
        ConveyorStatus.IDLE -> ConveyorButtonVisibility(
            showStart = !holds,
            showManualFwd = true,
            showManualRev = true,
            showSettings = true,
            showReplacement = awaitingReplacement,
            showSkipReplacement = awaitingReplacement
        )
        ConveyorStatus.RUNNING -> ConveyorButtonVisibility(
            showPause = true,
            showStop = true,
            showSettings = true
        )
        ConveyorStatus.PAUSED -> ConveyorButtonVisibility(
            showResume = true,
            showStop = true,
            showManualFwd = true,
            showManualRev = true,
            showSettings = true
        )
        ConveyorStatus.STOPPING -> ConveyorButtonVisibility(
            showStop = true,
            showSettings = true
        )
        ConveyorStatus.COMPLETED -> ConveyorButtonVisibility(
            showStart = !holds,
            showManualFwd = true,
            showManualRev = true,
            showSettings = true,
            showReplacement = awaitingReplacement,
            showSkipReplacement = awaitingReplacement
        )
        ConveyorStatus.FAULT, ConveyorStatus.ERROR -> ConveyorButtonVisibility(
            showResetFault = true,
            showSettings = true
        )
        ConveyorStatus.MANUAL -> ConveyorButtonVisibility(
            showStop = true,
            showManualStop = true,
            showSettings = true
        )
        ConveyorStatus.MANUAL_REVERSE, ConveyorStatus.REVERSE -> ConveyorButtonVisibility(
            showStop = true,
            showManualStop = true,
            showManualRev = false,
            showSettings = true
        )
        ConveyorStatus.JOG_FORWARD -> ConveyorButtonVisibility(
            showStop = true,
            showManualStop = true,
            showSettings = true
        )
        ConveyorStatus.JOG_REVERSE -> ConveyorButtonVisibility(
            showStop = true,
            showManualStop = true,
            showManualRev = false,
            showSettings = true
        )
    }
}

@Composable
fun ConveyorsScreen(
    navController: NavController,
    viewModel: ConveyorsViewModel = hiltViewModel()
) {
    val conveyors by viewModel.conveyors.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val streamStatus by viewModel.streamStatus.collectAsState()
    val colors = AppTheme.colors

    var confirmDamagedRunId by remember { mutableStateOf<String?>(null) }
    var confirmDamagedInitialQty by remember { mutableStateOf(0) }
    var damageReasons by remember { mutableStateOf<List<DamageReason>>(emptyList()) }
    var isConfirming by remember { mutableStateOf(false) }
    var selectedConveyorForDetails by remember { mutableStateOf<Conveyor?>(null) }
    var settingsConveyor by remember { mutableStateOf<Conveyor?>(null) }
    var skipReplacementRunId by remember { mutableStateOf<String?>(null) }

    val handledCompletedRunIds = remember { mutableSetOf<String>() }

    LaunchedEffect(conveyors) {
        for (conveyor in conveyors) {
            val effectiveStatus = if (!conveyor.online) ConveyorStatus.OFFLINE else conveyor.status
            val runId = conveyor.runId ?: conveyor.currentOperation?.operationId
            val needsConfirmation = conveyor.awaitingDamageConfirmation
            if ((effectiveStatus == ConveyorStatus.COMPLETED || needsConfirmation) && !runId.isNullOrEmpty()) {
                if (!handledCompletedRunIds.contains(runId)) {
                    handledCompletedRunIds.add(runId)
                    confirmDamagedRunId = runId
                    confirmDamagedInitialQty = conveyor.damagedQty
                    viewModel.getDamageReasons { reasons ->
                        damageReasons = reasons
                    }
                    break
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = stringResource(R.string.plc_conveyors),
                subtitle = stringResource(R.string.plc_loading),
                accent = PLC_ACCENT,
                onBack = { navController.popBackStack() },
                navController = navController
            )
        },
        containerColor = colors.bg
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (isLoading && conveyors.isEmpty()) {
                CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = PLC_ACCENT
                )
            } else if (errorMessage != null && conveyors.isEmpty()) {
                ErrorCard(
                    label = stringResource(R.string.error),
                    message = errorMessage!!.text,
                    accent = DANGER
                )
            } else if (conveyors.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StreamStatusBar(status = streamStatus)
                    FullBtn(
                        label = stringResource(R.string.plc_loading_orders),
                        color = PLC_ACCENT,
                        onClick = { navController.navigate(Screens.LoadingOrders.createRoute()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.no_conveyors_found), color = colors.muted)
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    StreamStatusBar(status = streamStatus)
                    FullBtn(
                        label = stringResource(R.string.plc_loading_orders),
                        color = PLC_ACCENT,
                        onClick = { navController.navigate(Screens.LoadingOrders.createRoute()) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    MarginVertical(4.dp)
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(conveyors) { conveyor ->
                            ConveyorListItem(
                                conveyor = conveyor,
                                onClick = {
                                    selectedConveyorForDetails = conveyor
                                }
                            )
                            MarginVertical(8.dp)
                        }
                    }
                }
            }
        }
    }

    if (selectedConveyorForDetails != null) {
        val currentConveyorId = selectedConveyorForDetails!!.conveyorId
        val conveyor = conveyors.firstOrNull { it.conveyorId.equals(currentConveyorId, ignoreCase = true) } ?: selectedConveyorForDetails!!
        BottomSheetDialog(
            title = conveyor.name,
            onClose = { selectedConveyorForDetails = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                ConveyorDetailsContent(
                    conveyor = conveyor,
                    canStart = viewModel.canStart && !conveyor.holdsConveyor,
                    canPause = viewModel.canPause,
                    canResume = viewModel.canResume,
                    canStop = viewModel.canStop,
                    canManualControl = viewModel.canManualControl,
                    canResetFault = viewModel.canResetFault,
                    canUpdateSettings = viewModel.canUpdateSettings,
                    canDamagedBags = viewModel.canDamagedBags,
                    canConfirmDamagedBags = viewModel.canConfirmDamagedBags,
                    canSkipDamagedReturn = viewModel.canSkipDamagedReturn,
                    onStartClick = {
                        selectedConveyorForDetails = null
                        navController.navigate(Screens.LoadingOrders.createRoute())
                    },
                    onManualStart = { viewModel.manualStart(conveyor) },
                    onManualReverse = { viewModel.manualReverse(conveyor) },
                    onManualStop = { viewModel.manualStop(conveyor) },
                    onStop = { viewModel.stopConveyor(conveyor) },
                    onPause = { viewModel.pauseConveyor(conveyor) },
                    onResume = { viewModel.resumeConveyor(conveyor) },
                    onReverse = { viewModel.reverseConveyor(conveyor) },
                    onStopReverse = { viewModel.stopReverse(conveyor) },
                    onResetFault = { viewModel.resetFault(conveyor) },
                    onIncrementDamaged = { viewModel.incrementDamaged(conveyor) },
                    onDecrementDamaged = { viewModel.decrementDamaged(conveyor) },
                    onConfirmDamaged = { runId: String ->
                        confirmDamagedRunId = runId
                        confirmDamagedInitialQty = conveyor.damagedQty
                        viewModel.getDamageReasons { reasons ->
                            damageReasons = reasons
                        }
                    },
                    onOpenSettings = {
                        settingsConveyor = conveyor
                    },
                    onStartReplacement = { runId ->
                        viewModel.startReplacement(runId) {
                            selectedConveyorForDetails = null
                        }
                    },
                    onSkipReplacement = { runId ->
                        skipReplacementRunId = runId
                    }
                )
                MarginVertical(16.dp)
            }
        }
    }

    if (settingsConveyor != null) {
        ConveyorSettingsDialog(
            conveyorId = settingsConveyor!!.conveyorId,
            conveyorName = settingsConveyor!!.name,
            viewModel = viewModel,
            onDismiss = { settingsConveyor = null }
        )
    }

    if (confirmDamagedRunId != null) {
        ConfirmDamagedBagsDialog(
            runId = confirmDamagedRunId!!,
            initialDamagedQty = confirmDamagedInitialQty,
            reasons = damageReasons,
            isSaving = isConfirming,
            onDismiss = { confirmDamagedRunId = null },
            onConfirm = { runId, damagedQty, reason, note ->
                isConfirming = true
                viewModel.confirmDamagedBags(runId, damagedQty, reason, note) {
                    isConfirming = false
                    confirmDamagedRunId = null
                }
            }
        )
    }

    if (skipReplacementRunId != null) {
        AlertDialog(
            onDismissRequest = { skipReplacementRunId = null },
            title = { Text(stringResource(R.string.confirm)) },
            text = { Text(stringResource(R.string.confirm_skip_replacements)) },
            confirmButton = {
                TextButton(onClick = {
                    val runId = skipReplacementRunId!!
                    skipReplacementRunId = null
                    viewModel.skipReplacement(runId) {
                        selectedConveyorForDetails = null
                    }
                }) {
                    Text(stringResource(R.string.yes), color = DANGER)
                }
            },
            dismissButton = {
                TextButton(onClick = { skipReplacementRunId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (errorMessage != null && conveyors.isNotEmpty()) {
        ErrorDialog(
            accent = DANGER,
            message = errorMessage!!.text,
            onClose = viewModel::clearError
        )
    }
}

@Composable
private fun ConveyorSettingsDialog(
    conveyorId: String,
    conveyorName: String,
    viewModel: ConveyorsViewModel,
    onDismiss: () -> Unit
) {
    var beltSpeedCmText by remember { mutableStateOf("") }
    var stopDelayText by remember { mutableStateOf("") }
    var minGapCmText by remember { mutableStateOf("") }
    var sensorOffFilterText by remember { mutableStateOf("") }
    var mergeWindowText by remember { mutableStateOf("") }
    var noiseMaxText by remember { mutableStateOf("") }
    var jogMaxRunText by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(conveyorId) {
        viewModel.getConveyorSettings(conveyorId) { settings ->
            beltSpeedCmText = (settings.beltSpeedMmPerSec / 10.0).toString()
            stopDelayText = settings.stopDelaySec.toString()
            minGapCmText = ((settings.minGapMm + 9) / 10).toString()
            sensorOffFilterText = (settings.sensorOffFilterMs ?: 20).toString()
            mergeWindowText = (settings.mergeWindowMs ?: 0).toString()
            noiseMaxText = (settings.noiseMaxMs ?: 0).toString()
            jogMaxRunText = (settings.jogMaxRunSec ?: 60).toString()
        }
    }

    BottomSheetDialog(
        title = stringResource(R.string.conveyor_settings_title, conveyorName),
        onClose = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.belt_speed_cm_s), hint = "0.0", value = beltSpeedCmText, onValueChange = { beltSpeedCmText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.stop_delay_sec), hint = "0", value = stopDelayText, onValueChange = { stopDelayText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.min_gap_cm), hint = "0", value = minGapCmText, onValueChange = { minGapCmText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.sensor_off_filter_ms), hint = "20", value = sensorOffFilterText, onValueChange = { sensorOffFilterText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.merge_window_ms), hint = "0", value = mergeWindowText, onValueChange = { mergeWindowText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.noise_max_ms), hint = "0", value = noiseMaxText, onValueChange = { noiseMaxText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(8.dp)
            Field(label = stringResource(R.string.jog_max_run_sec), hint = "60", value = jogMaxRunText, onValueChange = { jogMaxRunText = it }, isNumber = true, modifier = Modifier.fillMaxWidth())
            MarginVertical(16.dp)

            FullBtn(
                label = stringResource(R.string.save),
                color = PLC_ACCENT,
                saving = isSaving,
                onClick = {
                    val beltSpeed = (beltSpeedCmText.toDoubleOrNull() ?: 0.0) * 10.0
                    val stopDelay = stopDelayText.toIntOrNull() ?: 0
                    val minGap = (minGapCmText.toIntOrNull() ?: 0) * 10
                    val sensorOff = sensorOffFilterText.toIntOrNull()
                    val mergeWin = mergeWindowText.toIntOrNull()
                    val noiseMax = noiseMaxText.toIntOrNull()
                    val jogMax = jogMaxRunText.toIntOrNull()

                    val settings = ConveyorSettings(
                        beltSpeedMmPerSec = beltSpeed.toInt(),
                        stopDelaySec = stopDelay,
                        minGapMm = minGap,
                        sensorOffFilterMs = sensorOff,
                        mergeWindowMs = mergeWin,
                        noiseMaxMs = noiseMax,
                        jogMaxRunSec = jogMax
                    )
                    isSaving = true
                    viewModel.updateConveyorSettings(conveyorId, settings) {
                        isSaving = false
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            MarginVertical(16.dp)
        }
    }
}

@Composable
private fun StreamStatusBar(status: StreamStatus) {
    val (labelRes, color) = when (status) {
        StreamStatus.LIVE -> R.string.plc_live to GREEN
        StreamStatus.CONNECTING -> R.string.plc_reconnecting to ORANGE
        StreamStatus.OFFLINE -> R.string.plc_stream_offline to DANGER
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = stringResource(labelRes),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ConveyorListItem(
    conveyor: Conveyor,
    onClick: () -> Unit
) {
    val colors = AppTheme.colors
    val effectiveStatus = if (!conveyor.online) ConveyorStatus.OFFLINE else conveyor.status
    val statusColor = effectiveStatus.color()
    val operation = conveyor.currentOperation
    val orderNumber = operation?.orderNumber ?: conveyor.salesOrder
    val materialCode = operation?.materialCode ?: conveyor.materialCode
    val isOrderRunning = effectiveStatus == ConveyorStatus.RUNNING || operation != null || !orderNumber.isNullOrEmpty()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.card)
            .border(1.dp, statusColor.copy(0.2f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(statusColor.copy(0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("\u2699", color = statusColor, fontSize = 17.sp)
                }
                Column {
                    Text(
                        text = conveyor.name,
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = effectiveStatus.label(),
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Pill(label = effectiveStatus.label(), color = statusColor)
        }

        if (isOrderRunning && !orderNumber.isNullOrEmpty()) {
            MarginVertical(12.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InfoCell(
                    label = stringResource(R.string.sales_order),
                    value = orderNumber,
                    modifier = Modifier.weight(1f)
                )
                InfoCell(
                    label = stringResource(R.string.material_code),
                    value = materialCode ?: "-",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ConveyorDetailsContent(
    conveyor: Conveyor,
    canStart: Boolean,
    canPause: Boolean,
    canResume: Boolean,
    canStop: Boolean,
    canManualControl: Boolean,
    canResetFault: Boolean,
    canUpdateSettings: Boolean,
    canDamagedBags: Boolean,
    canConfirmDamagedBags: Boolean,
    canSkipDamagedReturn: Boolean,
    onStartClick: () -> Unit,
    onManualStart: () -> Unit,
    onManualReverse: () -> Unit,
    onManualStop: () -> Unit,
    onStop: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReverse: () -> Unit,
    onStopReverse: () -> Unit = {},
    onResetFault: () -> Unit,
    onIncrementDamaged: () -> Unit,
    onDecrementDamaged: () -> Unit,
    onConfirmDamaged: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onStartReplacement: (String) -> Unit,
    onSkipReplacement: (String) -> Unit
) {
    val colors = AppTheme.colors
    val effectiveStatus = if (!conveyor.online) ConveyorStatus.OFFLINE else conveyor.status
    val statusColor = effectiveStatus.color()
    val operation = conveyor.currentOperation
    val runId = conveyor.runId ?: operation?.operationId
    val hasOrder = !runId.isNullOrEmpty() || operation != null
    val faultMessage = listOfNotNull(conveyor.faultName, conveyor.faultText)
        .filter { it.isNotBlank() }
        .joinToString(" — ")
        .ifBlank {
            if (conveyor.faultCode != 0) "E${conveyor.faultCode}"
            else stringResource(R.string.conveyor_error)
        }

    val visibility = getConveyorButtonVisibility(conveyor)

    Column(
        modifier = Modifier
            .fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(statusColor.copy(0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("\u2699", color = statusColor, fontSize = 17.sp)
                }
                Column {
                    Text(
                        text = conveyor.name,
                        color = colors.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = effectiveStatus.label(),
                        color = statusColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canUpdateSettings && visibility.showSettings) {
                    OutlineBtn(
                        label = stringResource(R.string.settings),
                        color = colors.muted,
                        onClick = onOpenSettings
                    )
                }
                Pill(label = effectiveStatus.label(), color = statusColor)
            }
        }

        MarginVertical(10.dp)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IndicatorChip(
                label = stringResource(R.string.plc_motor),
                active = conveyor.motorRunning,
                activeColor = GREEN,
                modifier = Modifier.weight(1f)
            )
            IndicatorChip(
                label = stringResource(R.string.plc_sensor),
                active = conveyor.sensorBlocked,
                activeColor = DANGER,
                modifier = Modifier.weight(1f)
            )
            IndicatorChip(
                label = stringResource(R.string.plc_remote),
                active = conveyor.remoteEnabled,
                activeColor = GREEN,
                modifier = Modifier.weight(1f)
            )
            IndicatorChip(
                label = stringResource(R.string.plc_online),
                active = conveyor.online,
                activeColor = GREEN,
                inactiveColor = DANGER,
                modifier = Modifier.weight(1f)
            )
        }

        if (conveyor.hasFault || effectiveStatus == ConveyorStatus.FAULT || effectiveStatus == ConveyorStatus.ERROR) {
            MarginVertical(10.dp)
            Text(
                text = faultMessage,
                color = DANGER,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (conveyor.awaitingDamageConfirmation) {
            MarginVertical(10.dp)
            Text(
                text = stringResource(R.string.damaged_bags_confirmation_required),
                color = DANGER,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        if (conveyor.awaitingReplacement) {
            val awaitingReplText = stringResource(R.string.awaiting_replacement_qty, conveyor.returnedQty)
            MarginVertical(10.dp)
            Text(
                text = awaitingReplText,
                color = ORANGE,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }

        MarginVertical(12.dp)

        if (operation != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                InfoCell(
                    label = stringResource(R.string.sales_order),
                    value = operation.orderNumber,
                    modifier = Modifier.weight(1f)
                )
                InfoCell(
                    label = stringResource(R.string.material_code),
                    value = operation.materialCode ?: "-",
                    modifier = Modifier.weight(1f)
                )
            }
            MarginVertical(10.dp)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text("${operation.loadedQuantity} / ${operation.requiredQuantity}", color = colors.text)
            }
            MarginVertical(5.dp)
            LinearProgress(
                progress = operation.progress,
                color = statusColor
            )
            MarginVertical(12.dp)
        }

        if (canDamagedBags && hasOrder && (effectiveStatus == ConveyorStatus.RUNNING || effectiveStatus == ConveyorStatus.PAUSED)) {
            var damagedCount by remember(conveyor.conveyorId, conveyor.damagedQty) {
                mutableStateOf(conveyor.damagedQty)
            }
            val loadedQty = operation?.loadedQuantity ?: conveyor.loadedQty
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                OutlineBtn(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.remove_bag),
                    color = DANGER,
                    enabled = damagedCount > 0,
                    onClick = {
                        if (damagedCount > 0) {
                            damagedCount--
                            onDecrementDamaged()
                        }
                    }
                )

                Field(
                    label = "",
                    hint = "0",
                    value = damagedCount.toString(),
                    onValueChange = { input ->
                        val parsed = input.filter { it.isDigit() }.toIntOrNull() ?: 0
                        damagedCount = parsed
                    },
                    isNumber = true,
                    center = true,
                    withLabel = false,
                    modifier = Modifier.weight(1f)
                )

                OutlineBtn(
                    modifier = Modifier.weight(1f),
                    label = stringResource(R.string.add_bag),
                    color = GREEN,
                    enabled = loadedQty > 0,
                    onClick = {
                        if (loadedQty > 0) {
                            damagedCount++
                            onIncrementDamaged()
                        }
                    }
                )
            }
            MarginVertical(8.dp)
        }

        val controlButtons = mutableListOf<@Composable (Modifier) -> Unit>()

        if (visibility.showStart && canStart) {
            controlButtons.add { modifier ->
                if (conveyor.awaitingDamageConfirmation || (effectiveStatus == ConveyorStatus.COMPLETED && !runId.isNullOrEmpty())) {
                    if (canConfirmDamagedBags) {
                        OutlineBtn(
                            modifier = modifier,
                            label = stringResource(R.string.confirm_damaged_bags),
                            color = DANGER,
                            onClick = { onConfirmDamaged(runId ?: conveyor.conveyorId) }
                        )
                    }
                } else {
                    OutlineBtn(
                        modifier = modifier,
                        label = stringResource(R.string.start),
                        color = PLC_ACCENT,
                        onClick = onStartClick
                    )
                }
            }
        }

        if (visibility.showReplacement && canStart && !runId.isNullOrEmpty()) {
            val loadReplText = stringResource(R.string.load_replacements_qty, conveyor.returnedQty)
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = loadReplText,
                    color = GREEN,
                    onClick = { onStartReplacement(runId) }
                )
            }
        }

        if (visibility.showSkipReplacement && canSkipDamagedReturn && !runId.isNullOrEmpty()) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.skip_replacements),
                    color = DANGER,
                    onClick = { onSkipReplacement(runId) }
                )
            }
        }

        if (visibility.showPause && canPause) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.pause),
                    color = ORANGE,
                    onClick = onPause
                )
            }
        }

        if (visibility.showResume && canResume) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.resume),
                    color = GREEN,
                    onClick = onResume
                )
            }
        }

        if (visibility.showStop && canStop) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.stop),
                    color = DANGER,
                    onClick = onStop
                )
            }
        }

        if (visibility.showResetFault && canResetFault) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.reset_fault),
                    color = DANGER,
                    onClick = onResetFault
                )
            }
        }

        if (visibility.showManualFwd && canManualControl) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.manual_start),
                    color = PLC_ACCENT,
                    onClick = onManualStart
                )
            }
        }

        if (visibility.showManualRev && canManualControl) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.reverse_start),
                    color = ORANGE,
                    onClick = if (effectiveStatus == ConveyorStatus.PAUSED) onReverse else onManualReverse
                )
            }
        }

        if (visibility.showManualStop && canManualControl) {
            controlButtons.add { modifier ->
                OutlineBtn(
                    modifier = modifier,
                    label = stringResource(R.string.manual_stop),
                    color = DANGER,
                    onClick = onManualStop
                )
            }
        }

        if (controlButtons.isNotEmpty()) {
            controlButtons.chunked(2).forEachIndexed { index, rowButtons ->
                if (index > 0) MarginVertical(5.dp)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (rowButtons.size == 1) {
                        rowButtons[0](Modifier.fillMaxWidth())
                    } else {
                        rowButtons[0](Modifier.weight(1f))
                        rowButtons[1](Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmDamagedBagsDialog(
    runId: String,
    initialDamagedQty: Int = 0,
    reasons: List<DamageReason>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (runId: String, damagedQty: Int, reason: String, note: String) -> Unit
) {
    val colors = AppTheme.colors
    var damagedQtyText by remember(initialDamagedQty) { mutableStateOf(initialDamagedQty.toString()) }
    var selectedReason by remember { mutableStateOf<DamageReason?>(reasons.firstOrNull()) }
    var noteText by remember { mutableStateOf("") }
    var reasonMenuExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val selectDamageReasonError = stringResource(R.string.select_damage_reason_error)
    val otherReasonNoteError = stringResource(R.string.other_reason_note_error)

    BottomSheetDialog(
        title = stringResource(R.string.confirm_damaged_bags),
        onClose = onDismiss
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            MarginVertical(12.dp)
            Field(
                label = stringResource(R.string.damage_quantity),
                hint = "0",
                value = damagedQtyText,
                onValueChange = { damagedQtyText = it },
                isNumber = true,
                modifier = Modifier.fillMaxWidth()
            )
            MarginVertical(12.dp)

            Text(
                text = stringResource(R.string.damage_reason),
                color = colors.muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            MarginVertical(4.dp)
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.card)
                        .border(1.dp, colors.border2, RoundedCornerShape(12.dp))
                        .clickable { reasonMenuExpanded = true }
                        .padding(14.dp)
                ) {
                    Text(
                        text = selectedReason?.text
                            ?: stringResource(R.string.select_damage_reason),
                        color = if (selectedReason != null) colors.text else colors.muted,
                        fontSize = 14.sp
                    )
                }
                DropdownMenu(
                    expanded = reasonMenuExpanded,
                    onDismissRequest = { reasonMenuExpanded = false }
                ) {
                    reasons.forEach { reason ->
                        DropdownMenuItem(
                            text = { Text(text = reason.text) },
                            onClick = {
                                selectedReason = reason
                                reasonMenuExpanded = false
                            }
                        )
                    }
                }
            }

            MarginVertical(12.dp)
            Field(
                label = stringResource(R.string.notes),
                hint = stringResource(R.string.notes),
                value = noteText,
                onValueChange = { noteText = it },
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                MarginVertical(8.dp)
                Text(text = validationError!!, color = DANGER, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            MarginVertical(16.dp)
            FullBtn(
                label = stringResource(R.string.confirm_damaged_bags),
                color = PLC_ACCENT,
                saving = isSaving,
                onClick = {
                    val qty = damagedQtyText.toIntOrNull() ?: 0
                    if (qty > 0 && selectedReason == null) {
                        validationError = selectDamageReasonError
                        return@FullBtn
                    }
                    if (selectedReason?.code?.equals("Other", ignoreCase = true) == true && noteText.isBlank()) {
                        validationError = otherReasonNoteError
                        return@FullBtn
                    }
                    validationError = null
                    val reasonCode = selectedReason?.code ?: ""
                    onConfirm(runId, qty, reasonCode, noteText)
                },
                modifier = Modifier.fillMaxWidth()
            )
            MarginVertical(8.dp)
            OutlineBtn(
                label = stringResource(R.string.later),
                color = colors.muted,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
            MarginVertical(16.dp)
        }
    }
}

@Composable
private fun IndicatorChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    inactiveColor: Color = GRAY,
    modifier: Modifier = Modifier
) {
    val colors = AppTheme.colors
    val dotColor = if (active) activeColor else inactiveColor
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) activeColor.copy(0.12f) else colors.dark.copy(0.5f))
            .border(
                1.dp,
                if (active) activeColor.copy(0.35f) else colors.border2,
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 6.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            color = if (active) colors.text else colors.muted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun LinearProgress(
    progress: Float,
    color: Color
) {
    val colors = AppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(colors.dark)
            .border(1.dp, colors.border2, RoundedCornerShape(5.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(color)
        )
    }
}
