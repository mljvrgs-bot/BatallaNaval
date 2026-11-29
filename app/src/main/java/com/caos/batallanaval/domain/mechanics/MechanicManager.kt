package com.caos.batallanaval.domain.mechanics

import com.caos.batallanaval.domain.model.*
import kotlin.random.Random

class MechanicManager(
    private val random: Random = Random.Default,
    private val newLife: NewLifeMechanic = NewLifeMechanic(),
    private val reinforcement: ReinforcementMechanic = ReinforcementMechanic(),
    private val radar: RadarMechanic = RadarMechanic(),
    private val repair: RepairMechanic = RepairMechanic(),
    private val doubleTurn: DoubleTurnMechanic = DoubleTurnMechanic()
) {
    fun selectMechanics(): List<SpecialMechanicType> =
        SpecialMechanicType.entries.shuffled(random).take(3)

    fun getRandomMechanics(): List<SpecialMechanic> =
        selectMechanics().map { SpecialMechanic(type = it) }

    fun execute(state: GameState, action: GameAction.ActivateMechanic): GameActionResult {
        if (state.isGameOver) return failure(state, GameError.GAME_ALREADY_FINISHED)
        val player = state.getPlayer(action.playerId)
            ?: return failure(state, GameError.INVALID_PLAYER)
        if (!state.hasMechanic(action.mechanic))
            return failure(state, GameError.MECHANIC_UNAVAILABLE)
        if (player.hasUsedMechanic(action.mechanic))
            return failure(state, GameError.MECHANIC_ALREADY_USED)
        if (action.mechanic == SpecialMechanicType.NEW_LIFE)
            return newLife.activate(state, action.playerId)
        if (state.phase != GamePhase.BATTLE)
            return failure(state, GameError.INVALID_PHASE)
        if (!state.isTurnOf(action.playerId))
            return failure(state, GameError.INVALID_TURN)

        val updated = when (action.mechanic) {
            SpecialMechanicType.REINFORCEMENT -> reinforcement.apply(state, player)
            SpecialMechanicType.RADAR -> radar.apply(state, player, action.target)
            SpecialMechanicType.REPAIR -> repair.apply(state, player, action.shipId, action.target)
            SpecialMechanicType.DOUBLE_TURN -> doubleTurn.apply(state, player)
            SpecialMechanicType.NEW_LIFE -> null
        } ?: return failure(state, GameError.INVALID_MECHANIC_TARGET)
        val updatedPlayer = checkNotNull(updated.getPlayer(player.id))
        val finalState = updated.updatePlayer(updatedPlayer.copy(
            usedMechanics = updatedPlayer.usedMechanics + action.mechanic
        ))
        return GameActionResult.Success(finalState, listOf(GameEvent(
            type = GameEventType.MECHANIC_ACTIVATED,
            playerId = player.id,
            coordinate = action.target,
            shipId = action.shipId,
            mechanic = action.mechanic
        )))
    }

    private fun failure(state: GameState, error: GameError) =
        GameActionResult.Failure(state, error)
}
