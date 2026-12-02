package com.caos.batallanaval.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.caos.batallanaval.data.remote.FirebaseSocialService
import com.caos.batallanaval.domain.model.AppNotification
import com.caos.batallanaval.domain.model.DailyChallenge
import com.caos.batallanaval.domain.model.MatchRecord
import com.caos.batallanaval.domain.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val DarkBg = Color(0xFF090D16)
private val CardBg = Color(0xFF0F172A)
private val BorderBlue = Color(0xFF1E293B)
private val GoldAccent = Color(0xFFF59E0B)
private val SubtleGray = Color(0xFF94A3B8)

class SocialViewModel(
    private val service: FirebaseSocialService = FirebaseSocialService()
) : ViewModel() {
    val currentUserId: String? = FirebaseAuth.getInstance().currentUser?.uid

    val userProfile: StateFlow<UserProfile?> = service.observeUserProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentMatches: StateFlow<List<MatchRecord>> = service.observeRecentMatches()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val globalRanking: StateFlow<List<UserProfile>> = service.observeGlobalLeaderboard()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyRanking: StateFlow<List<UserProfile>> = service.observeDailyLeaderboard()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dailyChallenges: StateFlow<List<DailyChallenge>> = service.observeDailyChallenges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<AppNotification>> = service.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun claimChallenge(challengeId: String) {
        viewModelScope.launch { service.claimDailyChallengeReward(challengeId) }
    }

    fun markAllNotificationsAsRead() {
        viewModelScope.launch { service.markAllNotificationsAsRead() }
    }
}

@Composable
fun ProfileScreen(
    viewModel: SocialViewModel = viewModel(),
    onBack: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val profile by viewModel.userProfile.collectAsState()
    val matches by viewModel.recentMatches.collectAsState()
    val name = profile?.captainName?.ifBlank { "Capitán" } ?: "Invitado"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBg)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                Text("<", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { onBack() }.padding(end = 16.dp))
                Text("Perfil", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
        }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(84.dp).clip(CircleShape).background(Color(0xFF172554))
                ) {
                    Text(name.firstOrNull()?.uppercase() ?: "C", color = GoldAccent, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("${profile?.gamesPlayed ?: 0}", "Partidas", Modifier.weight(1f))
                StatCard("${profile?.wins ?: 0}", "Victorias", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard("${profile?.winRatePercentage ?: 0}%", "Efectividad", Modifier.weight(1f))
                StatCard("${profile?.bestScore ?: 0}", "Mejor puntaje", Modifier.weight(1f))
            }
        }
        item {
            Text("Últimas partidas", color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
        }
        if (matches.isEmpty()) {
            item { Text("Aún no has jugado partidas registradas.", color = SubtleGray, fontSize = 13.sp) }
        } else {
            items(matches) { match ->
                Surface(color = CardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderBlue), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Run #${match.runNumber}", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("${if (match.won) "Victoria" else "Derrota"} - ${match.score} pts", color = SubtleGray, fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Surface(
                color = CardBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, BorderBlue),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { onNavigateToSettings() }
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Ajustes", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("Idioma, sonido y notificaciones", color = SubtleGray, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(color = CardBg, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, BorderBlue), modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, color = SubtleGray, fontSize = 13.sp)
        }
    }
}

@Composable
fun LeaderboardScreen(
    viewModel: SocialViewModel = viewModel(),
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val globalList by viewModel.globalRanking.collectAsState()
    val dailyList by viewModel.dailyRanking.collectAsState()
    val challenges by viewModel.dailyChallenges.collectAsState()

    Column(modifier = Modifier.fillMaxSize().background(DarkBg)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(20.dp)) {
            Text("<", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { onBack() }.padding(end = 16.dp))
            Text("Ranking y Desafíos", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = CardBg,
            contentColor = GoldAccent,
            indicator = { tabPositions -> SecondaryIndicator(Modifier.tabIndicatorOffset(tabPositions[selectedTab]), color = GoldAccent) }
        ) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Global", color = if (selectedTab == 0) GoldAccent else SubtleGray) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Diario", color = if (selectedTab == 1) GoldAccent else SubtleGray) })
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Desafíos", color = if (selectedTab == 2) GoldAccent else SubtleGray) })
        }

        if (selectedTab == 2) {
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                items(challenges) { challenge ->
                    Surface(
                        color = CardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (challenge.isCompleted && !challenge.isClaimed) GoldAccent else BorderBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(challenge.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("+${challenge.rewardPoints} pts", color = GoldAccent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(challenge.description, color = SubtleGray, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { (challenge.currentProgress.toFloat() / challenge.targetProgress.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                color = GoldAccent,
                                trackColor = BorderBlue,
                                modifier = Modifier.fillMaxWidth().height(6.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text("${challenge.currentProgress}/${challenge.targetProgress}", color = SubtleGray, fontSize = 12.sp)
                                if (challenge.isClaimed) {
                                    Text("RECLAMADO", color = Color(0xFF22C55E), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                } else if (challenge.isCompleted) {
                                    Button(
                                        onClick = { viewModel.claimChallenge(challenge.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
                                    ) {
                                        Text("RECLAMAR", color = DarkBg, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val activeList = if (selectedTab == 0) globalList else dailyList
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                itemsIndexed(activeList) { index, player ->
                    val isCurrentUser = player.uid == viewModel.currentUserId
                    val points = if (selectedTab == 0) player.bestScore else player.dailyScore

                    Surface(
                        color = if (isCurrentUser) Color(0xFF172554) else CardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, if (isCurrentUser) GoldAccent else BorderBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                            Text("#${index + 1}", color = if (index < 3 || isCurrentUser) GoldAccent else SubtleGray, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
                            Text(player.captainName.ifBlank { "Capitán" }, color = if (isCurrentUser) GoldAccent else Color.White, fontWeight = if (isCurrentUser) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            Text("$points pts", color = if (isCurrentUser) SubtleGray else Color.White, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    viewModel: SocialViewModel = viewModel(),
    onBack: () -> Unit
) {
    val notifications by viewModel.notifications.collectAsState()

    Column(modifier = Modifier.fillMaxSize().background(DarkBg).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 24.dp)) {
            Text("<", color = Color.White, fontSize = 22.sp, modifier = Modifier.clickable { onBack() }.padding(end = 16.dp))
            Text("Notificaciones", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }

        if (notifications.isNotEmpty()) {
            Text(
                text = "Marcar todas como leídas",
                color = GoldAccent,
                fontSize = 14.sp,
                modifier = Modifier.clickable { viewModel.markAllNotificationsAsRead() }.padding(bottom = 16.dp)
            )
        }

        if (notifications.isEmpty()) {
            Text("No tienes notificaciones nuevas.", color = SubtleGray, fontSize = 14.sp)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(notifications) { item ->
                    Surface(
                        color = CardBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.5.dp, if (!item.isRead) GoldAccent else BorderBlue),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(item.title, color = if (!item.isRead) GoldAccent else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(item.message, color = SubtleGray, fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}