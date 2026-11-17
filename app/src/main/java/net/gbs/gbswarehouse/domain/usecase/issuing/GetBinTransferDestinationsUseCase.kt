package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.domain.model.BinTransferDestination
import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class GetBinTransferDestinationsUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke(plantCode: String, warehouseCode: String): NetworkResult<List<BinTransferDestination>> {
        return repository.getBinTransferDestinations(plantCode, warehouseCode)
    }
}
