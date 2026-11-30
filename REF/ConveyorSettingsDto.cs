namespace Domain.Dtos.Conveyors;

public class ConveyorSettingsDto
{
    public int BeltSpeedMmPerSec { get; set; }
    public int StopDelaySec { get; set; }

    // Smallest allowed gap between two bags (0–2550; the PLC rounds it up to whole cm). Must always
    // be sent on PUT - PlcMotorApi saves whatever arrives, so omitting it would reset it to 0.
    public int MinGapMm { get; set; }

    // Sensor filter and jog settings (see PlcMotorApi/API.md). Optional on PUT: PlcMotorApi keeps
    // the saved value of any that is left out (null).
    public int? SensorOffFilterMs { get; set; }
    public int? MergeWindowMs { get; set; }
    public int? NoiseMaxMs { get; set; }
    public int? JogMaxRunSec { get; set; }
}
