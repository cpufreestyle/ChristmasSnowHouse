package com.trae.pico.christmas.content

/** One source of truth for the world-space preview, release and deferred landing. */
internal class Starway {
    companion object {
        const val OFFSET=.74f
        const val DEPTH=1.6f
        // Side targets need ~12cm of hand travel, not a reach across the room.
        fun error(route:StarTarget,lateral:Float):Float {
            val x=when(route) {
                StarTarget.TRAIN -> -OFFSET
                StarTarget.BELL -> OFFSET
                StarTarget.WHALE -> 0f
            }
            return x-lateral*6f
        }
    }
    val round=WhaleRound()
    val routes=StarRoutes()
    val score get()=round.score+routes.totalBonus
    private val pending=arrayOfNulls<StarTarget>(2)
    fun release(hand:Int, now:Float, distance:Float, lift:Float, forward:Float, lateral:Float):WhaleRound.Throw? {
        if(!lateral.isFinite() || !distance.isFinite() || !lift.isFinite() || !forward.isFinite()) {
            round.drop(hand)
            return null
        }
        val route=routes.choose(lateral)
        val accepted=round.release(hand,now,distance,lift,forward,error(route,lateral),false)?:return null
        pending[hand]=route
        return accepted
    }
    fun advance(now:Float,receive:(WhaleRound.Award,StarTarget,StarRoutes.Reward?)->Unit):Boolean =
        round.advance(now) { award ->
            val hand=award.star.hand
            val target=checkNotNull(pending[hand])
            pending[hand]=null
            val reward=if(award.star.hit) routes.hit(target,award.star.twin) else {
                routes.miss()
                null
            }
            receive(award,target,reward)
        }
}
