package com.caos.batallanaval.domain.model

data class UserProfile(
    val uid: String = "",
    val captainName: String = "",
    val email: String = "",
    val gamesPlayed: Int = 0,
    val wins: Int = 0,
    val losses: Int = 0,
    val bestScore: Int = 0,
    val dailyScore: Int = 0
) {
    val winRatePercentage: Int
        get() = if (gamesPlayed == 0) 0 else ((wins.toDouble() / gamesPlayed) * 100).toInt()
}

data class MatchRecord(
    val id: String = "",
    val runNumber: Int = 1,
    val won: Boolean = false,
    val score: Int = 0,
    val timestamp: Long = System.currentTimeMillis()
)

data class AppNotification(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val isRead: Boolean = false,
    val roomCode: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

data class DailyChallenge(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val targetProgress: Int = 1,
    val currentProgress: Int = 0,
    val rewardPoints: Int = 200,
    val isClaimed: Boolean = false
) {
    val isCompleted: Boolean
        get() = currentProgress >= targetProgress
}