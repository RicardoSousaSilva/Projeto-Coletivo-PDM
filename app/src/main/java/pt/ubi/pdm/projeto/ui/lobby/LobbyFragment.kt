package pt.ubi.pdm.projeto.ui.lobby

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.data.LobbyRepository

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

    private val cacheMembros = mutableMapOf<String, String>()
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
        v.findViewById<TextView>(R.id.txtPreco).text =
            "%.2f € por pessoa (com ${l.lotacao} pessoas)".format(l.precoPorPessoa())
        v.findViewById<TextView>(R.id.txtNotaPreco).text =
            "Total da viagem: %.2f €. Se fechar com menos pessoas, o preço por pessoa é maior."
                .format(l.precoTotal)
        desenharMembros(v, l)

        val membro = uid != null && uid in l.membros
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
                txtEstado.text = "Lobby cancelado."
                btn.text = "Voltar"; acao = Acao.VOLTAR
            }
        }
    }

    private fun desenharMembros(v: View, l: Lobby) {
        val cont = v.findViewById<LinearLayout>(R.id.listaMembros)
        cont.removeAllViews()
        for (m in l.membros) {
            val tv = TextView(requireContext()).apply {
                textSize = 16f
                setPadding(0, 8, 0, 8)
                text = (cacheMembros[m] ?: "A carregar…") + if (m == uid) " (tu)" else ""
            }
            cont.addView(tv)

            // Nome e nota média de cada membro, lidos uma só vez
            if (m !in cacheMembros && aCarregar.add(m)) {
                FirebaseFirestore.getInstance().collection("users").document(m).get()
                    .addOnSuccessListener { doc ->
                        val nome = doc.getString("nome") ?: "Utilizador"
                        val nota = doc.getDouble("notaMedia") ?: 0.0
                        val n = doc.getLong("numAvaliacoes") ?: 0L
                        cacheMembros[m] = if (n == 0L) nome else "%s — ★ %.1f".format(nome, nota)
                        if (isAdded) desenhar()
                    }
                    .addOnFailureListener { aCarregar.remove(m) }
            }
        }
    }

    // ---------- Temporizadores ----------

    private fun atualizarTempo() {
        val v = view ?: return
        val l = lobby ?: return
        val txtTempo = v.findViewById<TextView>(R.id.txtTempo)
        val txtEstado = v.findViewById<TextView>(R.id.txtEstado)
        val agora = System.currentTimeMillis()
        val membro = uid != null && uid in l.membros

        when (l.estado) {
            "aberto" -> {
                val resta = ((l.fechaEm?.toDate()?.time ?: agora) - agora) / 1000
                if (resta > 0) {
                    txtTempo.text = "Fecha em ${formatar(resta)}"
                } else {
                    txtTempo.text = "A fechar…"
                    // Só um pedido: se falhar, não repete para não gastar leituras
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
                if (!membro) { txtTempo.text = ""; return }
                val resta = ((l.cancelaAte?.toDate()?.time ?: agora) - agora) / 1000
                if (resta > 0) {
                    txtTempo.text = "Pagamento em ${resta + 1} s"
                    txtEstado.text = "Lobby fechado. Ainda podes cancelar."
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