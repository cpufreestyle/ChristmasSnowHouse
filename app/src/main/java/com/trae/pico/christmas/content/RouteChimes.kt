package com.trae.pico.christmas.content

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.trae.pico.christmas.R

/** Optional short cues: no waiting in the render loop, no retries or streams on replay. */
internal class RouteChimes(context:Context) {
    private val ready=java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val ids=IntArray(4)
    private val pool=runCatching {
        SoundPool.Builder().setMaxStreams(3).setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()).build()
    }.getOrNull()
    init {
        pool?.setOnLoadCompleteListener { _,id,status->if(status==0) ready.add(id) }
        val sounds=intArrayOf(R.raw.whale,R.raw.train,R.raw.bell,R.raw.bridge)
        for(i in sounds.indices)ids[i]=runCatching { pool?.load(context,sounds[i],1)?:0 }.getOrDefault(0)
    }
    fun play(route:StarTarget,bridge:Boolean) {
        val id=ids[if(bridge)3 else route.ordinal]
        if(id !in ready)return
        val pan=when { bridge -> 0f;route==StarTarget.TRAIN -> -.21f;route==StarTarget.BELL -> .21f;else -> 0f }
        val gain=if(bridge).77f else .58f
        pool?.play(id,gain*(1f-pan),gain*(1f+pan),if(bridge)2 else 1,0,1f)
    }
    fun release() { pool?.release();ready.clear() }
}
