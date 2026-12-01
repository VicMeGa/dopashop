package com.ejemplo.miapp.ui.payments

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ejemplo.miapp.DopapcApplication
import com.ejemplo.miapp.data.model.CreatePaymentSessionRequest
import com.ejemplo.miapp.data.model.SavedCardResponse
import com.ejemplo.miapp.data.network.ApiErrorParser
import com.ejemplo.miapp.data.network.StoreApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class PaymentMethodsUiState(
    val isLoading: Boolean = false,
    val cards: List<SavedCardResponse> = emptyList(),
    val customerId: String? = null,
    val deletingId: Long? = null,
    val isOpening: Boolean = false,
    val cardSetupUrl: String? = null,
    val errorMessage: String? = null
)

class PaymentMethodsViewModel(
    application: Application,
    private val apiService: StoreApiService
) : AndroidViewModel(application) {
    constructor(application: Application) : this(
        application,
        (application as DopapcApplication).container.apiService
    )

    private val _uiState = MutableStateFlow(PaymentMethodsUiState())
    val uiState: StateFlow<PaymentMethodsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val response = apiService.getPaymentMethods()
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        cards = response.cards,
                        customerId = response.customerId
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = ApiErrorParser.message(e, "Error al cargar las tarjetas")
                    )
                }
            }
        }
    }

    fun startAddCard() {
        if (_uiState.value.isOpening) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isOpening = true, cardSetupUrl = null, errorMessage = null)
            }
            try {
                val session = apiService.createCardSession(
                    CreatePaymentSessionRequest("dopashop://payment-result/cards")
                )
                _uiState.update { it.copy(isOpening = false, cardSetupUrl = session.paymentUrl) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        isOpening = false,
                        errorMessage = ApiErrorParser.message(e, "Error al abrir el formulario de tarjeta")
                    )
                }
            }
        }
    }

    fun consumeCardSetupUrl() {
        _uiState.update { it.copy(cardSetupUrl = null) }
    }

    fun delete(id: Long) {
        if (_uiState.value.deletingId != null) return
        viewModelScope.launch {
            _uiState.update { it.copy(deletingId = id, errorMessage = null) }
            try {
                val response = apiService.deletePaymentMethod(id)
                if (!response.isSuccessful) throw HttpException(response)
                _uiState.update { it.copy(deletingId = null) }
                load()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _uiState.update {
                    it.copy(
                        deletingId = null,
                        errorMessage = ApiErrorParser.message(e, "Error al eliminar la tarjeta")
                    )
                }
            }
        }
    }
}
