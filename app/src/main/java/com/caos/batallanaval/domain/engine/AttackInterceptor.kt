package com.caos.batallanaval.domain.engine

import com.caos.batallanaval.domain.model.*

interface AttackInterceptor {

    fun intercept(
        request: AttackRequest,
        attacker: Player,
        defenderBoard: Board
    ): AttackRequest
}