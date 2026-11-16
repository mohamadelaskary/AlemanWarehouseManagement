package net.gbs.gbswarehouse.domain.usecase.issuing

import net.gbs.gbswarehouse.domain.repository.IssuingRepository
import javax.inject.Inject

class GetBlindIssueTypesUseCase @Inject constructor(
    private val repository: IssuingRepository
) {
    suspend operator fun invoke() = repository.getBlindIssueTypes()
}
