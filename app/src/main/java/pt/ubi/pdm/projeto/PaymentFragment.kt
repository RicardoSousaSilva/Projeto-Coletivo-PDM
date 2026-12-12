package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.data.MetodoPagamento
import pt.ubi.pdm.projeto.data.ValidaPagamento

class PaymentFragment : Fragment(R.layout.fragment_payment) {

    private fun texto(v: View, id: Int) = v.findViewById<TextInputEditText>(id).text.toString().trim()
    private fun til(v: View, id: Int) = v.findViewById<TextInputLayout>(id)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")!!
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        val btnPagar = view.findViewById<Button>(R.id.btnPagar)
        val progress = view.findViewById<ProgressBar>(R.id.progress)
        val rgMetodo = view.findViewById<RadioGroup>(R.id.rgMetodo)

        if (uid == null) {
            Snackbar.make(view, "Sem sessão iniciada.", Snackbar.LENGTH_LONG).show()
            progress.visibility = View.GONE
            return
        }

        // Mostra só os campos do método escolhido
        fun metodoEscolhido() = when (rgMetodo.checkedRadioButtonId) {
            R.id.rbCartao -> MetodoPagamento.CARTAO
            R.id.rbPaypal -> MetodoPagamento.PAYPAL
            else -> MetodoPagamento.MBWAY
        }
        fun mostrarCampos() {
            val m = metodoEscolhido()
            til(view, R.id.tilMbway).visibility = if (m == MetodoPagamento.MBWAY) View.VISIBLE else View.GONE
            view.findViewById<View>(R.id.blocoCartao).visibility =
                if (m == MetodoPagamento.CARTAO) View.VISIBLE else View.GONE
            til(view, R.id.tilPaypal).visibility = if (m == MetodoPagamento.PAYPAL) View.VISIBLE else View.GONE
        }
        rgMetodo.setOnCheckedChangeListener { _, _ -> mostrarCampos() }
        mostrarCampos()

        // Valida os campos do método escolhido. Devolve a referência mascarada
        // a guardar (ex.: "Cartão •••• 4242"), ou null se houver erros (mostrados nos campos).
        fun validarMetodo(): String? {
            listOf(R.id.tilMbway, R.id.tilCartaoNumero, R.id.tilCartaoValidade,
                R.id.tilCartaoCvv, R.id.tilPaypal).forEach { til(view, it).error = null }
            return when (metodoEscolhido()) {
                MetodoPagamento.MBWAY -> {
                    val t = texto(view, R.id.etMbway)
                    val erro = ValidaPagamento.telemovel(t)
                    til(view, R.id.tilMbway).error = erro
                    if (erro == null) ValidaPagamento.mascararTelemovel(t) else null
                }
                MetodoPagamento.CARTAO -> {
                    val num = texto(view, R.id.etCartaoNumero)
                    val e1 = ValidaPagamento.numeroCartao(num)
                    val e2 = ValidaPagamento.validade(texto(view, R.id.etCartaoValidade))
                    val e3 = ValidaPagamento.cvv(texto(view, R.id.etCartaoCvv))
                    til(view, R.id.tilCartaoNumero).error = e1
                    til(view, R.id.tilCartaoValidade).error = e2
                    til(view, R.id.tilCartaoCvv).error = e3
                    if (e1 == null && e2 == null && e3 == null) ValidaPagamento.mascararCartao(num) else null
                }
                MetodoPagamento.PAYPAL -> {
                    val t = texto(view, R.id.etPaypal)
                    val erro = ValidaPagamento.email(t)
                    til(view, R.id.tilPaypal).error = erro
                    if (erro == null) ValidaPagamento.mascararEmail(t) else null
                }
            }
        }

        val lobbyRef = FirebaseFirestore.getInstance().collection("lobbies").document(lobbyId)
        val pagRef = lobbyRef.collection("pagamentos").document(uid)

        fun irParaAvaliacao() {
            findNavController().navigate(
                R.id.action_payment_to_rating, bundleOf("lobbyId" to lobbyId))
        }

        // 1) Lê o lobby e calcula o preço por pessoa (total a dividir por quem está no lobby)
        lobbyRef.get().addOnSuccessListener { doc ->
            if (!isAdded) return@addOnSuccessListener
            progress.visibility = View.GONE
            val lobby = doc.toObject(Lobby::class.java)
            if (!doc.exists() || lobby == null) {
                Snackbar.make(view, "Lobby não encontrado.", Snackbar.LENGTH_LONG).show()
                return@addOnSuccessListener
            }

            val n = lobby.membros.size.coerceAtLeast(1)
            val porPessoa = lobby.precoAgora()

            view.findViewById<TextView>(R.id.txtDestino).text = "Destino: ${lobby.destino.ifEmpty { "-" }}"
            view.findViewById<TextView>(R.id.txtTotal).text = "Preço total: %.2f €".format(lobby.precoTotal)
            view.findViewById<TextView>(R.id.txtMembros).text = "Participantes: $n"
            view.findViewById<TextView>(R.id.txtPorPessoa).text = "%.2f € por pessoa".format(porPessoa)

            // 2) Vê se este utilizador já pagou (evita pagar duas vezes)
            pagRef.get().addOnSuccessListener { pag ->
                if (!isAdded) return@addOnSuccessListener
                btnPagar.isEnabled = true
                if (pag.exists()) {
                    view.findViewById<View>(R.id.blocoMetodo).visibility = View.GONE
                    view.findViewById<TextView>(R.id.txtMetodoUsado).apply {
                        text = "Pago com: ${pag.getString("detalhe") ?: "-"}"
                        visibility = View.VISIBLE
                    }
                    btnPagar.text = "Já pago. Avaliar colegas"
                    btnPagar.setOnClickListener { irParaAvaliacao() }
                } else {
                    btnPagar.text = "Pagar %.2f €".format(porPessoa)
                    btnPagar.setOnClickListener {
                        val metodo = metodoEscolhido()
                        val detalhe = validarMetodo() ?: return@setOnClickListener
                        btnPagar.isEnabled = false
                        // Pagamento simulado: só regista valor, método (mascarado) e hora
                        pagRef.set(mapOf(
                            "valor" to porPessoa,
                            "metodo" to metodo.codigo,
                            "detalhe" to detalhe,
                            "pagoEm" to FieldValue.serverTimestamp()
                        )).addOnSuccessListener {
                            if (isAdded) irParaAvaliacao()
                        }.addOnFailureListener {
                            btnPagar.isEnabled = true
                            Snackbar.make(view, "Erro no pagamento: ${it.message}",
                                Snackbar.LENGTH_LONG).show()
                        }
                    }
                }
            }
        }.addOnFailureListener {
            progress.visibility = View.GONE
            Snackbar.make(view, "Erro ao ler o lobby: ${it.message}", Snackbar.LENGTH_LONG).show()
        }
    }
}
