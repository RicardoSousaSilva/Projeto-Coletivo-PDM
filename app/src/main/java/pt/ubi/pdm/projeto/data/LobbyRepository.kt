package pt.ubi.pdm.projeto.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class LobbyException(mensagem: String) : Exception(mensagem)

data class Viagem(val lobby: Lobby, val valor: Double, val pagoEm: Timestamp?)

class LobbyRepository {

    private val db = FirebaseFirestore.getInstance()
    private val lobbies = db.collection("lobbies")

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

    // Escuta um lobby (null se não existir)
    fun ouvirLobby(
        id: String,
        onResultado: (Lobby?) -> Unit,
        onErro: (String) -> Unit
    ): ListenerRegistration =
        lobbies.document(id).addSnapshotListener { snap, erro ->
            if (erro != null) {
                onErro("Erro ao ler o lobby: ${erro.message}")
                return@addSnapshotListener
            }
            val lobby = if (snap != null && snap.exists())
                snap.toObject(Lobby::class.java)?.copy(id = snap.id) else null
            onResultado(lobby)
        }

    // Cria o lobby. Devolve (id, null) se correu bem ou (null, erro) se falhou.
    fun criar(lobby: Lobby, onResultado: (String?, String?) -> Unit) {
        val ref = lobbies.document()
        ref.set(lobby.copy(id = ref.id))
            .addOnSuccessListener { onResultado(ref.id, null) }
            .addOnFailureListener { onResultado(null, "Erro ao criar o lobby: ${it.message}") }
    }

    fun obterViagens(
        uid: String,
        onResultado: (List<Viagem>) -> Unit,
        onErro: (String) -> Unit
    ) {
        lobbies.whereArrayContains("membros", uid).get()
            .addOnSuccessListener { snap ->
                val candidatos = snap.documents
                    .mapNotNull { d -> d.toObject(Lobby::class.java)?.copy(id = d.id) }
                    .filter { it.estado == "fechado" }
                if (candidatos.isEmpty()) {
                    onResultado(emptyList())
                    return@addOnSuccessListener
                }

                val viagens = mutableListOf<Viagem>()
                var pendentes = candidatos.size
                for (lobby in candidatos) {
                    lobbies.document(lobby.id).collection("pagamentos").document(uid).get()
                        .addOnSuccessListener { pag ->
                            if (pag.exists()) {
                                viagens.add(Viagem(lobby, pag.getDouble("valor") ?: 0.0, pag.getTimestamp("pagoEm")))
                            }
                        }
                        .addOnCompleteListener {
                            // Quando chegarem todas as respostas, devolve a lista ordenada
                            pendentes--
                            if (pendentes == 0) {
                                onResultado(viagens.sortedByDescending { it.pagoEm?.seconds ?: 0L })
                            }
                        }
                }
            }
            .addOnFailureListener { onErro("Erro ao ler as viagens: ${it.message}") }
    }

    // Entrar: transação, para duas pessoas não ocuparem o último lugar ao mesmo tempo.
    // Se este for o último lugar, o lobby fecha logo e começa a janela de cancelamento.
    fun entrar(lobbyId: String, uid: String, onResultado: (String?) -> Unit) {
        val ref = lobbies.document(lobbyId)
        db.runTransaction { t ->
            val lobby = t.get(ref).toObject(Lobby::class.java)
                ?: throw LobbyException("Lobby não encontrado.")
            if (lobby.estado != "aberto") throw LobbyException("Este lobby já fechou.")
            if (uid in lobby.membros) return@runTransaction null
            if (lobby.membros.size >= lobby.lotacao) throw LobbyException("O lobby está cheio.")

            val novos = lobby.membros + uid
            val campos = mutableMapOf<String, Any>("membros" to novos)
            if (novos.size >= lobby.lotacao) {
                campos["estado"] = "fechado"
                campos["cancelaAte"] = janela(lobby.janelaCancelS)
            }
            t.update(ref, campos)
            null
        }.addOnSuccessListener { onResultado(null) }
            .addOnFailureListener { onResultado(textoErro(it)) }
    }

    // Sair (ou cancelar durante a janela). Se estava fechado, o lobby volta a aberto.
    // Se não sobra ninguém, o lobby é cancelado.
    fun sair(lobbyId: String, uid: String, onResultado: (String?) -> Unit) {
        val ref = lobbies.document(lobbyId)
        db.runTransaction { t ->
            val lobby = t.get(ref).toObject(Lobby::class.java)
                ?: throw LobbyException("Lobby não encontrado.")
            if (uid !in lobby.membros) return@runTransaction null

            if (lobby.estado == "fechado") {
                val fim = lobby.cancelaAte
                if (fim != null && Timestamp.now() > fim)
                    throw LobbyException("Já não dá para cancelar: o pagamento começou.")
            }

            val restantes = lobby.membros - uid
            val campos = mutableMapOf<String, Any>("membros" to restantes)
            if (restantes.isEmpty()) {
                campos["estado"] = "cancelado"
            } else if (lobby.estado == "fechado") {
                campos["estado"] = "aberto"
                campos["cancelaAte"] = FieldValue.delete()
            }
            t.update(ref, campos)
            null
        }.addOnSuccessListener { onResultado(null) }
            .addOnFailureListener { onResultado(textoErro(it)) }
    }

    // Chamado por quem estiver com o ecrã aberto quando o tempo acaba.
    // Como é transação, só o primeiro pedido tem efeito.
    fun fecharSeTerminou(lobbyId: String, onResultado: (String?) -> Unit) {
        val ref = lobbies.document(lobbyId)
        db.runTransaction { t ->
            val lobby = t.get(ref).toObject(Lobby::class.java) ?: return@runTransaction null
            val fechaEm = lobby.fechaEm
            if (lobby.estado != "aberto" || fechaEm == null || Timestamp.now() < fechaEm)
                return@runTransaction null

            if (lobby.membros.size < MIN_MEMBROS) {
                t.update(ref, "estado", "cancelado")   // ninguém entrou a tempo
            } else {
                t.update(ref, mapOf(
                    "estado" to "fechado",
                    "cancelaAte" to janela(lobby.janelaCancelS)
                ))
            }
            null
        }.addOnSuccessListener { onResultado(null) }
            .addOnFailureListener { onResultado(textoErro(it)) }
    }

    private fun janela(segundos: Int) = Timestamp(Timestamp.now().seconds + segundos, 0)

    private fun textoErro(e: Exception): String {
        val le = e as? LobbyException ?: e.cause as? LobbyException
        return le?.message ?: "Erro: ${e.message}"
    }

    companion object {
        const val MIN_MEMBROS = 2   // para testar sozinho, põe 1
    }
}