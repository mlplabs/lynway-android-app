package org.lynway.wms.feature.details.container

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.lynway.wms.core.ui.components.AppButton
import org.lynway.wms.core.ui.components.ScanTextField

@Composable
fun CreateContainerDialog(
    name: String,
    isCreating: Boolean,
    onNameChange: (String) -> Unit,
    onScanClick: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый контейнер") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Укажите название или отсканируйте этикетку (можно оставить пустым для автоимени).",
                    style = MaterialTheme.typography.bodySmall
                )
                ScanTextField(
                    value = name,
                    onValueChange = onNameChange,
                    label = "Название / ШК тары",
                    onScanClick = onScanClick
                )
            }
        },
        confirmButton = {
            AppButton(
                enabled = !isCreating,
                onClick = onConfirm
            ) {
                Text(if (isCreating) "Создание..." else "Создать")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isCreating,
                onClick = onDismiss
            ) {
                Text("Отмена")
            }
        }
    )
}
