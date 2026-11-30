# Conveyor loading: changes for the handheld app

The web Control page (`AlEmanWMSUI/WMSUI/Views/Conveyors/Control.cshtml`) already implements all of
this and can serve as the reference. Every endpoint below answers with the usual `MobileResponse`
(`responseStatus` + `data`). The handheld permissions come from `MobileHHPermissionsDto`.

## 1. New permissions (`MobileHHPermissionsDto`)

| Flag | Permission | Enables |
|---|---|---|
| `isConveyorLoadingDamagedBags` | `Handheld Loading.Conveyor Loading.Damaged Bags` | the +/− damaged-bag counter |
| `isConveyorLoadingConfirmDamagedBags` | `Handheld Loading.Conveyor Loading.Confirm Damaged Bags` | the end-of-run confirmation |

Reverse and jog use the existing `isConveyorLoadingManualControl`. Admins have to grant the two new
permissions to the handheld user groups.

## 2. New conveyor states and fields (`GetConveyors`, `GetConveyor/{id}`, the `Stream`)

`state` can now also be:

| State | Meaning | Card shows |
|---|---|---|
| `ManualReverse` | belt running backwards, no order | "تشغيل عكسي" |
| `JogForward` / `JogReverse` | the order is paused and the operator moves the belt | the run stays paused |

New fields on the conveyor status:

| Field | Use |
|---|---|
| `reverseRunning` | reverse contactor closed (`motorRunning` is forward only) |
| `runStatus` | status of the run on the card: `Pending`, `Running`, `Paused`, `Stopping`, `Fault`, `Completed`, `Stopped`, `Faulted` |
| `damagedQty` | damaged-bag counter of that run |
| `awaitingDamageConfirmation` | the run ended; ask for the confirmation (section 5). **Start is refused until it is done.** |
| `parentRunId` | not null = this run loads replacement bags; show a "شكاير بديلة" badge |
| `glitchCount`, `mergeCount` | sensor diagnostics, optional to show |

## 3. Resume after a fault

A fault during a run no longer ends it. After `ResetConveyorFault` the conveyor goes to **`Paused`**
(the count is kept), and `ResumeConveyor` continues the same order. Do not ask the operator to pick
the order again. Fault 7 (selector on manual) is the only fault that still ends the run.

New fault codes: 14 (reverse contactor fault) and 15 (forward and reverse contactors both closed).
`faultText` already has the Arabic text.

## 4. Reverse and jog

| Action | Endpoint | Allowed when `state` is |
|---|---|---|
| Forward (manual run / jog forward) | `POST ManualStartConveyor/{conveyorId}` | `Idle`, `Completed`, `Paused` |
| Reverse (manual run / jog backwards) | `POST ManualReverseConveyor/{conveyorId}` | `Idle`, `Completed`, `Paused` |
| Stop moving | `POST ManualStopConveyor/{conveyorId}` | `Manual`, `ManualReverse`, `JogForward`, `JogReverse` |

From `Paused` these jog the paused order and `ManualStopConveyor` returns to `Paused`; label them
"تحريك للأمام" / "تحريك للخلف". **Reverse and jog only move the belt: the count never changes**
To change direction, stop first. The belt stops on its own after `jogMaxRunSec` (conveyor settings).
`StopConveyor` is now also allowed from the four states above.

## 5. Damaged bags

While a run is active (`runStatus` is `Pending`, `Running`, `Paused`, `Stopping` or `Fault`), show a
counter with − and +:

* `POST IncrementDamagedBags/{runId}` / `POST DecrementDamagedBags/{runId}`. They return the run; the
  stream also pushes the new `damagedQty` to every screen. The count stays between 0 and the loaded
  count (the API answers with an error message otherwise).

When `awaitingDamageConfirmation` turns true, open a confirmation dialog:

* `GET GetDamageReasons` gives the fixed list `[{ code, text }]`. Load it once.
* The dialog shows the counter value, **editable**. If it is above 0, the reason is **required**.
  The note is required when the reason is `Other`.
* `POST ConfirmDamagedBags/{runId}` with body `{ "damagedQty": 2, "reason": "Torn", "note": null }`.
* Response `data`: `{ run, replacementRun, replacementError }`. `replacementRun` and
  `replacementError` are **always null now**: nothing starts by itself. With damaged bags the run's
  `returnStatus` becomes `Removed`; continue with section 9.
* Another device may confirm first: when `awaitingDamageConfirmation` goes back to false or `runId`
  changes, close the dialog.

The confirmation (count, reason, note, user) is written to the WMS user log.

## 6. Settings (`GetConveyorSettings` / `UpdateConveyorSettings`)

Four new optional fields: `sensorOffFilterMs`, `mergeWindowMs`, `noiseMaxMs`, `jogMaxRunSec`. A PUT
without them keeps the saved values, so an older app version does not break anything.

