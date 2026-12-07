package net.gbs.gbswarehouse.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import net.gbs.gbswarehouse.domain.usecase.loading.*
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LoadingModule {

    @Provides
    @Singleton
    fun provideLoadingUseCases(
        getLoadingOrders: GetLoadingOrdersUseCase,
        getLoadingOrderDetails: GetLoadingOrderDetailsUseCase,
        getCachedLoadingOrders: GetCachedLoadingOrdersUseCase,
        observeLoadingOrders: ObserveLoadingOrdersUseCase,
        observeConveyors: ObserveConveyorsUseCase,
        getConveyors: GetConveyorsUseCase,
        observeLoadingOperations: ObserveLoadingOperationsUseCase,
        observeLoadingEvents: ObserveLoadingEventsUseCase,
        observeStreamStatus: ObserveStreamStatusUseCase,
        observeOrdersStreamStatus: ObserveOrdersStreamStatusUseCase,
        observeOperation: ObserveOperationUseCase,
        startLoading: StartLoadingUseCase,
        pauseLoading: PauseLoadingUseCase,
        resumeLoading: ResumeLoadingUseCase,
        manualStartConveyor: ManualStartConveyorUseCase,
        manualStopConveyor: ManualStopConveyorUseCase,
        addOnePack: AddOnePackUseCase,
        reportLoadingFailure: ReportLoadingFailureUseCase,
        getLoadingOperation: GetLoadingOperationUseCase,
        getActiveLoadingOperation: GetActiveLoadingOperationUseCase,
        resetConveyorFault: ResetConveyorFaultUseCase,
        getConveyorSettings: GetConveyorSettingsUseCase,
        updateConveyorSettings: UpdateConveyorSettingsUseCase,
        getBagTypes: GetBagTypesUseCase,
        getLoadingRunsReport: GetLoadingRunsReportUseCase,
        manualReverseConveyor: ManualReverseConveyorUseCase,
        reverseConveyor: ReverseConveyorUseCase,
        stopReverseConveyor: StopReverseConveyorUseCase,
        incrementDamagedBags: IncrementDamagedBagsUseCase,
        decrementDamagedBags: DecrementDamagedBagsUseCase,
        getDamageReasons: GetDamageReasonsUseCase,
        confirmDamagedBags: ConfirmDamagedBagsUseCase,
        startReplacement: StartReplacementUseCase,
        skipReplacement: SkipReplacementUseCase,
        pauseConveyor: PauseConveyorUseCase,
        resumeConveyor: ResumeConveyorUseCase,
        stopConveyor: StopConveyorUseCase
    ) = LoadingUseCases(
        getLoadingOrders = getLoadingOrders,
        getLoadingOrderDetails = getLoadingOrderDetails,
        getCachedLoadingOrders = getCachedLoadingOrders,
        observeLoadingOrders = observeLoadingOrders,
        observeConveyors = observeConveyors,
        getConveyors = getConveyors,
        observeLoadingOperations = observeLoadingOperations,
        observeLoadingEvents = observeLoadingEvents,
        observeStreamStatus = observeStreamStatus,
        observeOrdersStreamStatus = observeOrdersStreamStatus,
        observeOperation = observeOperation,
        startLoading = startLoading,
        pauseLoading = pauseLoading,
        resumeLoading = resumeLoading,
        manualStartConveyor = manualStartConveyor,
        manualStopConveyor = manualStopConveyor,
        addOnePack = addOnePack,
        reportFailure = reportLoadingFailure,
        getLoadingOperation = getLoadingOperation,
        getActiveLoadingOperation = getActiveLoadingOperation,
        resetConveyorFault = resetConveyorFault,
        getConveyorSettings = getConveyorSettings,
        updateConveyorSettings = updateConveyorSettings,
        getBagTypes = getBagTypes,
        getLoadingRunsReport = getLoadingRunsReport,
        manualReverseConveyor = manualReverseConveyor,
        reverseConveyor = reverseConveyor,
        stopReverseConveyor = stopReverseConveyor,
        incrementDamagedBags = incrementDamagedBags,
        decrementDamagedBags = decrementDamagedBags,
        getDamageReasons = getDamageReasons,
        confirmDamagedBags = confirmDamagedBags,
        startReplacement = startReplacement,
        skipReplacement = skipReplacement,
        pauseConveyor = pauseConveyor,
        resumeConveyor = resumeConveyor,
        stopConveyor = stopConveyor
    )
}
