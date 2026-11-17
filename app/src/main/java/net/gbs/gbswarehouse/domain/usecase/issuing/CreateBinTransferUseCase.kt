package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.CreateBinTransferRequestDto
import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class CreateBinTransferUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke(request: CreateBinTransferRequestDto): NetworkResult<String> {
        return repository.createBinTransfer(request)
    }
}
