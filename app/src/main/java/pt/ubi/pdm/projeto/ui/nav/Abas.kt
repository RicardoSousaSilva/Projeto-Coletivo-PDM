package pt.ubi.pdm.projeto.ui.nav

import android.annotation.SuppressLint
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.navigation.NavController
import androidx.navigation.navOptions
import pt.ubi.pdm.projeto.R
import kotlin.math.abs

// Ordem das abas, da esquerda para a direita.
// Para acrescentar uma aba: juntar aqui o id do destino e um item com o MESMO id em menu_abas.xml.
object Abas {
    val ordem = listOf(R.id.homeFragment, R.id.profileFragment)
}

// Aba à direita da atual: o ecrã novo entra pela direita e o antigo sai para a esquerda.
// As animações "pop" são as que se usam ao voltar atrás (o contrário).
private val animarParaDireita = navOptions {
    anim {
        enter = R.anim.slide_in_right
        exit = R.anim.slide_out_left
        popEnter = R.anim.slide_in_left
        popExit = R.anim.slide_out_right
    }
}

// Aba à esquerda da atual: o ecrã novo entra pela esquerda e o antigo sai para a direita.
private val animarParaEsquerda = navOptions {
    anim {
        enter = R.anim.slide_in_left
        exit = R.anim.slide_out_right
        popEnter = R.anim.slide_in_right
        popExit = R.anim.slide_out_left
    }
}

// Muda para a aba indicada, com a animação certa conforme a direção.
fun NavController.irParaAba(destinoId: Int) {
    val atual = currentDestination?.id ?: return
    if (atual == destinoId) return

    val paraDireita = Abas.ordem.indexOf(destinoId) > Abas.ordem.indexOf(atual)
    val animacao = if (paraDireita) animarParaDireita else animarParaEsquerda

    if (destinoId == R.id.homeFragment) {
        // O ecrã principal já está na pilha: volta a ele (usa as animações "pop" do ecrã
        // que sai). Se não estiver, abre-o.
        if (!popBackStack(R.id.homeFragment, false)) navigate(R.id.homeFragment, null, animacao)
    } else {
        navigate(destinoId, null, animacao)
    }
}

// Passa para a aba seguinte (passo = 1) ou anterior (passo = -1).
fun NavController.abaVizinha(passo: Int) {
    val atual = Abas.ordem.indexOf(currentDestination?.id)
    if (atual == -1) return   // não estamos numa aba (ex.: login)
    val novo = atual + passo
    if (novo in Abas.ordem.indices) irParaAba(Abas.ordem[novo])
}

// Faz esta view mudar de aba quando o utilizador desliza o dedo na horizontal:
//   da direita para a esquerda -> aba seguinte
//   da esquerda para a direita -> aba anterior
// fracaoBase: o gesto só conta se começar nessa fração de baixo da view (1f = view toda).
// consumir: false para views que já tratam os toques sozinhas (ex.: o mapa).
@SuppressLint("ClickableViewAccessibility")
fun View.deslizarParaMudarDeAba(
    navController: NavController,
    fracaoBase: Float = 1f,
    consumir: Boolean = true
) {
    val distanciaMinima = 80 * resources.displayMetrics.density   // 80 dp

    val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x
            val dy = e2.y - e1.y
            val comecouNaZona = e1.y >= height * (1f - fracaoBase)
            // Longo o suficiente e bem mais horizontal do que vertical
            val horizontal = abs(dx) > distanciaMinima && abs(dx) > abs(dy) * 2
            if (!comecouNaZona || !horizontal) return false

            navController.abaVizinha(if (dx < 0) 1 else -1)
            return true
        }
    })

    setOnTouchListener { _, evento -> detector.onTouchEvent(evento) && consumir }
}

// Para ecrãs que não são abas (ex.: detalhe de uma viagem): deslizar da esquerda para a direita
// volta ao ecrã anterior. Devolve um listener que nunca consome o toque, por isso pode
// pôr-se em vários views (a raiz e as linhas clicáveis) sem estragar cliques nem scroll.
@SuppressLint("ClickableViewAccessibility")
fun View.deslizarParaVoltar(navController: NavController) {
    val distanciaMinima = 80 * resources.displayMetrics.density   // 80 dp
    val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (e1 == null) return false
            val dx = e2.x - e1.x
            val dy = e2.y - e1.y
            if (dx > distanciaMinima && dx > abs(dy) * 2) navController.popBackStack()
            return false
        }
    })
    setOnTouchListener { _, evento -> detector.onTouchEvent(evento); false }
}
