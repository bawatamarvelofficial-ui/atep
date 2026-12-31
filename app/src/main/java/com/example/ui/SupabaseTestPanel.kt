package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.viewmodel.CampusSyncViewModel

@Composable
fun SupabaseTestPanel(viewModel: CampusSyncViewModel) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Uji Koneksi Supabase", style = MaterialTheme.typography.titleLarge)
        Text("Status: ${viewModel.supabaseStatus}", style = MaterialTheme.typography.bodyMedium)

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email uji") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { viewModel.testLoginAndLoadRooms(email, password) },
            enabled = !viewModel.isSupabaseLoading && email.isNotBlank() && password.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (viewModel.isSupabaseLoading) "Menghubungkan..." else "Login & Muat Ruang")
        }

        if (viewModel.isSupabaseLoading) {
            CircularProgressIndicator()
        }

        Spacer(modifier = Modifier.height(4.dp))

        viewModel.supabaseRooms.forEach { room ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${room.code} — ${room.name}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Status: ${room.status} • Kapasitas: ${room.capacity}")

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.onCheckInRoom(
                                    roomId = room.id,
                                    durationMinutes = 60,
                                    note = "Uji Check-In Android"
                                )
                            },
                            enabled = room.status == "available"
                        ) {
                            Text("Check-In")
                        }

                        OutlinedButton(
                            onClick = { viewModel.onEndRoomSession(room.id) },
                            enabled = room.status == "occupied"
                        ) {
                            Text("End Session")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.onSubmitRoomReport(
                                roomId = room.id,
                                message = "Laporan uji dari Android untuk ${room.code}"
                            )
                        }
                    ) {
                        Text("Flag to Admin")
                    }
                }
            }
        }
    }
}

