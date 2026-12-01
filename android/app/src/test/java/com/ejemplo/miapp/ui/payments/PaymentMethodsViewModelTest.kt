package com.ejemplo.miapp.ui.payments

import android.app.Application
import com.ejemplo.miapp.data.model.PaymentSessionResponse
import com.ejemplo.miapp.data.model.SavedCardResponse
import com.ejemplo.miapp.data.model.SavedCardsResponse
import com.ejemplo.miapp.data.network.StoreApiService
import com.ejemplo.miapp.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

@OptIn(ExperimentalCoroutinesApi::class)
class PaymentMethodsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val application = mockk<Application>(relaxed = true)
    private val apiService = mockk<StoreApiService>()

    @Test
    fun `load fills saved cards`() = runTest {
        coEvery { apiService.getPaymentMethods() } returns SavedCardsResponse(
            customerId = "customer-1",
            cards = listOf(card(id = 3L))
        )

        val viewModel = viewModel()
        viewModel.load()

        assertEquals("customer-1", viewModel.uiState.value.customerId)
        assertEquals(listOf(3L), viewModel.uiState.value.cards.map { it.id })
    }

    @Test
    fun `startAddCard opens card setup session`() = runTest {
        coEvery { apiService.createCardSession(any()) } returns PaymentSessionResponse(
            token = "token",
            paymentUrl = "https://pay.example/cards",
            paymentPath = "/pay.html?token=token",
            expiresAt = null
        )

        val viewModel = viewModel()
        viewModel.startAddCard()

        assertEquals("https://pay.example/cards", viewModel.uiState.value.cardSetupUrl)
        assertEquals(false, viewModel.uiState.value.isOpening)
    }

    @Test
    fun `delete removes card and reloads list`() = runTest {
        coEvery { apiService.getPaymentMethods() } returns SavedCardsResponse(
            customerId = "customer-1",
            cards = listOf(card(id = 3L))
        )
        coEvery { apiService.deletePaymentMethod(3L) } returns Response.success(Unit)

        val viewModel = viewModel()
        viewModel.load()
        viewModel.delete(3L)

        assertNull(viewModel.uiState.value.deletingId)
        assertNull(viewModel.uiState.value.errorMessage)
        coVerify(exactly = 2) { apiService.getPaymentMethods() }
    }

    private fun viewModel() = PaymentMethodsViewModel(application, apiService)

    private fun card(id: Long) = SavedCardResponse(
        id = id,
        mpCardId = "mp-$id",
        alias = "Mi tarjeta",
        cardLastFour = "0366",
        cardBrand = "master",
        paymentTypeId = "credit_card",
        expirationMonth = 11,
        expirationYear = 2030
    )
}
