package com.chifahi.mespas

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Relance le compteur quand le téléphone redémarre ou quand l'appli est mise à jour. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        StepService.start(context)
    }
}
