package net.gbs.gbswarehouse.ui.settings

import android.app.Application
import android.util.Patterns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import net.gbs.gbswarehouse.core.network.NetworkMonitor
import net.gbs.gbswarehouse.core.preferences.SettingsPrefs
import javax.inject.Inject


// ── UI State ──────────────────────────────────────────────────────────────────
sealed class SettingsUiState {
    object Idle    : SettingsUiState()
    object Loading : SettingsUiState()
    data class Success(val message: String) : SettingsUiState()
    data class Error(val message: String)   : SettingsUiState()
}

// ── ViewModel ─────────────────────────────────────────────────────────────────
@HiltViewModel
class SettingsViewModel @Inject constructor(
    app: Application,
    private val settingsPrefs: SettingsPrefs,
    private val networkMonitor: NetworkMonitor
) : AndroidViewModel(app) {

    // ── Form state ─────────────────────────────────────────────────────────
    var protocol  by mutableStateOf("http")
    var ip        by mutableStateOf("")
    var port      by mutableStateOf("")

    // ── Validation errors ──────────────────────────────────────────────────
    var ipError   by mutableStateOf<String?>(null)
    var portError by mutableStateOf<String?>(null)

    // ── UI state ───────────────────────────────────────────────────────────
    var uiState   by mutableStateOf<SettingsUiState>(SettingsUiState.Idle)

    init {
        port = settingsPrefs.getPort()
        ip   = settingsPrefs.getIp()
        protocol = settingsPrefs.getProtocol()
    }

    // ── Validation ─────────────────────────────────────────────────────────
    private fun validate(): Boolean {
        var valid = true

        ipError = when {
            ip.isBlank() -> "هذا الحقل مطلوب"
            !Patterns.IP_ADDRESS.matcher(ip.trim()).matches() -> "عنوان IP غير صحيح"
            else -> null
        }
        if (ipError != null) valid = false

        portError = when {
            port.isBlank() -> "هذا الحقل مطلوب"
            port.toIntOrNull() == null -> "يجب أن يكون رقماً"
            port.toInt() !in 1..65535  -> "البورت بين 1 و 65535"
            else -> null
        }
        if (portError != null) valid = false

        return valid
    }

    // ── Save button clicked ────────────────────────────────────────────────
    fun onSaveButtonClicked() {
        if (!validate()) return

        viewModelScope.launch {
            uiState = SettingsUiState.Loading
            val result = testConnection()
            uiState = if (result == null) {
                settingsPrefs.save(protocol, ip.trim(), port.trim())
                SettingsUiState.Success("تم الاتصال بنجاح وحفظ الإعدادات ✓")
            } else {
                SettingsUiState.Error(result)
            }
        }
    }

    // ── API connectivity test ──────────────────────────────────────────────
    suspend fun testConnection(): String? {
        return networkMonitor.testConnection(protocol, ip, port)
    }

    fun resetState() { uiState = SettingsUiState.Idle }
}
