namespace Domain.Dtos.Conveyors;

// Mirrors PlcMotorApi's ConveyorStatusDto exactly
public class ConveyorStatusDto
{
    public string ConveyorId { get; set; } = string.Empty;
    public string Name { get; set; } = string.Empty;
    public bool Online { get; set; }
    // Offline | Idle | Running | Paused | Stopping | Completed | Fault | Manual | ManualReverse
    // | JogForward | JogReverse (Jog* = the run is paused and the operator moves the belt)
    // | Returning | ReturnStopping (damaged-bag return: the only reverse that counts)
    public string State { get; set; } = string.Empty;
    public bool MotorRunning { get; set; }
    public bool ReverseRunning { get; set; }
    public int LoadedQty { get; set; }
    public int TargetQty { get; set; }
    public int FaultCode { get; set; }
    public string FaultName { get; set; } = string.Empty;
    public string FaultText { get; set; } = string.Empty;
    public bool SensorBlocked { get; set; }
    public bool RemoteEnabled { get; set; }
    // The active run, or the finished one still holding the conveyor (damaged-bag confirmation,
    // return, replacements to load).
    public string? RunId { get; set; }
    public string? SalesOrder { get; set; }
    public string? SalesOrderItem { get; set; }
    public string? MaterialCode { get; set; }
    public string? RunStatus { get; set; }
    public int DamagedQty { get; set; }
    public bool AwaitingDamageConfirmation { get; set; }
    public string? ParentRunId { get; set; }
    public int GlitchCount { get; set; }
    public int MergeCount { get; set; }
    // The confirmed damaged bags of that run (see ConveyorLoadingRunDto).
    public string? ReturnStatus { get; set; }
    public int ReturnedQty { get; set; }
    public bool AwaitingReplacement { get; set; }
}
