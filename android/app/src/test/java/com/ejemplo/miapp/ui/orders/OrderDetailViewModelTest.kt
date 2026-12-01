package com.ejemplo.miapp.ui.orders

import android.app.Application
import com.ejemplo.miapp.data.model.AddressResponse
import com.ejemplo.miapp.data.model.OrderResponse
import com.ejemplo.miapp.data.model.PaymentSessionResponse
import com.ejemplo.miapp.data.network.StoreApiService
import com.ejemplo.miapp.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OrderDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = mockk<Application>(relaxed = true)
    private val apiService = mockk<StoreApiService>()

    @Test
    fun `poll stops when payment is approved`() = runTest {
        coEvery { apiService.getOrderById(7L) } returnsMany listOf(
            order(status = "PENDING", paymentStatus = "PENDING"),
            order(status = "CONFIRMED", paymentStatus = "APPROVED")
        )

        val viewModel = viewModel()
        viewModel.pollOrder(7L)
        advanceUntilIdle()

        assertEquals("CONFIRMED", viewModel.uiState.value.order?.status)
        assertEquals("APPROVED", viewModel.uiState.value.order?.latestPaymentStatus)
        assertFalse(viewModel.uiState.value.isPolling)
        assertFalse(viewModel.uiState.value.timedOut)
    }

    @Test
    fun `retry payment creates a new session`() = runTest {
        coEvery { apiService.createPaymentSession(7L, any()) } returns PaymentSessionResponse(
            token = "token",
            paymentUrl = "https://pay.example/retry",
            paymentPath = "/pay.html?token=token",
            expiresAt = null
        )

        val viewModel = viewModel()
        viewModel.retryPayment(7L)
        advanceUntilIdle()

        assertEquals("https://pay.example/retry", viewModel.uiState.value.paymentUrl)
        assertEquals(false, viewModel.uiState.value.isRetrying)
        assertNull(viewModel.uiState.value.errorMessage)
    }

    private fun viewModel() = OrderDetailViewModel(application, apiService)

    private fun order(status: String, paymentStatus: String?) = OrderResponse(
        id = 7L,
        status = status,
        total = 20.0,
        createdAt = "2026-01-01T00:00:00",
        items = emptyList(),
        address = AddressResponse(
            id = 1L,
            street = "Calle 1",
            city = "Ciudad",
            state = "Estado",
            zipCode = "12345",
            country = "México",
            isDefault = true
        ),
        paymentMethod = null,
        shipment = null,
        latestPaymentStatus = paymentStatus
    )
}
