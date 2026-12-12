package pt.ubi.pdm.projeto.ui.perfil

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.firebase.firestore.FirebaseFirestore
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.Utilizador

// Mini-perfil de um utilizador: foto, nome e avaliação total
class MembroSheet : BottomSheetDialogFragment() {

    companion object {
        fun novo(uid: String) = MembroSheet().apply { arguments = bundleOf("uid" to uid) }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_membro, container, false)

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        val uid = requireArguments().getString("uid")!!
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (!isAdded || view == null) return@addOnSuccessListener
                val u = doc.toObject(Utilizador::class.java) ?: return@addOnSuccessListener
                val ctx = requireContext()

                v.findViewById<TextView>(R.id.txtMembroNome).text = u.nome
                v.findViewById<RatingBar>(R.id.ratingMembro).rating = u.notaMedia.toFloat()
                v.findViewById<TextView>(R.id.txtMembroNota).text =
                    if (u.numAvaliacoes == 0L) "Ainda sem avaliações"
                    else "%.1f (%d avaliações)".format(u.notaMedia, u.numAvaliacoes)
                v.findViewById<ImageView>(R.id.imgMembro).setImageDrawable(
                    Avatar.paraDrawable(ctx, u.foto)
                        ?: ContextCompat.getDrawable(ctx, R.drawable.ic_avatar)
                )
            }
    }
}