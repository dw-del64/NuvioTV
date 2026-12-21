package com.nuvio.tv.ui.screens.cast

import com.nuvio.tv.domain.model.PersonDetail
import com.nuvio.tv.domain.model.MetaPreview

sealed interface CastDetailUiState {
    data object Loading : CastDetailUiState
    data class Success(
        val personDetail: PersonDetail,
        val moreLikeThis: List<MetaPreview> = emptyList()
    ) : CastDetailUiState
    data class Error(val message: String) : CastDetailUiState
}
