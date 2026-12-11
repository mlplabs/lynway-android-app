package org.lynway.wms.feature.details.item.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.lynway.wms.core.network.ItemStockLocationDto
import org.lynway.wms.core.ui.components.AppButton

@Composable
fun DispatchItemDialog(
    balance: ItemStockLocationDto,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var dispatchQtyInput by remember(balance) { mutableStateOf("1") }
    val parsedQty = dispatchQtyInput.toIntOrNull() ?: 0
    val isQtyValid = parsedQty in 1..balance.quantity
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Списание в отгрузку") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Доступно на месте: ${balance.quantity} шт.",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = dispatchQtyInput,
                    onValueChange = { dispatchQtyInput = it.filter(Char::isDigit) },
                    singleLine = true,
                    label = { Text("Количество к списанию") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    trailingIcon = {
                        TextButton(onClick = { dispatchQtyInput = balance.quantity.toString() }) {
                            Text("Всё")
                        }
                    }
                )
            }
        },
        confirmButton = {
            AppButton(
                enabled = isQtyValid,
                onClick = { onConfirm(parsedQty) }
            ) {
                Text("Списать")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}