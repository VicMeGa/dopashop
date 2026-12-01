package com.ejemplo.miapp.ui.checkout

import android.app.Application
import com.ejemplo.miapp.data.model.AddressResponse
import com.ejemplo.miapp.data.model.OrderItemRequest
import com.ejemplo.miapp.data.model.OrderResponse
import com.ejemplo.miapp.data.model.PaymentSessionResponse
import com.ejemplo.miapp.data.network.StoreApiService
import com.ejemplo.miapp.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = mockk<Application>(relaxed = true)
    private val apiService = mockk<StoreApiService>()

    @Test
    fun `load keeps default address`() = runTest {
        coEvery { apiService.getAddresses() } returns listOf(
            address(id = 1L, isDefault = false),
            address(id = 2L, isDefault = true)
        )

        val viewModel = viewModel()
        viewModel.load()

        assertEquals(2L, viewModel.uiState.value.selectedAddressId)
        assertEquals(2, viewModel.uiState.value.addresses.size)
    }

    @Test
    fun `confirm creates order then payment session`() = runTest {
        coEvery { apiService.getAddresses() } returns listOf(address(id = 1L, isDefault = true))
        coEvery { apiService.createOrder(any()) } returns order(id = 7L)
        coEvery { apiService.createPaymentSession(7L, any()) } returns session()

        val viewModel = viewModel()
        viewModel.load()
        viewModel.confirm(listOf(OrderItemRequest(productId = 10L, quantity = 2)))

        val state = viewModel.uiState.value
        assertEquals(7L, state.createdOrderId)
        assertEquals("https://pay.example/session", state.paymentUrl)
        assertNull(state.errorMessage)
        coVerify(exactly = 1) {
            apiService.createOrder(match { it.addressId == 1L && it.items.size == 1 })
        }
        coVerify(exactly = 1) { apiService.createPaymentSession(7L, any()) }
    }

    @Test
    fun `session failure keeps order so payment can be retried`() = runTest {
        coEvery { apiService.getAddresses() } returns listOf(address(id = 1L, isDefault = true))
        coEvery { apiService.createOrder(any()) } returns order(id = 7L)
        coEvery { apiService.createPaymentSession(7L, any()) } throws IOException("sin red")

        val viewModel = viewModel()
        viewModel.load()
        viewModel.confirm(listOf(OrderItemRequest(productId = 10L, quantity = 1)))

        assertEquals(7L, viewModel.uiState.value.createdOrderId)
        assertNull(viewModel.uiState.value.paymentUrl)
        assertNotNull(viewModel.uiState.value.errorMessage)

        coEvery { apiService.createPaymentSession(7L, any()) } returns session()
        viewModel.retryPaymentSession()

        assertEquals("https://pay.example/session", viewModel.uiState.value.paymentUrl)
        coVerify(exactly = 1) { apiService.createOrder(any()) }
    }

    private fun viewModel() = CheckoutViewModel(application, apiService)

    private fun address(id: Long, isDefault: Boolean) = AddressResponse(
        id = id,
        street = "Calle 1",
        city = "Ciudad",
        state = "Estado",
        zipCode = "12345",
        country = "México",
        isDefault = isDefault
    )

    private fun order(id: Long) = OrderResponse(
        id = id,
        status = "PENDING",
        total = 20.0,
        createdAt = "2026-01-01T00:00:00",
        items = emptyList(),
        address = address(id = 1L, isDefault = true),
        paymentMethod = null,
        shipment = null,
        latestPaymentStatus = null
    )

    private fun session() = PaymentSessionResponse(
        token = "token",
        paymentUrl = "https://pay.example/session",
        paymentPath = "/pay.html?token=token",
        expiresAt = null
    )
}
