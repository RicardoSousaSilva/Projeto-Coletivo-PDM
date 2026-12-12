package pt.ubi.pdm.projeto.data

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class LocalPesquisado(val nome: String, val lat: Double, val lng: Double)

// Pesquisa de locais e sugestões com o Photon (photon.komoot.io), feito para
// "pesquisar enquanto se escreve", com dados do OpenStreetMap.
// O Nominatim público proíbe autocomplete, por isso não serve para isto.
class GeocodingRepository {

    // Bloqueante: tem de ser chamado fora da thread principal.
    // lat/lng (opcionais) dão prioridade a resultados perto desse ponto.
    fun pesquisar(
        texto: String,
        limite: Int,
        lat: Double? = null,
        lng: Double? = null
    ): List<LocalPesquisado> {
        val q = URLEncoder.encode(texto, "UTF-8")
        // Pede a mais porque depois só ficamos com os resultados de Portugal
        var endereco = "https://photon.komoot.io/api/?q=$q&limit=${limite + 5}"
        if (lat != null && lng != null) endereco += "&lat=$lat&lon=$lng"

        val ligacao = URL(endereco).openConnection() as HttpURLConnection
        try {
            ligacao.setRequestProperty("User-Agent", "pt.ubi.pdm.projeto/1.0 (projeto academico UBI)")
            ligacao.connectTimeout = 10_000
            ligacao.readTimeout = 10_000
            if (ligacao.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP ${ligacao.responseCode}")
            }
            val corpo = ligacao.inputStream.bufferedReader().use { it.readText() }
            val locais = JSONObject(corpo).getJSONArray("features")

            val resultado = mutableListOf<LocalPesquisado>()
            for (i in 0 until locais.length()) {
                val local = locais.getJSONObject(i)
                val p = local.getJSONObject("properties")
                if (p.optString("countrycode") != "PT") continue   // só Portugal
                val nome = montarNome(p)
                if (nome.isBlank()) continue
                val coords = local.getJSONObject("geometry").getJSONArray("coordinates")
                // O GeoJSON vem na ordem [longitude, latitude]
                resultado.add(LocalPesquisado(nome, coords.getDouble(1), coords.getDouble(0)))
            }
            return resultado.distinctBy { it.nome }.take(limite)
        } finally {
            ligacao.disconnect()
        }
    }

    // Ex.: "Rua Cristóvão de Castro, Covilhã"
    private fun montarNome(p: JSONObject): String {
        val principal = p.optString("name").ifEmpty {
            listOf(p.optString("street"), p.optString("housenumber"))
                .filter { it.isNotEmpty() }.joinToString(" ")
        }
        val zona = listOf("city", "district", "locality", "county")
            .map { p.optString(it) }
            .firstOrNull { it.isNotEmpty() && it != principal }
        return if (zona != null) "$principal, $zona" else principal
    }

    fun nomeDoLocal(lat: Double, lng: Double): String? {
        val ligacao = URL("https://photon.komoot.io/reverse?lon=$lng&lat=$lat&limit=1")
            .openConnection() as HttpURLConnection
        try {
            ligacao.setRequestProperty("User-Agent", "pt.ubi.pdm.projeto/1.0 (projeto academico UBI)")
            ligacao.connectTimeout = 10_000
            ligacao.readTimeout = 10_000
            if (ligacao.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("HTTP ${ligacao.responseCode}")
            }
            val corpo = ligacao.inputStream.bufferedReader().use { it.readText() }
            val locais = JSONObject(corpo).getJSONArray("features")
            if (locais.length() == 0) return null
            val nome = montarNome(locais.getJSONObject(0).getJSONObject("properties"))
            return nome.ifBlank { null }
        } finally {
            ligacao.disconnect()
        }
    }
}