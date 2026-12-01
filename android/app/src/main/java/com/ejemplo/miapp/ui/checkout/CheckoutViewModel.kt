package com.ejemplo.miapp.ui.checkout

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ejemplo.miapp.DopapcApplication
import com.ejemplo.miapp.data.model.AddressResponse
import com.ejemplo.miapp.data.model.CreateOrderRequest
import com.ejemplo.miapp.data.model.CreatePaymentSessionRequest
import com.ejemplo.miapp.data.model.OrderItemRequest
import com.ejemplo.miapp.data.network.ApiErrorParser
import com.ejemplo.miapp.data.network.StoreApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CheckoutUiState(
    val isLoading: Boolean = true,
    val addresses: List<AddressResponse> = emptyList(),
    val selectedAddressId: Long? = null,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val createdOrderId: Long? = null,
    val paymentUrl: String? = null
)

class CheckoutViewModel(
    application: Application,
    private val apiService: StoreApiService
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        (application as DopapcApplication).container.apiService
    )

    private val _uiState = MutableStateFlow(CheckoutUiState())
    val uiState: StateFlow<CheckoutUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun load() {
        if (_uiState.value.isSubmitting) return
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val addresses = apiService.getAddresses()
                _uiState.update { state ->
                    val addressId = state.selectedAddressId
                        ?.takeIf { id -> addresses.any { it.id == id } }
                        ?: addresses.firstOrNull { it.isDefault }?.id
                        ?: addresses.firstOrNull()?.id
                    val selectionChanged = addressId != state.selectedAddressId
                    state.copy(
                        isLoading = false,
                        addresses = addresses,
                        selectedAddressId = addressId,
                        createdOrderId = if (selectionChanged) null else state.createdOrderId,
                        paymentUrl = if (selectionChanged) null else state.paymentUrl
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ApiErrorParser.message(e, "Error al cargar las direcciones")
                    )
                }
            }
        }
    }

    fun selectAddress(id: Long) {
        _uiState.update { state ->
            if (state.selectedAddressId == id) return@update state
            state.copy(
                selectedAddressId = id,
                createdOrderId = null,
                paymentUrl = null,
                errorMessage = null
            )
        }
    }

    fun confirm(items: List<OrderItemRequest>) {
        val current = _uiState.value
        if (current.isSubmitting) return
        if (current.createdOrderId != null) {
            retryPaymentSession()
            return
        }

        val addressId = current.selectedAddressId
        if (addressId == null || items.isEmpty()) {
            _uiState.update {
                it.copy(errorMessage = "Seleccioná una dirección y agregá productos.")
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmitting = true,
                    errorMessage = null,
                    createdOrderId = null,
                    paymentUrl = null
                )
            }
            val order = try {
                apiService.createOrder(CreateOrderRequest(addressId = addressId, items = items))
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = ApiErrorParser.message(e, "Error al confirmar la compra")
                    )
                }
                return@launch
            }
            openPaymentSession(order.id)
        }
    }

    fun retryPaymentSession() {
        val orderId = _uiState.value.createdOrderId ?: return
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch { openPaymentSession(orderId) }
    }

    fun consumePaymentUrl() {
        _uiState.update { it.copy(paymentUrl = null) }
    }

    private suspend fun openPaymentSession(orderId: Long) {
        _uiState.update {
            it.copy(
                isSubmitting = true,
                createdOrderId = orderId,
                paymentUrl = null,
                errorMessage = null
            )
        }
        try {
            val session = apiService.createPaymentSession(
                id = orderId,
                request = CreatePaymentSessionRequest(returnUrl(orderId))
            )
            _uiState.update { it.copy(isSubmitting = false, paymentUrl = session.paymentUrl) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _uiState.update {
                it.copy(
                    isSubmitting = false,
                    errorMessage = ApiErrorParser.message(e, "Error al abrir la página de pago")
                )
            }
        }
    }

    private fun returnUrl(orderId: Long) = "dopashop://payment-result/order/$orderId"
}
