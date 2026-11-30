namespace Domain.Dtos.Conveyors;

public class LoadingOrderDto
{
    public long GoodsReceiptId { get; set; }
    public string ReceiptNo { get; set; } = string.Empty;
    public string Status { get; set; } = string.Empty;
    // IssueFinishedGoodsFeed or IssueTransferOrder (for which line SalesOrder/SalesOrderItem hold the transfer order's PO/item).
    public string OrderType { get; set; } = string.Empty;
    // IssueTransferOrder only.
    public string? Destination { get; set; }
    public string? ShippingPointCode { get; set; }
    public string? CarNo { get; set; }
    public string? WorkerGroupCode { get; set; }
    public DateTime CreatedAt { get; set; }
    // NotStarted | Loading | PartiallyLoaded | Loaded (see PlcMotorApi/API.md)
    public string LoadingStatus { get; set; } = string.Empty;
    public List<LoadingOrderLineDto> Lines { get; set; } = new();
}

public class LoadingOrderLineDto
{
    public long GoodsReceiptLineId { get; set; }
    public string SalesOrder { get; set; } = string.Empty;
    public string SalesOrderItem { get; set; } = string.Empty;
    public string MaterialCode { get; set; } = string.Empty;
    // WMS-only - filled from ErpMaterials (PlcMotorApi doesn't know material names).
    public string? MaterialDescription { get; set; }
    public string? ItemText { get; set; }
    public decimal Quantity { get; set; }
    public string UOM { get; set; } = string.Empty;
    public string PlantCode { get; set; } = string.Empty;
    public int LoadedBags { get; set; }
    public int? BagLengthMm { get; set; }
    public decimal? BagWeightKg { get; set; }
    // The line's bag count: the most all its runs together, on every conveyor, may load. Null when
    // the bag weight is unknown or the UOM isn't TO/KG - the line can't be started then.
    public int? SuggestedBags { get; set; }
    public int? RemainingSuggestedBags { get; set; }
    // The most a new StartConveyor may request now: SuggestedBags minus what runs on any conveyor
    // already took (a running run takes its whole requested qty).
    public int? AvailableBags { get; set; }
    // NotStarted | Loading | Paused | Fault | AwaitingDamageConfirmation | AwaitingReplacement
    // | PartiallyLoaded | Loaded
    public string LoadingStatus { get; set; } = string.Empty;
    // The newest run on a conveyor for this line (or still holding one); null if none.
    public string? ActiveRunId { get; set; }
    public string? ActiveConveyorId { get; set; }
    public string? RunStatus { get; set; }
}
