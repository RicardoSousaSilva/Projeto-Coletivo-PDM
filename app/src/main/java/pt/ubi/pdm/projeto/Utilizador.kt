package pt.ubi.pdm.projeto

data class Utilizador(
    val nome: String = "",
    val email: String = "",
    val notaMedia: Double = 0.0,
    val numAvaliacoes: Long = 0,
    val foto: String = "",
    val ccVerificado: Boolean = false
)