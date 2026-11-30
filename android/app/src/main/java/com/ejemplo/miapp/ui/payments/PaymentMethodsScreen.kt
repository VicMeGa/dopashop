package com.ejemplo.miapp.ui.payments

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ejemplo.miapp.data.model.SavedCardResponse
import com.ejemplo.miapp.ui.common.ErrorBanner

@Composable
fun PaymentMethodsScreen(
    viewModel: PaymentMethodsViewModel,
    onOpenPayment: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var cardToDelete by remember { mutableStateOf<SavedCardResponse?>(null) }

    LaunchedEffect(Unit) {
        viewModel.load()
    }

    LaunchedEffect(uiState.cardSetupUrl) {
        val url = uiState.cardSetupUrl ?: return@LaunchedEffect
        viewModel.consumeCardSetupUrl()
        onOpenPayment(url)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mis tarjetas",
                modifier = Modifier.weight(1f),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF08060d)
            )
            Button(
                onClick = viewModel::startAddCard,
                enabled = !uiState.isLoading && !uiState.isOpening,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563eb),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = if (uiState.isOpening) "Abriendo..." else "Agregar tarjeta",
                    fontSize = 14.sp
                )
            }
        }

        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFF2563eb))
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                uiState.errorMessage?.let { message ->
                    ErrorBanner(message)
                    TextButton(
                        onClick = viewModel::load,
                        colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFF2563eb))
                    ) {
                        Text("Reintentar")
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                if (uiState.cards.isEmpty() && uiState.errorMessage == null) {
                    Text(
                        text = "No tenés tarjetas guardadas.",
                        fontSize = 14.sp,
                        color = Color(0xFF6b6375)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                uiState.cards.forEach { card ->
                    SavedCardRow(
                        card = card,
                        deleting = uiState.deletingId == card.id,
                        onDelete = { cardToDelete = card }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    cardToDelete?.let { card ->
        AlertDialog(
            onDismissRequest = { cardToDelete = null },
            title = { Text("Eliminar tarjeta") },
            text = {
                Text(
                    "¿Eliminar ${card.alias?.takeIf { it.isNotBlank() } ?: card.cardBrand} " +
                        "terminada en ${card.cardLastFour}?"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(card.id)
                        cardToDelete = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFe74c3c))
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { cardToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun SavedCardRow(
    card: SavedCardResponse,
    deleting: Boolean,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFe5e4e7))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = card.cardBrand,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF6b6375)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = card.alias?.takeIf { it.isNotBlank() } ?: "Tarjeta",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF08060d)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "•••• ${card.cardLastFour}",
                    fontSize = 14.sp,
                    color = Color(0xFF6b6375)
                )
                if (card.expirationMonth != null && card.expirationYear != null) {
                    Text(
                        text = "Vence ${card.expirationMonth.toString().padStart(2, '0')}/" +
                            card.expirationYear.toString().takeLast(2),
                        fontSize = 12.sp,
                        color = Color(0xFF6b6375)
                    )
                }
            }
            TextButton(
                onClick = onDelete,
                enabled = !deleting,
                colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFe74c3c))
            ) {
                Text(if (deleting) "Eliminando..." else "Eliminar")
            }
        }
    }
}
