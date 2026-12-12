package pt.ubi.pdm.projeto

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class UserRepository {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Atualiza o ecrã em tempo real quando o perfil muda
    fun ouvirPerfil(uid: String, onChange: (Utilizador?) -> Unit): ListenerRegistration =
        db.collection("users").document(uid).addSnapshotListener { snap, _ ->
            onChange(snap?.toObject(Utilizador::class.java))
        }

    fun obterNome(uid: String, onResult: (String) -> Unit) {
        db.collection("users").document(uid).get()
            .addOnSuccessListener { onResult(it.getString("nome") ?: "Utilizador") }
            .addOnFailureListener { onResult("Utilizador") }
    }

    // Guarda a avaliação e recalcula a média do avaliado, tudo numa transação.
    // O id da avaliação (avaliador_avaliado) impede avaliar a mesma pessoa duas vezes.
    fun avaliar(lobbyId: String, avaliadoUid: String, nota: Int, onResult: (String?) -> Unit) {
        val avaliadorUid = auth.currentUser?.uid ?: return onResult("Sem sessão iniciada.")
        val userRef = db.collection("users").document(avaliadoUid)
        val avalRef = db.collection("lobbies").document(lobbyId)
            .collection("avaliacoes").document("${avaliadorUid}_$avaliadoUid")

        db.runTransaction { t ->
            // Numa transação, as leituras vêm sempre antes das escritas
            if (t.get(avalRef).exists()) throw IllegalStateException("JA_AVALIADO")
            val snap = t.get(userRef)
            val media = snap.getDouble("notaMedia") ?: 0.0
            val n = snap.getLong("numAvaliacoes") ?: 0L
            val novoN = n + 1
            val novaMedia = (media * n + nota) / novoN

            t.set(avalRef, mapOf(
                "avaliadorUid" to avaliadorUid,
                "avaliadoUid" to avaliadoUid,
                "nota" to nota
            ))
            t.update(userRef, mapOf("notaMedia" to novaMedia, "numAvaliacoes" to novoN))
            null
        }.addOnSuccessListener { onResult(null) }
            .addOnFailureListener {
                onResult(if (it.message?.contains("JA_AVALIADO") == true)
                    "Já avaliaste esta pessoa." else "Erro: ${it.message}")
            }
    }

    fun guardarFoto(uid: String, fotoBase64: String, onResult: (String?) -> Unit) {
        db.collection("users").document(uid).update("foto", fotoBase64)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult("Erro ao guardar a foto: ${it.message}") }
    }
}