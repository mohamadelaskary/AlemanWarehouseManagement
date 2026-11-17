package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.domain.model.BinTransferStock
import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class GetBinTransferStockUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke(storageBinCode: String): NetworkResult<List<BinTransferStock>> {
        return repository.getBinTransferStock(storageBinCode)
    }
}
