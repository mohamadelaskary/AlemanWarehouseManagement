namespace Domain.Dtos.Mobile;

public class MobileHHPermissionsDto
{
    // Handheld Receiving
    public bool IsReceiveVendorRawMaterials { get; set; }
    public bool IsPutAwayVendorRawMaterials { get; set; }

    public bool IsReceiveVendorSpareParts { get; set; }
    public bool IsPutAwayVendorSpareParts { get; set; }

    public bool IsReceiveVendorPackagingMaterials { get; set; }
    public bool IsPutAwayVendorPackagingMaterials { get; set; }

    public bool IsReceiveVendorPoultryMaterials { get; set; }
    public bool IsPutAwayVendorPoultryMaterials { get; set; }

    public bool IsReceiveFinishedGoodsPlastic { get; set; }
    public bool IsPutAwayFinishedGoodsPlastic { get; set; }

    public bool IsReceiveFinishedGoodsFeed { get; set; }
    public bool IsPutAwayFinishedGoodsFeed { get; set; }

    public bool IsReceiveTransitOrderMaterial { get; set; }
    public bool IsPutAwayTransitOrderMaterial { get; set; }

    public bool IsReceiveSparePartsReturn { get; set; }
    public bool IsPutAwaySparePartsReturn { get; set; }

    /// <summary>Blind receive (vendor spare parts without a purchase order). Put-away follows IsPutAwayVendorSpareParts.</summary>
    public bool IsBlindReceive { get; set; }

    // Handheld Issuing
    public bool IsIssueTransferToProduction { get; set; }
    public bool IsIssueSparePartsToMaintenance { get; set; }
    public bool IsIssueToInternalOrder { get; set; }
    public bool IsDirectTransfer { get; set; }
    public bool IsPutAwayDirectTransfer { get; set; }
    public bool IsDirectIssueOnCostCenter { get; set; }
    public bool IsScrapIssue { get; set; }
    public bool IsIssueFinishedGoodsPlastic { get; set; }
    public bool IsIssueFinishedGoodsFeed { get; set; }
    public bool IsIssueTransferOrder { get; set; }
    /// <summary>Issue Without Reference (maintenance order Z61 / internal order Z63 / cost center 201 before the reservation exists).</summary>
    public bool IsBlindIssue { get; set; }
    /// <summary>Bin Transfer - move stock between bins of the same storage location (IssuingHH/CreateBinTransfer).</summary>
    public bool IsBinTransfer { get; set; }

    // Handheld Inventory
    public bool IsPhysicalCountView { get; set; }
    public bool IsPhysicalCountSubmit { get; set; }

    // Handheld Loading (conveyor loading page - calls api/Conveyors)
    public bool IsConveyorLoadingView { get; set; }
    public bool IsConveyorLoadingStart { get; set; }
    public bool IsConveyorLoadingPause { get; set; }
    public bool IsConveyorLoadingResume { get; set; }
    public bool IsConveyorLoadingStop { get; set; }
    public bool IsConveyorLoadingManualControl { get; set; }
    public bool IsConveyorLoadingResetFault { get; set; }
    public bool IsConveyorLoadingUpdateSettings { get; set; }
    // Damaged-bag counter (+/-) while loading, and the confirmation (count + reason) at the end.
    public bool IsConveyorLoadingDamagedBags { get; set; }
    public bool IsConveyorLoadingConfirmDamagedBags { get; set; }
    // After the confirmation the damaged bags are set aside by hand. Loading them again
    // (StartReplacement) needs IsConveyorLoadingStart; skipping that (SkipReplacement) needs this one
    // (permission "Skip Damaged Return").
    public bool IsConveyorLoadingSkipDamagedReturn { get; set; }

    // Operating mode (Integration section) - lets the app hide ERP-only features.
    /// <summary>"Sap", or "None" when the WMS runs standalone.</summary>
    public string ErpMode { get; set; } = "Sap";

    /// <summary>Whether the user must maintain their own ERP (SAP) login.</summary>
    public bool RequiresErpCredentials { get; set; } = true;
}
