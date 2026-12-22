package pro.fazeclan.river.foundyou.event

import net.minecraft.server.level.ServerPlayer
import pro.fazeclan.river.foundyou.game.FoundYouGame
import pro.fazeclan.river.foundyou.role.Role

class GamePlayerEliminationEvent(
    game: FoundYouGame,
    player: ServerPlayer,
    role: Role,
    val eliminator: ServerPlayer,
    val eliminatorRole: Role
) : GamePlayerDeathEvent(game, player, role)
