package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.data.remote.dto.request.CreateBlindIssueRequestDto
import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class CreateBlindIssueUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke(request: CreateBlindIssueRequestDto) = repository.createBlindIssue(request)
}
