package com.cartoonplayer.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SetupScreen(
    folderChosen: Boolean,
    onPickFolder: () -> Unit,
    onSetPin: (String) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val pinOk = pin.length >= 4 && pin == confirm

    Column(
        Modifier.fillMaxSize().background(Background).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Cartoon Player", fontSize = 40.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        Column(
            Modifier.widthIn(max = 520.dp).padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!folderChosen) {
                Text(
                    "Step 1 of 2\nChoose the folder that holds your cartoons.\n\n" +
                        "Each show is a folder. Seasons are folders inside it, with the videos inside.\n" +
                        "Put them in a folder such as CARTOONS (Android won't allow the very top of a storage).",
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = onPickFolder, modifier = Modifier.height(64.dp).fillMaxWidth()) {
                    Text("Choose cartoons folder", fontSize = 20.sp)
                }
            } else {
                Text(
                    "Step 2 of 2\nSet a parent PIN (at least 4 digits). You need it to leave the app or change settings.",
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { pin = it.filter(Char::isDigit).take(8) },
                    label = { Text("PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it.filter(Char::isDigit).take(8) },
                    label = { Text("Repeat PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onSetPin(pin) },
                    enabled = pinOk,
                    modifier = Modifier.height(64.dp).fillMaxWidth(),
                ) { Text("Finish", fontSize = 20.sp) }
            }
        }
    }
}

@Composable
fun PinDialog(onDismiss: () -> Unit, onCheck: (String) -> Boolean, onSuccess: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parent PIN") },
        text = {
            OutlinedTextField(
                value = pin,
                onValueChange = {
                    pin = it.filter(Char::isDigit).take(8)
                    wrong = false
                },
                singleLine = true,
                isError = wrong,
                supportingText = { if (wrong) Text("Wrong PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                if (onCheck(pin)) onSuccess() else {
                    wrong = true
                    pin = ""
                }
            }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ParentMenu(
    kidsLock: Boolean,
    onRescan: () -> Unit,
    onChangeFolder: () -> Unit,
    onToggleLock: () -> Unit,
    onExitApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Parent menu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { onRescan(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text("Rescan cartoons") }
                OutlinedButton(onClick = { onChangeFolder(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text("Change folder") }
                OutlinedButton(onClick = onToggleLock, modifier = Modifier.fillMaxWidth()) {
                    Text(if (kidsLock) "Kids lock: ON (tap to turn off)" else "Kids lock: OFF (tap to turn on)")
                }
                Button(onClick = onExitApp, modifier = Modifier.fillMaxWidth()) { Text("Exit app") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
