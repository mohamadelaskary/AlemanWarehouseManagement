package net.gbs.gbswarehouse.domain.model

data class User(
    val id: String,
    val userName: String,
    val email: String,
    val plantCodes: List<String>,
    val permissions: Permissions
)

data class Permissions(
    val isReceiveVendorRawMaterials: Boolean,
    val isPutAwayVendorRawMaterials: Boolean,
    val isReceiveVendorSpareParts: Boolean,
    val isPutAwayVendorSpareParts: Boolean,
    val isReceiveVendorPackagingMaterials: Boolean,
    val isPutAwayVendorPackagingMaterials: Boolean,
    val isReceiveVendorPoultryMaterials: Boolean,
    val isPutAwayVendorPoultryMaterials: Boolean,
    val isReceiveFinishedGoodsPlastic: Boolean,
    val isPutAwayFinishedGoodsPlastic: Boolean,
    val isReceiveFinishedGoodsFeed: Boolean,
    val isPutAwayFinishedGoodsFeed: Boolean,
    val isReceiveTransitOrderMaterial: Boolean,
    val isPutAwayTransitOrderMaterial: Boolean,
    val isReceiveSparePartsReturn: Boolean,
    val isPutAwaySparePartsReturn: Boolean,
    val isBlindReceive: Boolean,
    val isIssueTransferToProduction: Boolean,
    val isIssueSparePartsToMaintenance: Boolean,
    val isIssueToInternalOrder: Boolean,
    val isDirectTransfer: Boolean,
    val isPutAwayDirectTransfer: Boolean,
    val isDirectIssueOnCostCenter: Boolean,
    val isScrapIssue: Boolean,
    val isIssueFinishedGoodsPlastic: Boolean,
    val isIssueFinishedGoodsFeed: Boolean,
    val isIssueTransferOrder: Boolean,
    val isBlindIssue: Boolean,
    val isBinTransfer: Boolean,
    val isPhysicalCountView: Boolean,
    val isPhysicalCountSubmit: Boolean,
    val isConveyorLoadingView: Boolean,
    val isConveyorLoadingStart: Boolean,
    val isConveyorLoadingPause: Boolean,
    val isConveyorLoadingResume: Boolean,
    val isConveyorLoadingStop: Boolean,
    val isConveyorLoadingManualControl: Boolean,
    val isConveyorLoadingResetFault: Boolean,
    val isConveyorLoadingUpdateSettings: Boolean,
    val isConveyorLoadingDamagedBags: Boolean,
    val isConveyorLoadingConfirmDamagedBags: Boolean,
    val isConveyorLoadingReturnDamagedBags: Boolean,
    val isConveyorLoadingSkipDamagedReturn: Boolean,
    val erpMode: String,
    val requiresErpCredentials: Boolean
) {
    companion object {
        fun default() = Permissions(
            false, false, false, false, false, false, false, false,
            false, false, false, false, false, false, false, false,
            false, false, false, false, false, false, false, false,
            false, false, false, false, false, false, false, false,
            false, false, false, false, false, false, false, false,
            false, false, false,
            "", false
        )
    }
}
