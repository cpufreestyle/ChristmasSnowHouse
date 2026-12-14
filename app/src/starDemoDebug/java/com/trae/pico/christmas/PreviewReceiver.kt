package com.trae.pico.christmas

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.trae.pico.christmas.content.demo.previewEvents

class PreviewReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key=intent.getIntExtra("key",0)
        if(key in 1..3){
            previewEvents.offer(key)
            resultCode=key
        }
    }
}
