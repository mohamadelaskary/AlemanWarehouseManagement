using Domain.Dtos.Conveyors;
using Domain.Dtos.Mobile;
using Domain.Models.UserManagement;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Service.Exceptions;
using Service.Interfaces;
using Service.Interfaces.Conveyors;
using System.Security.Claims;
using WMSAPI.Helpers;

namespace WMSAPI.Controllers;

// Everything here relays to PlcMotorApi's own API (forwarding the caller's own bearer token -
// PlcMotorApi validates tokens issued by this API already) rather than touching PlcMotorApiDb
// directly. See ConveyorMasterDataService/PlcMotorApiClient and PlcMotorApi/API.md.
// Used by both the web pages and the handheld, so every endpoint answers with the same
// MobileResponse shape as IssuingHH/ReceivingHH (except the template download and the SSE stream).
[Route("api/[controller]")]
[ApiController]
public class ConveyorsController : ControllerBase
{
    private readonly IConveyorMasterDataService _conveyorMasterDataService;
    private readonly IUserLogService _userLogService;

    public ConveyorsController(IConveyorMasterDataService conveyorMasterDataService, IUserLogService userLogService)
    {
        _conveyorMasterDataService = conveyorMasterDataService;
        _userLogService = userLogService;
    }

    private string CurrentUserId => User.FindFirstValue(ClaimTypes.NameIdentifier) ?? "guest";
    private string BearerToken => Request.Headers.Authorization.ToString();

    #region Bag Types

    [HttpGet("GetBagTypes")]
    [Authorize(Policy = "Conveyors.Bag Types.View")]
    public Task<MobileResponse> GetBagTypes() =>
        Execute("تم استرداد أنواع الشكاير بنجاح", async () => await _conveyorMasterDataService.GetBagTypesAsync(BearerToken));

    [HttpPost("CreateBagType")]
    [Authorize(Policy = "Conveyors.Bag Types.Create Bag Type")]
    public Task<MobileResponse> CreateBagType([FromBody] PlcBagTypeDto dto) =>
        Execute("تم الحفظ بنجاح", async () =>
        {
            var data = await _conveyorMasterDataService.CreateBagTypeAsync(dto, BearerToken);
            await WriteLog(Pages.ConveyorBagTypes, ActionTypes.Create, $"Created bag type: {dto.MaterialCode} - {dto.Name}");
            return data;
        });

    [HttpPut("UpdateBagType/{id:int}")]
    [Authorize(Policy = "Conveyors.Bag Types.Update Bag Type")]
    public Task<MobileResponse> UpdateBagType(int id, [FromBody] PlcBagTypeDto dto) =>
        Execute("تم التعديل بنجاح", async () =>
        {
            var data = await _conveyorMasterDataService.UpdateBagTypeAsync(id, dto, BearerToken);
            await WriteLog(Pages.ConveyorBagTypes, ActionTypes.Update, $"Updated bag type: Id={id}, {dto.MaterialCode} - {dto.Name}");
            return data;
        });

    [HttpDelete("DeleteBagType/{id:int}")]
    [Authorize(Policy = "Conveyors.Bag Types.Delete Bag Type")]
    public Task<MobileResponse> DeleteBagType(int id) =>
        Execute("تم الحذف بنجاح", async () =>
        {
            await _conveyorMasterDataService.DeleteBagTypeAsync(id, BearerToken);
            await WriteLog(Pages.ConveyorBagTypes, ActionTypes.Delete, $"Deleted bag type: {id}");
            return null;
        });

    [HttpGet("DownloadBagTypesTemplate")]
    [Authorize(Policy = "Conveyors.Bag Types.View")]
    public IActionResult DownloadBagTypesTemplate()
    {
        var file = _conveyorMasterDataService.DownloadBagTypesTemplate();
        return File(file, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "BagTypesTemplate.xlsx");
    }

