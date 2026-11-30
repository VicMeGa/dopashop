package com.ejemplo.miapp.ui.orders

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ejemplo.miapp.DopapcApplication
import com.ejemplo.miapp.data.model.CreatePaymentSessionRequest
import com.ejemplo.miapp.data.model.OrderResponse
import com.ejemplo.miapp.data.network.ApiErrorParser
import com.ejemplo.miapp.data.network.StoreApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OrderDetailUiState(
    val isLoading: Boolean = true,
    val order: OrderResponse? = null,
    val errorMessage: String? = null,
    val isPolling: Boolean = false,
    val timedOut: Boolean = false,
    val isRetrying: Boolean = false,
    val paymentUrl: String? = null
)

class OrderDetailViewModel(
    application: Application,
    private val apiService: StoreApiService
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        (application as DopapcApplication).container.apiService
    )

    private val _uiState = MutableStateFlow(OrderDetailUiState())
    val uiState: StateFlow<OrderDetailUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun loadOrder(orderId: Long) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, order = null, errorMessage = null, timedOut = false)
            }
            try {
                val order = apiService.getOrderById(orderId)
                _uiState.update { it.copy(isLoading = false, order = order) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ApiErrorParser.message(e, "Error al cargar la orden")
                    )
                }
            }
        }
    }

    fun pollOrder(orderId: Long) {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = it.order == null,
                    errorMessage = null,
                    timedOut = false,
                    isPolling = true
                )
            }
            try {
                repeat(MAX_POLLS) { index ->
                    val order = apiService.getOrderById(orderId)
                    val terminal = isTerminal(order)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            order = order,
                            isPolling = !terminal && index < MAX_POLLS - 1
                        )
                    }
                    if (terminal) return@launch
                    delay(POLL_INTERVAL_MS)
                }
                _uiState.update { it.copy(isPolling = false, timedOut = true) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isPolling = false,
                        errorMessage = ApiErrorParser.message(e, "Error al actualizar la orden")
                    )
                }
            }
        }
    }

    fun retryPayment(orderId: Long) {
        if (_uiState.value.isRetrying) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isRetrying = true, paymentUrl = null, errorMessage = null)
            }
            try {
                val session = apiService.createPaymentSession(
                    id = orderId,
                    request = CreatePaymentSessionRequest(returnUrl(orderId))
                )
                _uiState.update {
                    it.copy(isRetrying = false, paymentUrl = session.paymentUrl)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isRetrying = false,
                        errorMessage = ApiErrorParser.message(e, "Error al abrir la página de pago")
                    )
                }
            }
        }
    }

    fun consumePaymentUrl() {
        _uiState.update { it.copy(paymentUrl = null) }
    }

    private fun returnUrl(orderId: Long) = "dopashop://payment-result/order/$orderId"

    private fun isTerminal(order: OrderResponse): Boolean {
        if (order.status != "PENDING") return true
        val paymentStatus = order.latestPaymentStatus ?: return true
        return paymentStatus in PAYMENT_TERMINAL_STATUSES
    }

    private companion object {
        const val MAX_POLLS = 15
        const val POLL_INTERVAL_MS = 4_000L
        val PAYMENT_TERMINAL_STATUSES = setOf(
            "APPROVED",
            "REJECTED",
            "REFUNDED",
            "CANCELLED"
        )
    }
}
