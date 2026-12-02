package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caos.batallanaval.R
import com.caos.batallanaval.viewmodel.AuthViewModel
import com.caos.batallanaval.viewmodel.SettingsViewModel

private val DarkBg = Color(0xFF090D16)
private val CardBg = Color(0xFF0F172A)
private val BorderBlue = Color(0xFF1E293B)
private val GoldAccent = Color(0xFFF59E0B)
private val SubtleGray = Color(0xFF94A3B8)

@Composable
fun SettingsScreen(
    settingsViewModel: SettingsViewModel = viewModel(),
    authViewModel: AuthViewModel,
    onBack: () -> Unit,
    onLogoutSuccess: () -> Unit
) {
    val state by settingsViewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 28.dp)
        ) {
            Text(
                text = "<",
                color = Color.White,
                fontSize = 22.sp,
                modifier = Modifier
                    .clickable { onBack() }
                    .padding(end = 16.dp)
            )
            Text(
                text = stringResource(R.string.settings_title),
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Text(
            text = stringResource(R.string.settings_language),
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LanguageCard(
                title = "Español",
                code = "ES",
                selected = state.languageCode == "es",
                onClick = { settingsViewModel.setLanguage("es") },
                modifier = Modifier.weight(1f)
            )
            LanguageCard(
                title = "English",
                code = "EN",
                selected = state.languageCode == "en",
                onClick = { settingsViewModel.setLanguage("en") },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_in_app_notifications),
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = state.notificationsEnabled,
                onCheckedChange = { settingsViewModel.toggleNotifications(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DarkBg,
                    checkedTrackColor = GoldAccent
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_sound),
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = state.soundEnabled,
                onCheckedChange = { settingsViewModel.toggleSound(it) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = DarkBg,
                    checkedTrackColor = GoldAccent
                )
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Surface(
            color = CardBg,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, BorderBlue),
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    authViewModel.logout()
                    onLogoutSuccess()
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_logout),
                    color = Color(0xFFEF4444),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun LanguageCard(
    title: String,
    code: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = CardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) GoldAccent else BorderBlue),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                color = if (selected) GoldAccent else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = code,
                color = SubtleGray,
                fontSize = 12.sp
            )
        }
    }
}