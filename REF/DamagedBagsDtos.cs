namespace Domain.Dtos.Conveyors;

// Mirrors PlcMotorApi's damaged-bag DTOs (see PlcMotorApi/API.md, "Damaged bags").

public class DamageReasonDto
{
    public string Code { get; set; } = string.Empty;
    public string Text { get; set; } = string.Empty;
}

public class ConfirmDamagedBagsDto
{
    // The final number of damaged bags, after any correction by the operator.
    public int DamagedQty { get; set; }
    // A DamageReasonDto.Code; required when DamagedQty > 0.
    public string? Reason { get; set; }
    // Required with reason "Other".
    public string? Note { get; set; }
}

public class DamageConfirmationResultDto
{
    public ConveyorLoadingRunDto Run { get; set; } = new();
    // Always null now: the confirmation does not start replacements. With damaged bags the run goes
    // to ReturnStatus Removed (bags set aside), then the operator starts or skips the replacements.
    // Kept for older clients.
    public ConveyorLoadingRunDto? ReplacementRun { get; set; }
    public string? ReplacementError { get; set; }
}

public class LoadingRunFaultDto
{
    public int FaultCode { get; set; }
    public string FaultText { get; set; } = string.Empty;
    public int LoadedQty { get; set; }
    public DateTime OccurredAt { get; set; }
    public string? ResetBy { get; set; }
    public DateTime? ResetAt { get; set; }
}