    [HttpPost("ImportBagTypes")]
    [Authorize(Policy = "Conveyors.Bag Types.Create Bag Type")]
    public async Task<MobileResponse> ImportBagTypes(IFormFile file)
    {
        if (file == null || file.Length == 0)
            return Failure(new ValidationException("يرجى رفع ملف Excel صالح."));

        try
        {
            using var stream = new MemoryStream();
            await file.CopyToAsync(stream);
            stream.Position = 0;

            var result = await _conveyorMasterDataService.ImportBagTypesAsync(stream, BearerToken);
            await WriteLog(Pages.ConveyorBagTypes, ActionTypes.Import,
                $"Import bag types | Inserted={result.InsertedCount}, Updated={result.UpdatedCount}, Failed={result.FailedCount}");

            return Success(result, $"تم استيراد {result.InsertedCount} صنف جديد وتحديث {result.UpdatedCount}. الفاشل: {result.FailedCount}.");
        }
        catch (Exception ex)
        {
            return Failure(ex);
        }
    }

    #endregion

    #region Loading Runs Report / Orders

    [HttpGet("GetLoadingRunsReport")]
    [Authorize(Policy = "Conveyors.Loading Runs Report.View")]
    public Task<MobileResponse> GetLoadingRunsReport() =>
        Execute("تم استرداد عمليات التحميل بنجاح", async () => await _conveyorMasterDataService.GetLoadingRunsReportAsync(BearerToken));

    [HttpGet("GetLoadingRunFaults/{runId}")]
    [Authorize(Policy = "Conveyors.Loading Runs Report.View")]
    public Task<MobileResponse> GetLoadingRunFaults(string runId) =>
        Execute("تم استرداد أعطال العملية بنجاح", async () => await _conveyorMasterDataService.GetLoadingRunFaultsAsync(runId, BearerToken));

