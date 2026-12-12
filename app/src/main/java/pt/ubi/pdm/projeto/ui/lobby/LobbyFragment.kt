package pt.ubi.pdm.projeto.ui.lobby

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.data.LobbyRepository
import pt.ubi.pdm.projeto.data.RelogioServidor
import pt.ubi.pdm.projeto.ui.perfil.Avatar

// Um só ecrã para o lobby, com vários estados:
//  - não és membro e está aberto -> "Entrar"
//  - membro, aberto              -> temporizador de fecho + "Sair do lobby"
//  - membro, fechado             -> temporizador de cancelamento + "Cancelar participação"
//  - fim da janela               -> segue para o pagamento
class LobbyFragment : Fragment(R.layout.fragment_lobby) {

    private enum class Acao { ENTRAR, SAIR, VOLTAR, NENHUMA }

    private val repo = LobbyRepository()
    private val uid = FirebaseAuth.getInstance().currentUser?.uid

    private var lobby: Lobby? = null
    private var listener: ListenerRegistration? = null
    private var acao = Acao.NENHUMA

    private var aFechar = false             // já pedi para fechar por tempo
    private var jaFoiParaPagamento = false

    private val cacheMembros = mutableMapOf<String, Triple<String, String, String>>()   // nome, nota, foto
    private var totalAberto = 1L   // maior tempo visto, serve para o anel
    private val aCarregar = mutableSetOf<String>()

    // Atualiza os temporizadores duas vezes por segundo
    private val handler = Handler(Looper.getMainLooper())
    private val tique = object : Runnable {
        override fun run() {
            atualizarTempo()
            handler.postDelayed(this, 500)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")!!

        listener = repo.ouvirLobby(
            lobbyId,
            onResultado = { l -> lobby = l; desenhar() },
            onErro = { msg -> view.let { Snackbar.make(it, msg, Snackbar.LENGTH_LONG).show() } }
        )

        view.findViewById<Button>(R.id.btnAcao).setOnClickListener { aoCarregarBotao() }
    }

    override fun onResume() {
        super.onResume()
        handler.post(tique)
    }

    override fun onPause() {
        handler.removeCallbacks(tique)
        super.onPause()
    }

    override fun onDestroyView() {
        listener?.remove()
        super.onDestroyView()
    }

    // ---------- Ecrã ----------

    private fun desenhar() {
        val v = view ?: return
        val l = lobby
        val txtEstado = v.findViewById<TextView>(R.id.txtEstado)
        val btn = v.findViewById<Button>(R.id.btnAcao)

        if (l == null) {
            v.findViewById<TextView>(R.id.txtRota).text = "Lobby não encontrado"
            btn.text = "Voltar"; btn.visibility = View.VISIBLE; btn.isEnabled = true
            acao = Acao.VOLTAR
            return
        }

        val origem = if (l.recolhaNome.isNotEmpty()) "${l.recolhaNome} → " else "→ "
        v.findViewById<TextView>(R.id.txtRota).text = origem + l.destino
        v.findViewById<TextView>(R.id.txtLugares).text =
            "${l.membros.size}/${l.lotacao} lugares ocupados"
        val membro = uid != null && uid in l.membros
        desenharPreco(v, l, membro)
        desenharMembros(v, l)

        btn.isEnabled = true
        btn.visibility = View.VISIBLE
        when (l.estado) {
            "aberto" -> {
                txtEstado.text = "À espera de mais pessoas."
                if (membro) { btn.text = "Sair do lobby"; acao = Acao.SAIR }
                else {
                    btn.text = "Entrar no lobby"; acao = Acao.ENTRAR
                    btn.isEnabled = l.membros.size < l.lotacao
                }
            }
            "fechado" -> {
                if (membro) { btn.text = "Cancelar participação"; acao = Acao.SAIR }
                else {
                    txtEstado.text = "Este lobby já fechou."
                    btn.visibility = View.GONE; acao = Acao.NENHUMA
                }
            }
            else -> {   // cancelado
                v.findViewById<TextView>(R.id.txtTempo).text = ""
                txtEstado.text = "Lobby cancelado: ninguém entrou a tempo ou o criador saiu."
                btn.text = "Voltar"; acao = Acao.VOLTAR
            }
        }
    }

    // Quanto cada um paga neste momento. Muda sempre que alguém entra ou sai,
    // porque o lobby atualiza este ecrã em tempo real.
    private fun desenharPreco(v: View, l: Lobby, membro: Boolean) {
        val n = l.membros.size
        val txtPreco = v.findViewById<TextView>(R.id.txtPreco)
        val txtNota = v.findViewById<TextView>(R.id.txtNotaPreco)
        val pessoas = if (n == 1) "1 pessoa (só tu)" else "$n pessoas"
        if (!membro && l.estado == "aberto" && n < l.lotacao) {
            txtPreco.text = "Se entrares, pagas %.2f €".format(l.precoCom(n + 1))
            txtNota.text = "Total da viagem: %.2f €. Agora há %d no lobby; contigo ficam %d."
                .format(l.precoTotal, n, n + 1)
        } else if (membro && l.estado != "cancelado") {
            txtPreco.text = "Pagas agora: %.2f €".format(l.precoAgora())
            txtNota.text = "Total da viagem: %.2f € a dividir por %s. O valor desce quando entra alguém e sobe quando alguém sai."
                .format(l.precoTotal, pessoas)
        } else {
            txtPreco.text = "Total da viagem: %.2f €".format(l.precoTotal)
            txtNota.text = ""
        }
    }

    private fun desenharMembros(v: View, l: Lobby) {
        val cont = v.findViewById<LinearLayout>(R.id.listaMembros)
        cont.removeAllViews()
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        for (m in l.membros) {
            val dados = cacheMembros[m]
            val linha = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_campo)
                val p = (14 * dp).toInt()
                setPadding(p, p, p, p)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
            }
            // Foto do membro (ou o avatar padrão)
            val tamanho = (36 * dp).toInt()
            val foto = ImageView(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(tamanho, tamanho)
                    .apply { marginEnd = (12 * dp).toInt() }
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageDrawable(
                    Avatar.paraDrawable(ctx, dados?.third ?: "")
                        ?: ContextCompat.getDrawable(ctx, R.drawable.ic_avatar)
                )
            }
            val nome = TextView(ctx).apply {
                text = (dados?.first ?: "A carregar…") + if (m == uid) " (tu)" else ""
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val nota = TextView(ctx).apply { text = dados?.second ?: "" }
            linha.addView(foto); linha.addView(nome); linha.addView(nota); cont.addView(linha)

            // Nome, nota média e foto de cada membro, lidos uma só vez
            if (dados == null && aCarregar.add(m)) {
                FirebaseFirestore.getInstance().collection("users").document(m).get()
                    .addOnSuccessListener { doc ->
                        val n = doc.getLong("numAvaliacoes") ?: 0L
                        val media = doc.getDouble("notaMedia") ?: 0.0
                        cacheMembros[m] = Triple(
                            doc.getString("nome") ?: "Utilizador",
                            if (n == 0L) "sem nota" else "★ %.1f".format(media),
                            doc.getString("foto") ?: ""
                        )
                        if (isAdded) desenhar()
                    }
                    .addOnFailureListener { aCarregar.remove(m) }
            }
        }
    }

