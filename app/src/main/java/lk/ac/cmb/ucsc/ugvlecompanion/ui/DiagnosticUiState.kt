package lk.ac.cmb.ucsc.ugvlecompanion.ui

import lk.ac.cmb.ucsc.ugvlecompanion.data.model.DiagnosticReport

data class DiagnosticUiState(
    val username: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val inputError: String? = null,
    val report: DiagnosticReport = DiagnosticReport()
)
