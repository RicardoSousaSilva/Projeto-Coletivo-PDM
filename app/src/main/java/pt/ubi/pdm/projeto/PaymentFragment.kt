package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class PaymentFragment : Fragment(R.layout.fragment_payment) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")!!
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        val btnPagar = view.findViewById<Button>(R.id.btnPagar)
        val progress = view.findViewById<ProgressBar>(R.id.progress)

        if (uid == null) {
            Snackbar.make(view, "Sem sessão iniciada.", Snackbar.LENGTH_LONG).show()
            progress.visibility = View.GONE
            return
        }

        val lobbyRef = FirebaseFirestore.getInstance().collection("lobbies").document(lobbyId)
        val pagRef = lobbyRef.collection("pagamentos").document(uid)

        fun irParaAvaliacao() {
            findNavController().navigate(
                R.id.action_payment_to_rating, bundleOf("lobbyId" to lobbyId))
        }

        // 1) Lê o lobby e calcula o preço por pessoa
        lobbyRef.get().addOnSuccessListener { doc ->
            if (!isAdded) return@addOnSuccessListener
            progress.visibility = View.GONE
            if (!doc.exists()) {
                Snackbar.make(view, "Lobby não encontrado.", Snackbar.LENGTH_LONG).show()
                return@addOnSuccessListener
            }

            val total = doc.getDouble("precoTotal") ?: 0.0
            @Suppress("UNCHECKED_CAST")
            val membros = (doc.get("membros") as? List<String>) ?: emptyList()
            val n = membros.size.coerceAtLeast(1)
            // Arredonda aos cêntimos
            val porPessoa = Math.round(total / n * 100) / 100.0

            view.findViewById<TextView>(R.id.txtDestino).text =
                "Destino: ${doc.getString("destino") ?: "-"}"
            view.findViewById<TextView>(R.id.txtTotal).text = "Preço total: %.2f €".format(total)
            view.findViewById<TextView>(R.id.txtMembros).text = "Participantes: $n"
            view.findViewById<TextView>(R.id.txtPorPessoa).text = "%.2f € por pessoa".format(porPessoa)

            // 2) Vê se este utilizador já pagou (evita pagar duas vezes)
            pagRef.get().addOnSuccessListener { pag ->
                if (!isAdded) return@addOnSuccessListener
                btnPagar.isEnabled = true
                if (pag.exists()) {
                    btnPagar.text = "Já pago. Avaliar colegas"
                    btnPagar.setOnClickListener { irParaAvaliacao() }
                } else {
                    btnPagar.setOnClickListener {
                        btnPagar.isEnabled = false
                        // Pagamento simulado: só regista o valor e a hora
                        pagRef.set(mapOf(
                            "valor" to porPessoa,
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