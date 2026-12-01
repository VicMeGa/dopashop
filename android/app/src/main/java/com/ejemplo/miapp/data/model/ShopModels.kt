package com.ejemplo.miapp.data.model

data class AddressResponse(
    val id: Long,
    val street: String,
    val city: String,
    val state: String,
    val zipCode: String,
    val country: String,
    val isDefault: Boolean
)

data class AddressRequest(
    val street: String,
    val city: String,
    val state: String,
    val zipCode: String,
    val country: String,
    val isDefault: Boolean
)

data class PaymentMethodResponse(
    val id: Long,
    val alias: String,
    val cardLastFour: String,
    val cardBrand: String
)

data class SavedCardResponse(
    val id: Long,
    val mpCardId: String?,
    val alias: String?,
    val cardLastFour: String,
    val cardBrand: String,
    val paymentTypeId: String?,
    val expirationMonth: Int?,
    val expirationYear: Int?
)

data class SavedCardsResponse(
    val customerId: String?,
    val cards: List<SavedCardResponse> = emptyList()
)

data class CreatePaymentSessionRequest(
    val returnUrl: String
)

data class PaymentSessionResponse(
    val token: String,
    val paymentUrl: String,
    val paymentPath: String?,
    val expiresAt: String?
)

data class OrderItemRequest(
    val productId: Long,
    val quantity: Int
)

data class CreateOrderRequest(
    val addressId: Long,
    val items: List<OrderItemRequest>
)

data class OrderItemResponse(
    val productId: Long,
    val imageUrl: String?,
    val productTitle: String,
    val unitPrice: Double,
    val quantity: Int,
    val subtotal: Double
)

data class ShipmentResponse(
    val id: Long,
    val status: String,
    val trackingCode: String?,
    val updatedAt: String?
)

data class OrderResponse(
    val id: Long,
    val status: String,
    val total: Double,
    val createdAt: String,
    val items: List<OrderItemResponse>,
    val address: AddressResponse,
    val paymentMethod: PaymentMethodResponse?,
    val shipment: ShipmentResponse?,
    val latestPaymentStatus: String?
)
