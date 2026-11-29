package com.chifahi.mespas

import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** Page demandée par Health Connect : explique pourquoi l'appli lit les pas. */
class RationaleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val t = TextView(this)
        t.setPadding(48, 96, 48, 48)
        t.textSize = 18f
        t.text = "Mes Pas lit seulement le nombre de pas enregistrés dans Health Connect " +
            "(par exemple par Fitbit ou le téléphone), pour les comparer avec ses propres pas.\n\n" +
            "Rien n'est envoyé sur Internet. Les données restent dans le téléphone, " +
            "sauf si vous faites vous-même une sauvegarde dans Google Drive."
        setContentView(t)
    }
}