## 7. Live order status (new stream)

`GET api/Conveyors/LoadingOrdersStream` (permission `Conveyors.Control.View`, also granted by
`Handheld Loading.Conveyor Loading.View`) is a Server-Sent Events stream, like `api/Conveyors/Stream`
(send the `Authorization` header; `:ping` comments every 15 s). Use it instead of re-loading
`GetLoadingOrders`, so the order list updates the moment anyone starts, pauses or finishes an order
from any device:

| Message `type` | Payload | Do |
|---|---|---|
| `loadingOrders` | `orders`: the whole list, same shape as `GetLoadingOrders` | replace the list (sent first on every connect) |
| `loadingOrder` | `order`: one order with all its lines | replace that order (or add it if new) |
| `loadingOrderRemoved` | `goodsReceiptId` | remove that order |

Each order now has `loadingStatus` (`NotStarted`, `Loading`, `PartiallyLoaded`, `Loaded`). Each line
has `loadingStatus` (`NotStarted`, `Loading`, `Paused`, `Fault`, `AwaitingDamageConfirmation`,
`PartiallyLoaded`, `Loaded`), plus `activeRunId`, `activeConveyorId` and `runStatus` of the run
loading it. Use them to show, for example, that a line is already running on another conveyor.
Changes made in the WMS itself (new orders, cancelled ones) arrive within 15 seconds.

## 8. Units

Show every length, gap and speed in **cm** (cm/s for the belt speed). The API fields stay in mm
(`...Mm`, `beltSpeedMmPerSec`): divide by 10 to show, multiply by 10 to send.

## 9. Order limit across conveyors, and the damaged-bag replacements

### Limit per order line

A line may load on several conveyors at the same time, but all its runs together can never ask for
more than the line's bag count (`suggestedBags`). Each line in `GetLoadingOrders` / the stream now has
**`availableBags`**: the most a new `StartConveyor` may request right now. Use it as the default and
the maximum of the quantity field; `0` = nothing can start. A running run takes its whole requested
quantity from the start; a run stopped early frees what it did not load. The API refuses a larger
`qty` with a message that says how many are still available. A line whose `suggestedBags` is null
(no bag weight, or a UOM other than TO/KG) can't be started at all.

### Damaged bags: set aside by hand, then replaced (changed 2026-11-30)

The belt no longer reverses to bring damaged bags back. The operator takes them off the belt and sets
them aside by hand, so they never pass the conveyor or its sensor again. **Remove the old return
screens and buttons** (`StartDamagedReturn`, `StopDamagedReturn`, `SkipDamagedReturn` no longer exist,
nor the `Returning` / `ReturnStopping` card states or `returnStopDelaySec` in the settings).

After `ConfirmDamagedBags` with damaged bags (for completed **and** stopped/faulted runs), those bags
are off the truck at once (`returnedQty` = `damagedQty`, `netLoadedQty` = `loadedQty` − `returnedQty`)
and the run keeps the conveyor until the operator decides what to do with them. Fields on the run and
on the conveyor status: `returnStatus`, `returnedQty`, `awaitingReplacement` (the run also has
`returnStartedBy` = who skipped, `returnEndedAt`, `replacementRunId`).

| `returnStatus` | Meaning | Show |
|---|---|---|
| `Removed` | damaged bags set aside; if `awaitingReplacement`, waiting for the operator | "تحميل الشكاير البديلة (returnedQty)" button + "تخطّي" |
| `Skipped` | the operator chose not to load replacements | nothing |
| `Returned` | old runs only (belt return) | same as `Removed` |

| Action | Endpoint | Permission flag |
|---|---|---|
| Load the damaged bags again on this conveyor | `POST StartReplacement/{runId}` | `isConveyorLoadingStart` |
| Don't load them here (they stay off the truck; the line may load them on any conveyor) | `POST SkipReplacement/{runId}` | `isConveyorLoadingSkipDamagedReturn` |

* Nothing starts by itself: the operator presses the button. `StartReplacement` starts a run for
  exactly `returnedQty` bags on the same conveyor and line; until it starts (or is skipped) the
  conveyor takes no other order and those bags are held for it.
* After `SkipReplacement` the conveyor is free and the line's `availableBags` grows by `returnedQty`.
* Line `loadingStatus` values `AwaitingReturn` and `Returning` are gone; `AwaitingReplacement` stays.

The `isConveyorLoadingReturnDamagedBags` flag and its permission (`Return Damaged Bags`) were removed.
`Skip Damaged Return` (Arabic: "تخطّي تحميل الشكاير البديلة") now allows `SkipReplacement`; admins
have to grant it to the handheld user groups that may skip.
