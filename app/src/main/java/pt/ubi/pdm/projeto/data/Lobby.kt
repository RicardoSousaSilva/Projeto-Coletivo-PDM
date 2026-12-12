package pt.ubi.pdm.projeto.data

import com.google.firebase.Timestamp

// Espelha o documento lobbies/{id}. Todos os campos têm valor por omissão,
// porque o Firestore precisa de um construtor sem argumentos para converter.
data class Lobby(
    val id: String = "",              // preenchido à mão a partir do id do documento
    val criadorUid: String = "",
    val recolhaLat: Double = 0.0,
    val recolhaLng: Double = 0.0,
    val recolhaNome: String = "",     // ex.: "Frente à UBI"
    val destino: String = "",
    val destinoLat: Double = 0.0,     // usado para filtrar os lobbies por proximidade
    val destinoLng: Double = 0.0,
    val fechaEm: Timestamp? = null,   // instante de fecho (hora do servidor; ver RelogioServidor)
    val lotacao: Int = 4,
    val estado: String = "aberto",    // "aberto" | "fechado" | "cancelado"
    val membros: List<String> = emptyList(),
    val precoTotal: Double = 0.0,
    val cancelaAte: Timestamp? = null, // fim da janela de cancelamento (só quando fechado)
    val janelaCancelS: Int = 10        // 5, 10 ou 15 segundos
) {
    // Preço total (x) dividido por quem está no lobby: sozinho paga x, com 2 pessoas x/2, etc.
    // Arredonda aos cêntimos.
    fun precoCom(pessoas: Int): Double =
        Math.round(precoTotal / pessoas.coerceAtLeast(1) * 100) / 100.0

    // O que cada membro paga neste momento
    fun precoAgora(): Double = precoCom(membros.size)
}