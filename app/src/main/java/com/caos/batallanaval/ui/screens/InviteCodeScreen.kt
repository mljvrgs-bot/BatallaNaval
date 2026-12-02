package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caos.batallanaval.viewmodel.LobbyViewModel

@Composable
fun InviteCodeScreen(
    viewModel: LobbyViewModel = viewModel(),
    onConnected: () -> Unit
) {
    var inputCode by remember { mutableStateOf("") }
    val generatedCode by viewModel.roomCode.collectAsState()
    val isWaiting by viewModel.isWaitingOpponent.collectAsState()
    val isMatchReady by viewModel.isMatchReady.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()

    LaunchedEffect(isMatchReady) {
        if (isMatchReady) {
            onConnected()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF090D16))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "SALA DE ESPERA ONLINE",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF38BDF8)
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (isWaiting && generatedCode.isNotBlank()) {
            Surface(
                color = Color(0xFF0F172A),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text("CÓDIGO DE TU SALA", color = Color(0xFF94A3B8), fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = generatedCode,
                        color = Color(0xFFF59E0B),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 6.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    CircularProgressIndicator(color = Color(0xFF38BDF8), modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Esperando a que se una el oponente...",
                        color = Color.White,
                        fontSize = 14.sp
                    )
                }
            }
        } else {
            Button(
                onClick = { viewModel.createNewRoom() },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text(
                    text = if (isLoading) "CREANDO SALA..." else "CREAR SALA NUEVA",
                    color = Color(0xFF090D16),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text("— O ÚNETE CON UN CÓDIGO —", color = Color(0xFF94A3B8), fontSize = 12.sp)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = inputCode,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) inputCode = it },
                label = { Text("Código de 6 dígitos", color = Color(0xFF94A3B8)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF38BDF8),
                    unfocusedBorderColor = Color(0xFF1E293B)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = { viewModel.joinExistingRoom(inputCode) },
                enabled = inputCode.length == 6 && !isLoading,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                Text("UNIRSE A SALA", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        errorMessage?.let { error ->
            Spacer(modifier = Modifier.height(16.dp))
            Text(text = error, color = Color(0xFFEF4444), fontSize = 13.sp)
        }
    }
}