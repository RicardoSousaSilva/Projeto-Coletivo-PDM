package pt.ubi.pdm.projeto

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

// Guarda a escolha (claro, escuro ou sistema) e aplica-a à app
object Tema {
    const val CLARO = "claro"
    const val ESCURO = "escuro"
    const val SISTEMA = "sistema"

    private const val PREFS = "definicoes"
    private const val CHAVE = "tema"

    fun guardado(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CHAVE, SISTEMA) ?: SISTEMA

    fun aplicar(modo: String) {
        AppCompatDelegate.setDefaultNightMode(
            when (modo) {
                CLARO -> AppCompatDelegate.MODE_NIGHT_NO
                ESCURO -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )
    }

    fun escolher(ctx: Context, modo: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(CHAVE, modo).apply()
        aplicar(modo)   // se o modo mudar, o Android recria o ecrã sozinho
    }

    fun aplicarGuardado(ctx: Context) = aplicar(guardado(ctx))
}