# Implementation Plan - Add Refresh & ERP Sync APIs to 15 Screens

Add a refresh button in the top header (`TopBar`) of all 15 specified receiving and issuing screens/workflows, invoking their respective ERP sync APIs and refreshing the screen data.

## User Review Required

- **UI Placement**: The refresh button will be added to the top `TopBar` header across all 15 screens, right before the Theme Toggle button.
- **API Endpoints**: 11 distinct ERP Master Data sync endpoints will be added to `ApiService.kt` and integrated into the respective repositories and ViewModels.

## Proposed Changes

### Network & Data Layer
#### [MODIFY] [ApiService.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/data/remote/api/ApiService.kt)
- Add 11 `@POST` endpoints for ERP sync:
  - `api/ErpMasterData/Sync/SAPPurchaseOrderRawMaterial`
  - `api/ErpMasterData/Sync/SAPPurchaseOrderSpareParts`
  - `api/ErpMasterData/Sync/SAPPurchaseOrderPackagingMaterial`
  - `api/ErpMasterData/Sync/SAPPurchaseOrderPoultryMaterial`
  - `api/ErpMasterData/Sync/SAPProductionOrderFeedMaterial`
  - `api/ErpMasterData/Sync/SAPProductionOrderPlasticMaterial`
  - `api/ErpMasterData/Sync/SAPReturnOrderSpareParts`
  - `api/ErpMasterData/Sync/SAPTransitOrderMaterial`
  - `api/ErpMasterData/Sync/SAPSalesOrderFeedItems`
  - `api/ErpMasterData/Sync/SAPSalesOrderPlasticItems`
  - `api/ErpMasterData/Sync/SAPTransferOrderMaterial`

#### [MODIFY] [ReceivingRepository.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/domain/repository/ReceivingRepository.kt) & [ReceivingRepositoryImpl.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/data/remote/repository/ReceivingRepositoryImpl.kt)
- Add sync methods to interface and implementation.

#### [MODIFY] [IssuingRepository.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/domain/repository/IssuingRepository.kt) & [IssuingRepositoryImpl.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/data/remote/repository/IssuingRepositoryImpl.kt)
- Add sync methods to interface and implementation.

### UI Components Layer
#### [MODIFY] [Components.kt](file:///H:/GBSAndroidProjects/GBSWarehouseJetPackCompose/app/src/main/java/net/gbs/gbswarehouse/Components.kt)
- Update `TopBar` to accept an optional `onRefresh: (() -> Unit)? = null` parameter and render a refresh button when provided.

### Screen & ViewModel Layers (15 Screens/Workflows)
1. Receiving Raw materials from vendor (`SAPPurchaseOrderRawMaterial`)
2. Receiving Spare parts from vendor (`SAPPurchaseOrderSpareParts`)
3. Receiving Packaging materials from vendor (`SAPPurchaseOrderPackagingMaterial`)
4. Receiving Poultry materials from vendor (`SAPPurchaseOrderPoultryMaterial`)
5. Receiving Finished goods (Feed) from production (`SAPProductionOrderFeedMaterial`)
6. Receiving Finished goods (Plastic) from production (`SAPProductionOrderPlasticMaterial`)
7. Receiving Return spare parts to warehouse (`SAPReturnOrderSpareParts`)
8. Receiving Warehouse transfers between locations (incoming) (`SAPTransitOrderMaterial`)
9. Issuing Transfers to production warehouses (raw materials) (`SAPReturnOrderSpareParts`)
10. Issuing Spare parts for maintenance (Z61) (`SAPReturnOrderSpareParts`)
11. Issuing Internal order (`SAPReturnOrderSpareParts`)
12. Issuing Finished goods for sales/shipping (Feed) (`SAPSalesOrderFeedItems`)
13. Issuing Finished goods for sales/shipping (Plastic) (`SAPSalesOrderPlasticItems`)
14. Issuing Direct issuing on cost center (`SAPReturnOrderSpareParts`)
15. Issuing Warehouse transfers between plants (outgoing) (`SAPTransferOrderMaterial`)

- Update each corresponding ViewModel to include a `refreshData()` method that calls the respective sync API and then reloads the order data.
- Update each corresponding Screen to pass `onRefresh = { viewModel.refreshData() }` to `TopBar`.

## Verification Plan

### Automated Tests
- Run Gradle build to verify compilation across all modified modules and files (`app:assembleDebug`).
