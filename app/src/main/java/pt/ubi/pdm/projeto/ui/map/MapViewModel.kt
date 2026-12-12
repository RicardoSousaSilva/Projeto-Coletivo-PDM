package pt.ubi.pdm.projeto.ui.map

import android.location.Location
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.google.firebase.firestore.ListenerRegistration
import pt.ubi.pdm.projeto.data.GeocodingRepository
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.data.LobbyRepository
import pt.ubi.pdm.projeto.data.LocalPesquisado

class MapViewModel : ViewModel() {

    private val lobbyRepo = LobbyRepository()
    private val geoRepo = GeocodingRepository()
    private var registo: ListenerRegistration? = null

    // Para esperar que o utilizador pare de escrever antes de pedir sugestões
    private val handler = Handler(Looper.getMainLooper())
    private var pedidoPendente: Runnable? = null
    @Volatile private var ultimoPedido = 0   // para ignorar respostas antigas

    private val _lobbies = MutableLiveData<List<Lobby>>(emptyList())
    val lobbies: LiveData<List<Lobby>> = _lobbies

    // Onde o utilizador está (lat, lng). Null enquanto não se souber (sem permissão, por exemplo).
    private val _posicao = MutableLiveData<Pair<Double, Double>?>()
    val posicao: LiveData<Pair<Double, Double>?> = _posicao

    fun definirPosicao(lat: Double, lng: Double) {
        if (_posicao.value != lat to lng) _posicao.value = lat to lng
    }

    private val _destino = MutableLiveData<LocalPesquisado?>()
    val destino: LiveData<LocalPesquisado?> = _destino

    // Verdadeiro enquanto a folha com a lista de lobbies está aberta
    private val _listaAberta = MutableLiveData(false)
    val listaAberta: LiveData<Boolean> = _listaAberta

    private val _topoFolha = MutableLiveData<Int?>()
    val topoFolha: LiveData<Int?> = _topoFolha

    private val _sugestoes = MutableLiveData<List<LocalPesquisado>>(emptyList())
    val sugestoes: LiveData<List<LocalPesquisado>> = _sugestoes

    private val _aPesquisar = MutableLiveData(false)
    val aPesquisar: LiveData<Boolean> = _aPesquisar

    private val _erro = MutableLiveData<String?>()
    val erro: LiveData<String?> = _erro

    init {
        // Listener em tempo real: qualquer alteração no Firestore chega aqui
        registo = lobbyRepo.ouvirLobbiesAbertos(
            onResultado = { _lobbies.value = it },
            onErro = { _erro.value = it }
        )
    }

    // Distância em metros entre o utilizador e o ponto de recolha do lobby (null se não
    // se souber onde o utilizador está)
    fun distanciaRecolha(lobby: Lobby): Float? {
        val (lat, lng) = _posicao.value ?: return null
        val r = FloatArray(1)
        Location.distanceBetween(lat, lng, lobby.recolhaLat, lobby.recolhaLng, r)
        return r[0]
    }

    // Lobbies com destino a menos de RAIO_METROS do destino escolhido, ordenados pelo
    // ponto de recolha mais perto do utilizador (ex.: em Viseu, Mangualde antes de Faro).
    // Sem localização do utilizador, ordena pela proximidade do destino.
    fun lobbiesDoDestino(): List<Lobby> {
        val d = _destino.value ?: return emptyList()
        val r = FloatArray(1)
        return _lobbies.value.orEmpty()
            .map { lobby ->
                Location.distanceBetween(d.lat, d.lng, lobby.destinoLat, lobby.destinoLng, r)
                Triple(lobby, r[0], distanciaRecolha(lobby))
            }
            .filter { it.second <= RAIO_METROS }
            .sortedWith(compareBy({ it.third ?: Float.MAX_VALUE }, { it.second }))
            .map { it.first }
    }

    // Lobbies a mostrar no mapa: todos, ou só os do destino enquanto a lista está aberta
    fun lobbiesVisiveis(): List<Lobby> =
        if (_listaAberta.value == true) lobbiesDoDestino() else _lobbies.value.orEmpty()

    fun fecharLista() {
        _listaAberta.value = false
        _topoFolha.value = null
    }

    // Chamado a cada letra escrita. Só faz o pedido 400 ms depois da última letra
    // e a partir de 3 letras, para não sobrecarregar o servidor público.
    fun pedirSugestoes(texto: String, lat: Double, lng: Double) {
        pedidoPendente?.let { handler.removeCallbacks(it) }

        val t = texto.trim()
        if (t.length < 3) {
            ultimoPedido++              // invalida qualquer pedido em curso
            _sugestoes.value = emptyList()
            return
        }
        val tarefa = Runnable { buscarSugestoes(t, lat, lng) }
        pedidoPendente = tarefa
        handler.postDelayed(tarefa, 400)
    }

    private fun buscarSugestoes(texto: String, lat: Double, lng: Double) {
        val id = ++ultimoPedido
        Thread {
            try {
                val lista = geoRepo.pesquisar(texto, 5, lat, lng)
                if (id == ultimoPedido) _sugestoes.postValue(lista)   // ignora respostas antigas
            } catch (e: Exception) {
                // Sugestões são opcionais: se falhar, o utilizador pode carregar em pesquisar
            }
        }.start()
    }

    // O utilizador escolheu uma sugestão: já temos as coordenadas, não é preciso pesquisar
    fun escolherDestino(local: LocalPesquisado) {
        _destino.value = local
        _listaAberta.value = true
    }

    fun escolherPontoNoMapa(lat: Double, lng: Double) {
        _destino.value = LocalPesquisado("Ponto selecionado no mapa", lat, lng)
        _listaAberta.value = true
        Thread {
            try {
                val nome = geoRepo.nomeDoLocal(lat, lng) ?: return@Thread
                handler.post {
                    // Só atualiza se o destino ainda for este ponto (o utilizador pode ter tocado noutro)
                    val atual = _destino.value
                    if (atual != null && atual.lat == lat && atual.lng == lng) {
                        _destino.value = LocalPesquisado(nome, lat, lng)
                    }
                }
            } catch (e: Exception) {
                // Fica com o nome genérico
            }
        }.start()
    }

    // O utilizador carregou em pesquisar sem escolher nenhuma sugestão
    fun pesquisarDestino(texto: String, lat: Double, lng: Double) {
        val t = texto.trim()
        if (t.isEmpty()) {
            _erro.value = "Escreve um destino."
            return
        }
        if (_aPesquisar.value == true) return   // evita pedidos repetidos

        _aPesquisar.value = true
        // Pedido de rede fora da thread principal; postValue devolve o resultado à UI
        Thread {
            try {
                val local = geoRepo.pesquisar(t, 1, lat, lng).firstOrNull()
                if (local == null) {
                    _erro.postValue("Destino não encontrado.")
                } else {
                    _destino.postValue(local)
                    _listaAberta.postValue(true)
                }
            } catch (e: Exception) {
                _erro.postValue("Erro na pesquisa. Verifica a ligação à internet.")
            } finally {
                _aPesquisar.postValue(false)
            }
        }.start()
    }

    // Chamado depois de mostrar o erro, para não o repetir ao rodar o ecrã
    fun erroMostrado() {
        _erro.value = null
    }

    override fun onCleared() {
        pedidoPendente?.let { handler.removeCallbacks(it) }
        registo?.remove()   // pára de escutar o Firestore
    }

    companion object {
        private const val RAIO_METROS = 1000f   // 1 km à volta do destino pesquisado
    }

    fun mudarTopoFolha(y: Int) {
        _topoFolha.value = y
    }
}
