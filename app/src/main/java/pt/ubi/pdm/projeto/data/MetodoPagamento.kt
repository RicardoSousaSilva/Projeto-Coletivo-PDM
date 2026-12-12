package pt.ubi.pdm.projeto.data

import java.util.Calendar

// Métodos de pagamento (o pagamento em si é simulado). Só se guarda o método e uma
// referência mascarada ("Cartão •••• 4242"); número completo e CVV nunca saem do ecrã.
enum class MetodoPagamento(val codigo: String, val nome: String) {
    MBWAY("mbway", "MB WAY"),
    CARTAO("cartao", "Cartão"),
    PAYPAL("paypal", "PayPal");

    companion object {
        fun deCodigo(codigo: String?) = values().firstOrNull { it.codigo == codigo }
    }
}

// Validações dos campos de cada método. Todas devolvem null se estiver certo,
// ou a mensagem de erro.
object ValidaPagamento {

    fun telemovel(texto: String): String? {
        val d = texto.filter { it.isDigit() }
        return if (d.length == 9 && d.startsWith("9")) null else "Número com 9 dígitos, a começar por 9"
    }

    fun email(texto: String): String? =
        if (android.util.Patterns.EMAIL_ADDRESS.matcher(texto.trim()).matches()) null else "E-mail inválido"

    fun numeroCartao(texto: String): String? {
        val d = texto.filter { it.isDigit() }
        return if (d.length in 13..19 && luhn(d)) null else "Número de cartão inválido"
    }

    // "MM/AA" ou "MMAA". O cartão vale até ao fim do mês indicado.
    fun validade(texto: String, agora: Calendar = Calendar.getInstance()): String? {
        val d = texto.filter { it.isDigit() }
        if (d.length != 4) return "Usa o formato MM/AA"
        val mes = d.substring(0, 2).toInt()
        val ano = 2000 + d.substring(2).toInt()
        if (mes !in 1..12) return "Mês inválido"
        val atual = agora.get(Calendar.YEAR) * 12 + agora.get(Calendar.MONTH)   // MONTH: 0..11
        return if (ano * 12 + (mes - 1) >= atual) null else "Cartão expirado"
    }

    fun cvv(texto: String): String? =
        if (texto.length in 3..4 && texto.all { it.isDigit() }) null else "3 ou 4 dígitos"

    // Algoritmo de Luhn: apanha a maior parte dos erros de escrita
    fun luhn(digitos: String): Boolean {
        var soma = 0
        var duplicar = false
        for (c in digitos.reversed()) {
            var n = c - '0'
            if (duplicar) { n *= 2; if (n > 9) n -= 9 }
            soma += n
            duplicar = !duplicar
        }
        return soma % 10 == 0
    }

    // ---- Referências mascaradas, para mostrar e guardar ----

    fun mascararTelemovel(texto: String) = "MB WAY ••• ••• " + texto.filter { it.isDigit() }.takeLast(3)

    fun mascararCartao(texto: String) = "Cartão •••• " + texto.filter { it.isDigit() }.takeLast(4)

    fun mascararEmail(texto: String): String {
        val e = texto.trim()
        val i = e.indexOf('@')
        return "PayPal " + if (i > 1) e[0] + "•••" + e.substring(i) else e
    }
}
