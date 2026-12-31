package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MinutesValidationError
import com.example.data.MinutesValidationResult

@Composable
fun EditGoalDialog(
    currentGoalMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (String) -> MinutesValidationResult,
) {
    var goalInput by rememberSaveable { mutableStateOf(currentGoalMinutes.toString()) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    val errorText = validationError?.let { errorName ->
        stringResource(MinutesValidationError.valueOf(errorName).goalMessageRes)
    }

    fun attemptSave() {
        when (val result = onSave(goalInput)) {
            is MinutesValidationResult.Valid -> validationError = null
            is MinutesValidationResult.Invalid -> validationError = result.error.name
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.goal_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            OutlinedTextField(
                value = goalInput,
                onValueChange = { updated ->
                    goalInput = updated
                    if (validationError != null) {
                        validationError = null
                    }
                },
                label = { Text(stringResource(R.string.goal_dialog_label)) },
                singleLine = true,
                isError = errorText != null,
                supportingText = {
                    Text(
                        text = errorText ?: stringResource(R.string.goal_dialog_hint),
                        modifier = if (errorText != null) Modifier.testTag("goal_dialog_error") else Modifier,
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { attemptSave() },
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_dialog_input"),
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("goal_dialog_cancel"),
            ) {
                Text(stringResource(R.string.goal_dialog_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = { attemptSave() },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("goal_dialog_save"),
            ) {
                Text(stringResource(R.string.goal_dialog_save))
            }
        },
    )
}

@Composable
fun ClearAllConfirmDialog(
    onDismiss: () -> Unit,
    onConfirmClear: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = stringResource(R.string.clear_all_dialog_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        },
        text = {
            Text(
                text = stringResource(R.string.clear_all_dialog_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_all_cancel_button"),
            ) {
                Text(stringResource(R.string.clear_all_cancel))
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmClear,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("clear_all_confirm_button"),
            ) {
                Text(stringResource(R.string.clear_all_confirm))
            }
        },
    )
}
