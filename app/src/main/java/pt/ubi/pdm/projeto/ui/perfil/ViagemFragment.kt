package pt.ubi.pdm.projeto.ui.perfil

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.ui.nav.deslizarParaVoltar
import java.text.SimpleDateFormat
import java.util.Locale

// Detalhe de uma viagem do registo: rota, valor pago e quem estava no lobby
class ViagemFragment : Fragment(R.layout.fragment_viagem) {

    private val pt = Locale.forLanguageTag("pt-PT")
    private val formatoData = SimpleDateFormat("dd/MM/yyyy HH:mm", pt)
    private val cache = mutableMapOf<String, Pair<String, String>>()   // nome, nota
    private val aCarregar = mutableSetOf<String>()
    private var lobby: Lobby? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")!!
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        view.findViewById<View>(R.id.btnVoltar).setOnClickListener {
            findNavController().popBackStack()
        }
        // Deslizar para a direita também volta ao perfil
        view.deslizarParaVoltar(findNavController())
        view.findViewById<TextView>(R.id.txtValor).text = "A carregar…"

        val ref = FirebaseFirestore.getInstance().collection("lobbies").document(lobbyId)
        ref.get().addOnSuccessListener { doc ->
            if (!isAdded) return@addOnSuccessListener
            val l = doc.toObject(Lobby::class.java)?.copy(id = doc.id)
            if (l == null) {
                Snackbar.make(view, "Viagem não encontrada.", Snackbar.LENGTH_LONG).show()
                return@addOnSuccessListener
            }
            lobby = l
            val origem = if (l.recolhaNome.isNotEmpty()) "${l.recolhaNome} → " else "→ "
            view.findViewById<TextView>(R.id.txtRota).text = origem + l.destino
            desenharMembros(view, l, uid)

            // O que este utilizador pagou (só consegue ler o próprio pagamento)
            if (uid != null) {
                ref.collection("pagamentos").document(uid).get().addOnSuccessListener { pag ->
                    if (!isAdded) return@addOnSuccessListener
                    val valor = pag.getDouble("valor")
                        ?: (l.precoTotal / l.membros.size.coerceAtLeast(1))
                    view.findViewById<TextView>(R.id.txtValor).text =
                        String.format(pt, "Valor pago: %.2f €", valor)
                    // Data e método de pagamento (ex.: "12/12/2026 18:50 · MB WAY ••• ••• 123")
                    val data = pag.getTimestamp("pagoEm")?.toDate()?.let { formatoData.format(it) } ?: ""
                    val metodo = pag.getString("detalhe")
                    view.findViewById<TextView>(R.id.txtData).text =
                        listOf(data, metodo).filter { !it.isNullOrEmpty() }.joinToString(" · ")
                }
            }
        }.addOnFailureListener {
            if (isAdded) Snackbar.make(view, "Erro ao ler a viagem: ${it.message}",
                Snackbar.LENGTH_LONG).show()
        }
    }

    private fun desenharMembros(v: View, l: Lobby, meuUid: String?) {
        val cont = v.findViewById<LinearLayout>(R.id.listaMembros)
        cont.removeAllViews()
        val ctx = requireContext()
        val dp = resources.displayMetrics.density

        for (m in l.membros) {
            val dados = cache[m]
            val linha = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_campo)
                val p = (14 * dp).toInt()
                setPadding(p, p, p, p)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * dp).toInt() }
                isClickable = true
                // Tocar abre o mini-perfil
                setOnClickListener { MembroSheet.novo(m).show(childFragmentManager, "membro") }
                deslizarParaVoltar(findNavController())   // as linhas clicáveis também deixam deslizar
            }
            val nome = TextView(ctx).apply {
                text = (dados?.first ?: "A carregar…") + if (m == meuUid) " (tu)" else ""
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val nota = TextView(ctx).apply { text = dados?.second ?: "" }
            val seta = TextView(ctx).apply { text = "  ›"; textSize = 18f }
            linha.addView(nome); linha.addView(nota); linha.addView(seta)
            cont.addView(linha)

            if (dados == null && aCarregar.add(m)) {
                FirebaseFirestore.getInstance().collection("users").document(m).get()
                    .addOnSuccessListener { doc ->
                        val n = doc.getLong("numAvaliacoes") ?: 0L
                        val media = doc.getDouble("notaMedia") ?: 0.0
                        cache[m] = (doc.getString("nome") ?: "Utilizador") to
                                (if (n == 0L) "sem nota" else String.format(pt, "★ %.1f", media))
                        if (isAdded) lobby?.let { desenharMembros(requireView(), it, meuUid) }
                    }
                    .addOnFailureListener { aCarregar.remove(m) }
            }
        }
    }
}
