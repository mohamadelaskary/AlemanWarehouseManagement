package net.gbs.gbswarehouse.domain.usecase

import net.gbs.gbswarehouse.core.network.NetworkResult
import net.gbs.gbswarehouse.data.remote.dto.request.IssueFinishedGoodsPlasticBodyDto
import net.gbs.gbswarehouse.domain.model.FinishedGoodsPlasticItem
import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class IssueFinishedGoodsPlasticUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke(request: IssueFinishedGoodsPlasticBodyDto): NetworkResult<List<FinishedGoodsPlasticItem>> =
        repository.issueFinishedGoodsPlastic(request)
}
