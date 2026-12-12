package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RatingBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class RatingFragment : Fragment(R.layout.fragment_rating) {

    private val repo = UserRepository()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")!!
        val meuUid = FirebaseAuth.getInstance().currentUser?.uid
        val lista = view.findViewById<LinearLayout>(R.id.lista)

        view.findViewById<Button>(R.id.btnConcluir).setOnClickListener {
            findNavController().navigate(R.id.action_rating_to_home)
        }

        // Lê os membros do lobby e mostra uma linha por cada colega
        FirebaseFirestore.getInstance().collection("lobbies").document(lobbyId).get()
            .addOnSuccessListener { doc ->
                @Suppress("UNCHECKED_CAST")
                val membros = (doc.get("membros") as? List<String>) ?: emptyList()
                membros.filter { it != meuUid }.forEach { uid ->
                    repo.obterNome(uid) { nome -> adicionarLinha(lista, lobbyId, uid, nome) }
                }
                if (membros.none { it != meuUid }) {
                    Snackbar.make(view, "Não há colegas para avaliar.", Snackbar.LENGTH_LONG).show()
                }
            }
            .addOnFailureListener {
                Snackbar.make(view, "Erro ao ler o lobby: ${it.message}", Snackbar.LENGTH_LONG).show()
            }
    }

    private fun adicionarLinha(lista: LinearLayout, lobbyId: String, uid: String, nome: String) {
        if (!isAdded) return
        val ctx = requireContext()
        val coluna = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 16)
        }
        val txt = TextView(ctx).apply { text = nome; textSize = 18f }
        val barra = RatingBar(ctx).apply {
            numStars = 5
            stepSize = 1f
            rating = 5f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val btn = Button(ctx).apply { text = "Avaliar" }

        btn.setOnClickListener {
            btn.isEnabled = false
            repo.avaliar(lobbyId, uid, barra.rating.toInt()) { erro ->
                if (!isAdded) return@avaliar
                if (erro == null) {
                    btn.text = "Avaliado ✓"
                    barra.isEnabled = false
                } else {
                    btn.isEnabled = erro != "Já avaliaste esta pessoa."
                    Snackbar.make(lista, erro, Snackbar.LENGTH_LONG).show()
                }
            }
        }
        coluna.addView(txt); coluna.addView(barra); coluna.addView(btn)
        lista.addView(coluna)
    }
}