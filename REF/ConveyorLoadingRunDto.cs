namespace Domain.Dtos.Conveyors;

// Mirrors PlcMotorApi's LoadingRunDto - deserialized directly from
// GET /api/loading-runs. No BagLengthMm (PlcMotorApi's DTO doesn't expose it); FaultText comes
// from there instead of being computed locally. StartedByUserName and DamageConfirmedByUserName
// are the WMS-only additions.
public class ConveyorLoadingRunDto
{
    public string RunId { get; set; } = string.Empty;
    public string ConveyorId { get; set; } = string.Empty;
    public string ReceiptNo { get; set; } = string.Empty;
    public string SalesOrder { get; set; } = string.Empty;
    public string SalesOrderItem { get; set; } = string.Empty;
    public string MaterialCode { get; set; } = string.Empty;
    public int TargetQty { get; set; }
    public int LoadedQty { get; set; }
    // Pending | Running | Paused | Stopping | Fault | Completed | Stopped | Faulted
    public string Status { get; set; } = string.Empty;
    public int FaultCode { get; set; }
    public string FaultText { get; set; } = string.Empty;
    public string StartedBy { get; set; } = string.Empty;
    // WMS-only - resolved from StartedBy (AspNetUsers.Id); null if the user no longer exists.
    public string? StartedByUserName { get; set; }
    public DateTime StartedAt { get; set; }
    public DateTime? EndedAt { get; set; }

    // Damaged bags found at the truck; NetLoadedQty = LoadedQty - ReturnedQty (what stayed on the truck).
    public int DamagedQty { get; set; }
    public int NetLoadedQty { get; set; }
    public bool AwaitingDamageConfirmation { get; set; }
    public string? DamageReason { get; set; }
    public string DamageReasonText { get; set; } = string.Empty;
    public string? DamageNote { get; set; }
    public string? DamageConfirmedBy { get; set; }
    // WMS-only - resolved from DamageConfirmedBy.
    public string? DamageConfirmedByUserName { get; set; }
    public DateTime? DamageConfirmedAt { get; set; }
    // Set on a run that loads the replacements for another run's damaged bags.
    public string? ParentRunId { get; set; }
    public int GlitchCount { get; set; }
    public int MergeCount { get; set; }

    // The confirmed damaged bags: null | Removed | Skipped (| Returned on old runs, by the PLC belt return).
    // The operator sets them aside by hand, so the confirmation takes them off the truck at once
    // (ReturnedQty = DamagedQty); they are then loaded again on the same conveyor
    // (POST StartReplacement/{runId}) or skipped (POST SkipReplacement/{runId}).
    public string? ReturnStatus { get; set; }
    public int ReturnedQty { get; set; }
    // Who skipped the replacements (old runs: who started the belt return).
    public string? ReturnStartedBy { get; set; }
    // WMS-only - resolved from ReturnStartedBy.
    public string? ReturnStartedByUserName { get; set; }
    public DateTime? ReturnStartedAt { get; set; }
    public DateTime? ReturnEndedAt { get; set; }
    // The run that loaded the damaged bags again.
    public string? ReplacementRunId { get; set; }
    // TRUE = the damaged bags are off the truck and wait to be loaded again on this run's conveyor.
    public bool AwaitingReplacement { get; set; }
}