    [HttpGet("GetLoadingOrders")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task<MobileResponse> GetLoadingOrders() =>
        Execute("تم استرداد أوامر التحميل بنجاح", async () => await _conveyorMasterDataService.GetLoadingOrdersAsync(BearerToken));

    #endregion

    #region Conveyor status and control

    [HttpGet("GetConveyors")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task<MobileResponse> GetConveyors() =>
        Execute("تم استرداد حالة السيور بنجاح", async () => await _conveyorMasterDataService.GetConveyorsAsync(BearerToken));

    [HttpGet("GetConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task<MobileResponse> GetConveyor(string conveyorId) =>
        Execute("تم استرداد حالة السير بنجاح", async () => await _conveyorMasterDataService.GetConveyorAsync(conveyorId, BearerToken));

    // Relays PlcMotorApi's Server-Sent Events stream (GET /api/conveyors/stream) event by event, so
    // clients get conveyor status / loading run / PLC connection changes the moment they happen
    // instead of polling. Raw SSE, not MobileResponse - except when the stream can't be opened at
    // all, which answers 502 with a normal MobileResponse body. See SseRelay.
    [HttpGet("Stream")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task StreamConveyors() =>
        SseRelay.RelayAsync(HttpContext, ct => _conveyorMasterDataService.OpenConveyorStreamAsync(BearerToken, ct));

    // Relays PlcMotorApi's loading-orders stream (GET /api/loading-orders/stream): the whole order
    // list on connect ("loadingOrders"), then each order the moment it changes ("loadingOrder") or
    // leaves the list ("loadingOrderRemoved") - e.g. when any device starts one of its lines. Each
    // order has the same shape as GetLoadingOrders, material descriptions included.
    [HttpGet("LoadingOrdersStream")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task StreamLoadingOrders() =>
        SseRelay.RelayAsync(HttpContext,
            ct => _conveyorMasterDataService.OpenLoadingOrdersStreamAsync(BearerToken, ct),
            transformEvent: _conveyorMasterDataService.EnrichLoadingOrdersEventAsync);

    [HttpPost("StartConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Start")]
    public Task<MobileResponse> StartConveyor(string conveyorId, [FromBody] StartLoadingDto dto) =>
        Execute("بدأت العملية", async () =>
        {
            var data = await _conveyorMasterDataService.StartConveyorAsync(conveyorId, dto, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Create, $"Started conveyor {conveyorId}: line {dto.GoodsReceiptLineId}, qty {dto.Qty}");
            return data;
        });

    [HttpPost("PauseConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Pause")]
    public Task<MobileResponse> PauseConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.PauseConveyorAsync(conveyorId, BearerToken), $"Paused conveyor {conveyorId}");

    [HttpPost("ResumeConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Resume")]
    public Task<MobileResponse> ResumeConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.ResumeConveyorAsync(conveyorId, BearerToken), $"Resumed conveyor {conveyorId}");

    [HttpPost("StopConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Stop")]
    public Task<MobileResponse> StopConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.StopConveyorAsync(conveyorId, BearerToken), $"Stopped conveyor {conveyorId}");

    [HttpPost("ResetConveyorFault/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Reset Fault")]
    public Task<MobileResponse> ResetConveyorFault(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.ResetConveyorFaultAsync(conveyorId, BearerToken), $"Reset fault on conveyor {conveyorId}");

    [HttpPost("ManualStartConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Manual Control")]
    public Task<MobileResponse> ManualStartConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.ManualStartConveyorAsync(conveyorId, BearerToken), $"Manual start conveyor {conveyorId}");

    // From Idle/Completed: runs the belt backwards with no run. From Paused: jogs the paused run backwards.
    // Only moves the belt: no count ever changes (the damaged-bag return is the only reverse that counts).
    [HttpPost("ManualReverseConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Manual Control")]
    public Task<MobileResponse> ManualReverseConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.ManualReverseConveyorAsync(conveyorId, BearerToken), $"Manual reverse conveyor {conveyorId}");

    [HttpPost("ManualStopConveyor/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Manual Control")]
    public Task<MobileResponse> ManualStopConveyor(string conveyorId) =>
        ExecuteCommand(() => _conveyorMasterDataService.ManualStopConveyorAsync(conveyorId, BearerToken), $"Manual stop conveyor {conveyorId}");

    [HttpGet("GetConveyorSettings/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task<MobileResponse> GetConveyorSettings(string conveyorId) =>
        Execute("تم استرداد الإعدادات بنجاح", async () => await _conveyorMasterDataService.GetConveyorSettingsAsync(conveyorId, BearerToken));

    [HttpPut("UpdateConveyorSettings/{conveyorId}")]
    [Authorize(Policy = "Conveyors.Control.Update Settings")]
    public Task<MobileResponse> UpdateConveyorSettings(string conveyorId, [FromBody] ConveyorSettingsDto dto) =>
        Execute("تم حفظ الإعدادات", async () =>
        {
            var data = await _conveyorMasterDataService.UpdateConveyorSettingsAsync(conveyorId, dto, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Update, $"Updated settings for conveyor {conveyorId}");
            return data;
        });

    #endregion

    #region Damaged bags

    [HttpGet("GetDamageReasons")]
    [Authorize(Policy = "Conveyors.Control.View")]
    public Task<MobileResponse> GetDamageReasons() =>
        Execute("تم استرداد أسباب التلف بنجاح", async () => await _conveyorMasterDataService.GetDamageReasonsAsync(BearerToken));

    [HttpPost("IncrementDamagedBags/{runId}")]
    [Authorize(Policy = "Conveyors.Control.Damaged Bags")]
    public Task<MobileResponse> IncrementDamagedBags(string runId) =>
        Execute("تم التعديل", async () =>
        {
            var data = await _conveyorMasterDataService.IncrementDamagedBagsAsync(runId, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Update,
                $"Damaged bags +1 on run {runId} (conveyor {data.ConveyorId}, SO {data.SalesOrder}/{data.SalesOrderItem}): now {data.DamagedQty}");
            return data;
        });

    [HttpPost("DecrementDamagedBags/{runId}")]
    [Authorize(Policy = "Conveyors.Control.Damaged Bags")]
    public Task<MobileResponse> DecrementDamagedBags(string runId) =>
        Execute("تم التعديل", async () =>
        {
            var data = await _conveyorMasterDataService.DecrementDamagedBagsAsync(runId, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Update,
                $"Damaged bags -1 on run {runId} (conveyor {data.ConveyorId}, SO {data.SalesOrder}/{data.SalesOrderItem}): now {data.DamagedQty}");
            return data;
        });

    // End of a run: the operator confirms (and may correct) the damaged count. A reason is required
    // when it is above 0, and both are written to the user log for auditing. The damaged bags are set
    // aside by hand and come off the truck at once; the run then waits for the replacements
    // (StartReplacement / SkipReplacement) - nothing starts by itself.
    [HttpPost("ConfirmDamagedBags/{runId}")]
    [Authorize(Policy = "Conveyors.Control.Confirm Damaged Bags")]
    public Task<MobileResponse> ConfirmDamagedBags(string runId, [FromBody] ConfirmDamagedBagsDto dto) =>
        Execute("تم تأكيد الشكاير التالفة", async () =>
        {
            if (dto.DamagedQty > 0 && string.IsNullOrWhiteSpace(dto.Reason))
                throw new ValidationException("يجب اختيار سبب الشكاير التالفة");

            var data = await _conveyorMasterDataService.ConfirmDamagedBagsAsync(runId, dto, BearerToken);
            var run = data.Run;
            var details = $"Confirmed damaged bags on run {runId} (conveyor {run.ConveyorId}, receipt {run.ReceiptNo}, SO {run.SalesOrder}/{run.SalesOrderItem}, material {run.MaterialCode}): "
                + $"{run.DamagedQty} of {run.LoadedQty} loaded";
            if (run.DamagedQty > 0)
                details += $" | Reason: {run.DamageReason} - {run.DamageReasonText}";
            if (!string.IsNullOrWhiteSpace(run.DamageNote))
                details += $" | Note: {run.DamageNote}";
            if (run.DamagedQty > 0)
                details += " | Set aside by hand, waiting for the replacements";

            await WriteLog(Pages.ConveyorControl, ActionTypes.Approve, details);
            return data;
        });

    // Loads exactly the damaged bags that were set aside, on the same conveyor and order line.
    [HttpPost("StartReplacement/{runId}")]
    [Authorize(Policy = "Conveyors.Control.Start")]
    public Task<MobileResponse> StartReplacement(string runId) =>
        Execute("بدأ تحميل الشكاير البديلة", async () =>
        {
            var data = await _conveyorMasterDataService.StartReplacementAsync(runId, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Create,
                $"Started replacement run {data.RunId} on conveyor {data.ConveyorId} for {data.TargetQty} damaged bags of run {runId}");
            return data;
        });

    // No replacements on this conveyor: the damaged bags stay off the truck, the conveyor is free, and
    // the order line may load them again on any conveyor.
    [HttpPost("SkipReplacement/{runId}")]
    [Authorize(Policy = "Conveyors.Control.Skip Damaged Return")]
    public Task<MobileResponse> SkipReplacement(string runId) =>
        Execute("تم تخطّي تحميل الشكاير البديلة", async () =>
        {
            var data = await _conveyorMasterDataService.SkipReplacementAsync(runId, BearerToken);
            await WriteLog(Pages.ConveyorControl, ActionTypes.Update,
                $"Skipped the replacements of run {runId} (conveyor {data.ConveyorId}, SO {data.SalesOrder}/{data.SalesOrderItem}): {data.ReturnedQty} damaged bags stay off the truck");
            return data;
        });

    #endregion

    #region Helpers

    private Task<MobileResponse> ExecuteCommand(Func<Task> action, string details) =>
        Execute("تم التنفيذ بنجاح", async () =>
        {
            await action();
            await WriteLog(Pages.ConveyorControl, ActionTypes.Update, details);
            return null;
        });

    private static async Task<MobileResponse> Execute(string successMessage, Func<Task<object?>> action)
    {
        try
        {
            return Success(await action(), successMessage);
        }
        catch (Exception ex)
        {
            return Failure(ex);
        }
    }

    private static MobileResponse Success(object? data, string message) => new()
    {
        ResponseStatus = new ResponseStatus
        {
            IsSuccess = true,
            StatusMessage = message,
            ErrorMessage = null
        },
        Data = data
    };

    // Same StatusMessage values as IssuingHH/ReceivingHH; ErrorMessage carries the actual reason.
    private static MobileResponse Failure(Exception ex) => new()
    {
        ResponseStatus = new ResponseStatus
        {
            IsSuccess = false,
            StatusMessage = ex is ValidationException ? "Validation error" : "Internal Server Error",
            ErrorMessage = ex.Message
        }
    };

    private Task WriteLog(Pages page, ActionTypes action, string details) => _userLogService.CreateUserLog(new UserLog
    {
        UserId = CurrentUserId,
        Timestamp = DateTime.Now,
        Action = action,
        ModuleName = Modules.Conveyors,
        PageName = page,
        Details = details
    });

    #endregion
}
