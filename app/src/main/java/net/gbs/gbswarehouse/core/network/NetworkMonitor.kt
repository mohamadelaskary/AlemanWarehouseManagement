package net.gbs.gbswarehouse.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.gbs.gbswarehouse.core.preferences.SettingsPrefs
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "NetworkMonitor"

@Singleton
class NetworkMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsPrefs: SettingsPrefs
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val _isConnected = MutableStateFlow(true)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    init {
        registerNetworkCallback()
        startPeriodicCheck()
    }

    private fun registerNetworkCallback() {
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            connectivityManager.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch { checkReachability() }
                }

                override fun onLost(network: Network) {
                    _isConnected.value = false
                }
            })
        } catch (e: Exception) {
            Log.e(TAG, "Failed to register network callback", e)
        }
    }

    private fun startPeriodicCheck() {
        scope.launch {
            while (isActive) {
                checkReachability()
                delay(5000) // Check reachability every 5 seconds
            }
        }
    }

    private suspend fun checkReachability() {
        val result = testConnection()
        _isConnected.value = (result == null)
    }

    suspend fun testConnection(
        protocol: String = settingsPrefs.getProtocol(),
        ip: String = settingsPrefs.getIp(),
        port: String = settingsPrefs.getPort()
    ): String? = withContext(Dispatchers.IO) {
        try {
            val baseUrl = if (ip.isNotBlank()) {
                val cleanProtocol = protocol.ifBlank { "http" }
                val cleanIp = ip.trim()
                val cleanPort = port.trim()
                if (cleanPort.isNotBlank()) "$cleanProtocol://$cleanIp:$cleanPort" else "$cleanProtocol://$cleanIp"
            } else {
                settingsPrefs.getBaseUrl().removeSuffix("/")
            }

            val url = "$baseUrl/api/AccountHH/TestConnection"
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _isConnected.value = false
                    return@withContext "خطأ في الخادم: ${response.code}"
                }

                val body = response.body.string()
                Log.d(TAG, "testConnection: $body")
                val json = JSONObject(body)
                val responseStatus = json.getJSONObject("responseStatus")
                val isSuccess = responseStatus.getBoolean("isSuccess")

                if (isSuccess) {
                    _isConnected.value = true
                    null
                } else {
                    _isConnected.value = false
                    responseStatus.optString("StatusMessage", "فشل الاتصال")
                }
            }
        } catch (e: java.net.SocketTimeoutException) {
            Log.e(TAG, "testConnection: timeout", e)
            _isConnected.value = false
            "انتهت مهلة الاتصال - تحقق من عنوان IP والمنفذ وتأكد أن السيرفر يعمل"
        } catch (e: java.net.ConnectException) {
            Log.e(TAG, "testConnection: connect error", e)
            _isConnected.value = false
            "فشل الاتصال: السيرفر غير متاح أو العنوان خطأ"
        } catch (e: Exception) {
            Log.e(TAG, "testConnection error", e)
            _isConnected.value = false
            "تعذّر الاتصال: ${e.localizedMessage ?: "خطأ غير معروف"}"
        }
    }
}
