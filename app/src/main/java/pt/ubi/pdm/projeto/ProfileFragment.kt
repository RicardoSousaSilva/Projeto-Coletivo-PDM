package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.RatingBar
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import pt.ubi.pdm.projeto.ui.nav.deslizarParaMudarDeAba

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val repo = UserRepository()
    private var listener: ListenerRegistration? = null

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Deslizar da esquerda para a direita volta ao ecrã principal
        view.deslizarParaMudarDeAba(findNavController())

        val uid = FirebaseAuth.getInstance().currentUser?.uid

        listener = uid?.let {
            repo.ouvirPerfil(it) { u ->
                if (u == null) return@ouvirPerfil
                view.findViewById<TextView>(R.id.txtNome).text = u.nome
                view.findViewById<TextView>(R.id.txtEmail).text = u.email
                view.findViewById<RatingBar>(R.id.ratingMedia).rating = u.notaMedia.toFloat()
                view.findViewById<TextView>(R.id.txtNota).text =
                    if (u.numAvaliacoes == 0L) "Ainda sem avaliações"
                    else "%.1f (%d avaliações)".format(u.notaMedia, u.numAvaliacoes)
            }
        }

        view.findViewById<Button>(R.id.btnLogout).setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            findNavController().navigate(R.id.action_profile_to_login)
        }

        // TEMPORÁRIO: abre a avaliação com um lobby de teste
        view.findViewById<Button>(R.id.btnTesteAvaliar).setOnClickListener {
            findNavController().navigate(
                R.id.action_profile_to_rating, bundleOf("lobbyId" to "teste1"))
        }
        // TEMPORÁRIO: abre o pagamento com o lobby de teste
        view.findViewById<Button>(R.id.btnTestePagar).setOnClickListener {
            findNavController().navigate(R.id.paymentFragment, bundleOf("lobbyId" to "teste1"))
        }
    }

    override fun onDestroyView() {
        listener?.remove() // pára de ouvir quando o ecrã fecha
        super.onDestroyView()
    }

}