package com.ejemplo.miapp.ui.orders

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ejemplo.miapp.data.model.OrderResponse
import com.ejemplo.miapp.ui.common.ErrorBanner
import com.ejemplo.miapp.ui.common.formatOrderDateTime
import com.ejemplo.miapp.ui.common.formatPrice

private val TEXT_COLOR = Color(0xFF08060d)
private val MUTED_COLOR = Color(0xFF6b6375)
private val BORDER_COLOR = Color(0xFFe5e4e7)
private val SUCCESS_COLOR = Color(0xFF16a34a)
private val PRIMARY_COLOR = Color(0xFF2563eb)
private val ERROR_COLOR = Color(0xFFb91c1c)

@Composable
fun OrderConfirmedScreen(
    viewModel: OrderDetailViewModel,
    orderId: Long,
    onOpenPayment: (String) -> Unit,
    onBackToCatalog: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(orderId) { viewModel.pollOrder(orderId) }
    LaunchedEffect(uiState.paymentUrl) {
        val url = uiState.paymentUrl ?: return@LaunchedEffect
        viewModel.consumePaymentUrl()
        onOpenPayment(url)
    }

    val order = uiState.order
    when {
        uiState.isLoading && order == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        order == null -> {
            OrderConfirmedError(
                message = uiState.errorMessage ?: "No se pudo cargar la orden.",
                onRetry = { viewModel.pollOrder(orderId) },
                onBackToCatalog = onBackToCatalog
            )
        }

        else -> {
            OrderConfirmedContent(
                order = order,
                errorMessage = uiState.errorMessage,
                isPolling = uiState.isPolling,
                timedOut = uiState.timedOut,
                isRetrying = uiState.isRetrying,
                onRetryStatus = { viewModel.pollOrder(orderId) },
                onRetryPayment = { viewModel.retryPayment(orderId) },
                onBackToCatalog = onBackToCatalog
            )
        }
    }
}

@Composable
private fun OrderConfirmedContent(
    order: OrderResponse,
    errorMessage: String?,
    isPolling: Boolean,
    timedOut: Boolean,
    isRetrying: Boolean,
    onRetryStatus: () -> Unit,
    onRetryPayment: () -> Unit,
    onBackToCatalog: () -> Unit
) {
    val paymentStatus = order.latestPaymentStatus
    val approved = order.status == "CONFIRMED" || paymentStatus == "APPROVED"
    val rejected = paymentStatus == "REJECTED" || paymentStatus == "CANCELLED"
    val cancelled = order.status == "CANCELLED"
    val canRetry = !approved && !cancelled && (rejected || paymentStatus == null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        StatusHeader(
            approved = approved,
            rejected = rejected,
            cancelled = cancelled
        )

        Text(
            text = when {
                approved -> "¡Compra realizada!"
                cancelled -> "Orden cancelada"
                rejected -> "Pago no completado"
                else -> "Pago en proceso"
            },
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = TEXT_COLOR
        )

        Text(
            text = when {
                approved -> "Tu pedido fue confirmado correctamente."
                cancelled -> "El pago no se completó y la orden fue cancelada."
                rejected -> "Mercado Pago rechazó el pago. Podés intentarlo de nuevo."
                else -> "Estamos esperando la confirmación de Mercado Pago."
            },
            fontSize = 14.sp,
            color = MUTED_COLOR,
            textAlign = TextAlign.Center
        )

        errorMessage?.let { ErrorBanner(message = it) }

        Card(
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, BORDER_COLOR),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                InfoRow(label = "Nro. de orden", value = "#${order.id}")
                InfoRow(
                    label = "Fecha",
                    value = formatOrderDateTime(order.createdAt)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Estado", fontSize = 13.sp, color = MUTED_COLOR)
                    OrderStatusBadge(status = order.status)
                }
                paymentStatus?.let { status ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pago", fontSize = 13.sp, color = MUTED_COLOR)
                        OrderStatusBadge(status = status, type = OrderBadgeType.PAYMENT)
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SectionTitle("Productos")
            order.items.forEach { item ->
                OrderItemRow(
                    title = item.productTitle,
                    imageUrl = item.imageUrl,
                    unitPrice = item.unitPrice,
                    quantity = item.quantity,
                    subtotal = item.subtotal
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = BORDER_COLOR
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Total",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = TEXT_COLOR
                )
                Text(
                    text = formatPrice(order.total),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TEXT_COLOR
                )
            }
        }

        order.shipment?.let { shipment ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SectionTitle("Envío")
                OrderStatusBadge(
                    status = shipment.status,
                    type = OrderBadgeType.SHIPMENT
                )
                if (!shipment.trackingCode.isNullOrBlank()) {
                    Text(
                        text = "Seguimiento: ${shipment.trackingCode}",
                        fontSize = 13.sp,
                        color = TEXT_COLOR
                    )
                }
            }
        }

        if (isPolling) {
            Text(
                text = "Actualizando estado...",
                fontSize = 13.sp,
                color = MUTED_COLOR
            )
        } else if ((timedOut || errorMessage != null) && !approved && !rejected) {
            Text(
                text = "La confirmación puede demorar unos minutos. Podés actualizar el estado.",
                fontSize = 13.sp,
                color = MUTED_COLOR,
                textAlign = TextAlign.Center
            )
            OutlinedButton(
                onClick = onRetryStatus,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Actualizar estado")
            }
        }

        if (canRetry) {
            Button(
                onClick = onRetryPayment,
                enabled = !isRetrying,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PRIMARY_COLOR),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isRetrying) "Abriendo pago..." else "Reintentar pago")
            }
        }

        Button(
            onClick = onBackToCatalog,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Volver al catálogo")
        }
    }
}

@Composable
private fun StatusHeader(
    approved: Boolean,
    rejected: Boolean,
    cancelled: Boolean
) {
    val background = when {
        approved -> Color(0xFFdcfce7)
        rejected || cancelled -> Color(0xFFfee2e2)
        else -> Color(0xFFdbeafe)
    }
    val content = when {
        approved -> SUCCESS_COLOR
        rejected || cancelled -> ERROR_COLOR
        else -> PRIMARY_COLOR
    }
    val symbol = when {
        approved -> "✓"
        rejected || cancelled -> "!"
        else -> "…"
    }

    Box(
        modifier = Modifier
            .size(72.dp)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = symbol,
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = content
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 13.sp, color = MUTED_COLOR)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = TEXT_COLOR,
            textAlign = TextAlign.End,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = TEXT_COLOR
    )
}

@Composable
private fun OrderConfirmedError(
    message: String,
    onRetry: () -> Unit,
    onBackToCatalog: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ErrorBanner(message = message)
            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Reintentar")
            }
            TextButton(onClick = onBackToCatalog) {
                Text("Volver al catálogo")
            }
        }
    }
}