    private fun atualizarTempo() {
        val v = view ?: return
        val l = lobby ?: return
        val txtTempo = v.findViewById<TextView>(R.id.txtTempo)
        val txtEstado = v.findViewById<TextView>(R.id.txtEstado)
        val anel = v.findViewById<CircularProgressIndicator>(R.id.anel)
        val agora = RelogioServidor.agoraMs()   // hora do servidor, igual em todos os telemóveis
        val membro = uid != null && uid in l.membros

        when (l.estado) {
            "aberto" -> {
                val resta = ((l.fechaEm?.toDate()?.time ?: agora) - agora) / 1000
                if (resta > totalAberto) totalAberto = resta
                anel.setProgressCompat((maxOf(resta, 0L) * 1000 / totalAberto).toInt(), false)
                if (resta > 0) {
                    txtTempo.text = formatar(resta)
                } else {
                    txtTempo.text = "0:00"
                    // Só um pedido: se falhar, não repete
                    if (!aFechar && membro) {
                        aFechar = true
                        repo.fecharSeTerminou(l.id) { erro ->
                            if (erro != null && isAdded)
                                Snackbar.make(v, erro, Snackbar.LENGTH_LONG).show()
                            else aFechar = false
                        }
                    }
                }
            }
            "fechado" -> {
                if (!membro) {
                    txtTempo.text = ""
                    anel.setProgressCompat(0, false)
                    return
                }
                val resta = ((l.cancelaAte?.toDate()?.time ?: agora) - agora) / 1000
                if (resta > 0) {
                    txtTempo.text = "${resta + 1} s"
                    txtEstado.text = "Lobby fechado. Tempo para cancelar"
                    anel.setProgressCompat(
                        ((resta + 1) * 1000 / l.janelaCancelS).toInt().coerceIn(0, 1000), false)
                } else {
                    irParaPagamento(l)
                }
            }
        }
    }

    private fun formatar(segundos: Long) = "%d:%02d".format(segundos / 60, segundos % 60)

    private fun irParaPagamento(l: Lobby) {
        if (jaFoiParaPagamento) return
        jaFoiParaPagamento = true
        findNavController().navigate(
            R.id.paymentFragment,
            bundleOf("lobbyId" to l.id),
            navOptions { popUpTo(R.id.lobbyFragment) { inclusive = true } }
        )
    }

    // ---------- Botão ----------

    private fun aoCarregarBotao() {
        val v = view ?: return
        val l = lobby
        val btn = v.findViewById<Button>(R.id.btnAcao)

        fun terminou(erro: String?, sairDoEcra: Boolean) {
            if (!isAdded) return
            btn.isEnabled = true
            if (erro != null) Snackbar.make(v, erro, Snackbar.LENGTH_LONG).show()
            else if (sairDoEcra) findNavController().popBackStack()
        }

        when (acao) {
            Acao.ENTRAR -> {
                if (l == null || uid == null) return
                btn.isEnabled = false
                repo.entrar(l.id, uid) { terminou(it, false) }
            }
            Acao.SAIR -> {
                if (l == null || uid == null) return
                btn.isEnabled = false
                repo.sair(l.id, uid) { terminou(it, true) }
            }
            Acao.VOLTAR -> findNavController().popBackStack()
            Acao.NENHUMA -> {}
        }
    }
}