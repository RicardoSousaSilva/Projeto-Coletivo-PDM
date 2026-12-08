package pt.ubi.pdm.projeto.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class LobbyRepository {

    private val lobbies = FirebaseFirestore.getInstance().collection("lobbies")

    // Escuta em tempo real os lobbies abertos. Devolve o "registo" do listener,
    // que tem de ser removido (remove()) quando já não for preciso.
    fun ouvirLobbiesAbertos(
        onResultado: (List<Lobby>) -> Unit,
        onErro: (String) -> Unit
    ): ListenerRegistration {
        return lobbies
            .whereEqualTo("estado", "aberto")
            .addSnapshotListener { snapshot, erro ->
                if (erro != null) {
                    onErro("Erro ao ler lobbies: ${erro.message}")
                    return@addSnapshotListener
                }
                val lista = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(Lobby::class.java)?.copy(id = doc.id)
                } ?: emptyList()
                onResultado(lista)
            }
    }
}