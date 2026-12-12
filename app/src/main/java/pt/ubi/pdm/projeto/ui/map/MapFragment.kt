package pt.ubi.pdm.projeto.ui.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Location
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.ConstraintSet
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.snackbar.Snackbar
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.views.overlay.MapEventsOverlay
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.LocalPesquisado
import pt.ubi.pdm.projeto.databinding.FragmentMapBinding
import pt.ubi.pdm.projeto.ui.nav.deslizarParaMudarDeAba
import androidx.core.os.bundleOf

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    // ViewModel ligado a este fragmento: é destruído no logout e recriado no login
    private val viewModel: MapViewModel by viewModels()

    private val adaptador by lazy { SugestoesAdapter(requireContext()) }

    private val marcadoresLobbies = mutableListOf<Marker>()
    private var marcadorDestino: Marker? = null

    private var aPreencherTexto = false

    private val fused by lazy { LocationServices.getFusedLocationProviderClient(requireContext()) }

    // Resultado do pedido de permissão de localização
    private val pedirPermissao = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (temPermissao()) centrarNaLocalizacao()
        else mostrarMensagem("Sem permissão de localização. A mostrar a Covilhã.")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        configurarMapa()
        configurarPesquisa()
        binding.btnMinhaLocalizacao.setOnClickListener { centrarNaLocalizacao() }

        // Deslizar fora da caixa do mapa muda de aba (o mapa trata dos seus próprios toques)
        view.deslizarParaMudarDeAba(findNavController())

        // TEMPORÁRIO: o botão passa a abrir o ecrã de criar lobby no passo 3
        binding.btnCriarLobby.setOnClickListener {
            val d = viewModel.destino.value
            if (d == null) {
                mostrarMensagem("Pesquisa primeiro o destino da viagem.")
            } else {
                findNavController().navigate(
                    R.id.criarLobbyFragment,
                    bundleOf("destinoNome" to d.nome, "destinoLat" to d.lat, "destinoLng" to d.lng)
                )
            }
        }

        observarDados()
        atualizarPosicaoUtilizador()

        // Se já havia um destino pesquisado, não saltar para a localização do utilizador
        if (viewModel.destino.value == null) centrarNaLocalizacao()
    }

    private fun configurarMapa() {
        binding.map.setTileSource(TileSourceFactory.MAPNIK)
        binding.map.setMultiTouchControls(true)
        // Posição inicial (e de recurso se não houver localização): Covilhã
        binding.map.controller.setZoom(14.0)
        binding.map.controller.setCenter(COVILHA)
        val aoTocar = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                esconderTeclado()
                binding.etDestino.clearFocus()
                viewModel.escolherPontoNoMapa(p.latitude, p.longitude)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        binding.map.overlays.add(0, MapEventsOverlay(aoTocar))
    }

    private fun configurarPesquisa() {
        val campo = binding.etDestino
        campo.setAdapter(adaptador)

        // A cada letra pede sugestões (o ViewModel espera que se pare de escrever)
        campo.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (aPreencherTexto) return
                val texto = s?.toString().orEmpty()
                // Se o texto é o nome de uma sugestão, foi o utilizador a escolhê-la
                if (adaptador.temNome(texto)) return
                val centro = binding.map.mapCenter
                viewModel.pedirSugestoes(texto, centro.latitude, centro.longitude)
            }
        })

        // Escolheu uma sugestão: vai direto ao local
        campo.setOnItemClickListener { _, _, posicao, _ ->
            esconderTeclado()
            viewModel.escolherDestino(adaptador.getItem(posicao))
        }

        // Carregou na lupa do teclado sem escolher nenhuma sugestão
        campo.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                campo.dismissDropDown()
                esconderTeclado()
                val centro = binding.map.mapCenter
                viewModel.pesquisarDestino(campo.text.toString(), centro.latitude, centro.longitude)
                true
            } else false
        }
    }

    private fun esconderTeclado() {
        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(binding.etDestino.windowToken, 0)
    }

    // ---------- Localização do utilizador ----------

    private fun temPermissao(): Boolean {
        val ctx = requireContext()
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
    }

    // 1) pede permissão  2) posição atual  3) última conhecida  4) fica na Covilhã
    @SuppressLint("MissingPermission")
    private fun centrarNaLocalizacao() {
        if (!temPermissao()) {
            pedirPermissao.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
            return
        }
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { atual ->
                if (atual != null) irPara(atual) else usarUltimaConhecida()
            }
            .addOnFailureListener { usarUltimaConhecida() }
    }

    @SuppressLint("MissingPermission")
    private fun usarUltimaConhecida() {
        fused.lastLocation
            .addOnSuccessListener { ultima ->
                if (ultima != null) irPara(ultima)
                else mostrarMensagem("Sem localização disponível. A mostrar a Covilhã.")
            }
            .addOnFailureListener { mostrarMensagem("Não foi possível obter a localização.") }
    }

    // Guarda a posição do utilizador (sem mexer no mapa) para ordenar a lista de lobbies
    // pela recolha mais próxima. Usa a última posição conhecida.
    @SuppressLint("MissingPermission")
    private fun atualizarPosicaoUtilizador() {
        if (!temPermissao()) return
        fused.lastLocation.addOnSuccessListener { l ->
            if (l != null && _binding != null) viewModel.definirPosicao(l.latitude, l.longitude)
        }
    }

    private fun irPara(loc: Location) {
        viewModel.definirPosicao(loc.latitude, loc.longitude)
        val b = _binding ?: return   // o ecrã pode já ter fechado quando a resposta chega
        b.map.controller.setZoom(15.0)
        b.map.controller.animateTo(GeoPoint(loc.latitude, loc.longitude))
    }

    private fun mostrarMensagem(texto: String) {
        val b = _binding ?: return
        Snackbar.make(b.root, texto, Snackbar.LENGTH_LONG).show()
    }

    // ---------- Dados, marcadores e lista de lobbies ----------

    private fun observarDados() {
        viewModel.lobbies.observe(viewLifecycleOwner) { desenharMarcadoresLobbies() }

        viewModel.destino.observe(viewLifecycleOwner) { local ->
            if (local != null) {
                atualizarPosicaoUtilizador()   // posição fresca para ordenar a lista
                mostrarDestino(local)
                preencherCampo(local.nome)
            }
            desenharMarcadoresLobbies()
        }

        viewModel.listaAberta.observe(viewLifecycleOwner) { aberta -> aoMudarLista(aberta) }

        viewModel.topoFolha.observe(viewLifecycleOwner) { topo ->
            if (topo != null) seguirFolha(topo)
        }

        // Chegaram sugestões novas: atualiza a lista e mostra-a se ainda estiver a escrever
        viewModel.sugestoes.observe(viewLifecycleOwner) { lista ->
            adaptador.atualizar(lista)
            if (lista.isNotEmpty() && binding.etDestino.hasFocus()) binding.etDestino.showDropDown()
        }

        viewModel.aPesquisar.observe(viewLifecycleOwner) { a ->
            binding.progresso.visibility = if (a) View.VISIBLE else View.GONE
        }

        viewModel.erro.observe(viewLifecycleOwner) { msg ->
            if (msg != null) {
                mostrarMensagem(msg)
                viewModel.erroMostrado()
            }
        }
    }

    // A lista abriu ou fechou: encolhe/devolve o tamanho ao mapa e mostra/esconde a folha
    private fun aoMudarLista(aberta: Boolean) {
        val raiz = binding.root as ConstraintLayout

        if (aberta) {
            // Começa com o mapa do tamanho normal; a folha vai-o encolhendo ao subir (seguirFolha).
            // Se o ecrã ainda não foi medido, usa uma posição aproximada.
            if (raiz.height > 0) binding.guiaLista.setGuidelineBegin(limiteInferiorMapa())
            else binding.guiaLista.setGuidelinePercent(0.55f)
        }

        // O mapa termina na guia enquanto a lista está aberta
        val regras = ConstraintSet().apply { clone(raiz) }
        if (aberta) {
            regras.connect(R.id.cardMapa, ConstraintSet.BOTTOM, R.id.guiaLista, ConstraintSet.TOP)
            regras.setVisibility(R.id.btnCriarLobby, ConstraintSet.GONE)
        } else {
            regras.connect(R.id.cardMapa, ConstraintSet.BOTTOM, R.id.btnCriarLobby, ConstraintSet.TOP)
            regras.setVisibility(R.id.btnCriarLobby, ConstraintSet.VISIBLE)
        }
        regras.applyTo(raiz)

        // Com a lista aberta, o mapa só mostra as recolhas dos lobbies do destino
        desenharMarcadoresLobbies()

        val folha = childFragmentManager.findFragmentByTag(TAG_LISTA)
        if (aberta && folha == null) {
            ListaLobbiesSheet().show(childFragmentManager, TAG_LISTA)
        } else if (!aberta && folha is DialogFragment) {
            folha.dismissAllowingStateLoss()
        }
    }

    private fun limiteInferiorMapa(): Int =
        binding.root.height - (72 * resources.displayMetrics.density).toInt()

    // Faz o fundo do mapa acompanhar o topo da folha enquanto ela sobe ou desce
    private fun seguirFolha(topoNoEcra: Int) {
        val b = _binding ?: return
        if (viewModel.listaAberta.value != true || b.root.height == 0) return

        val posicaoRaiz = IntArray(2)
        b.root.getLocationOnScreen(posicaoRaiz)
        val minimo = b.cardMapa.top + (120 * resources.displayMetrics.density).toInt()
        val guia = minOf(maxOf(topoNoEcra - posicaoRaiz[1], minimo), limiteInferiorMapa())
        b.guiaLista.setGuidelineBegin(guia)

        // Depois de o mapa mudar de tamanho, mantém o destino ao centro
        viewModel.destino.value?.let { d ->
            b.cardMapa.doOnLayout {
                _binding?.map?.controller?.setCenter(GeoPoint(d.lat, d.lng))
            }
        }
    }

    // Um marcador por lobby, na posição de recolha. Redesenha tudo a cada alteração.
    private fun desenharMarcadoresLobbies() {
        val mapa = binding.map
        mapa.overlays.removeAll(marcadoresLobbies)
        marcadoresLobbies.clear()

        for (lobby in viewModel.lobbiesVisiveis()) {
            val marcador = Marker(mapa).apply {
                position = GeoPoint(lobby.recolhaLat, lobby.recolhaLng)
                title = "Para: ${lobby.destino}"
                snippet = "${lobby.membros.size}/${lobby.lotacao} lugares ocupados"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            }
            marcadoresLobbies.add(marcador)
            mapa.overlays.add(marcador)
        }
        mapa.invalidate()
    }

    // Marcador vermelho no destino escolhido e mapa centrado nele
    private fun mostrarDestino(local: LocalPesquisado) {
        val mapa = binding.map
        marcadorDestino?.let { mapa.overlays.remove(it) }

        val ponto = GeoPoint(local.lat, local.lng)
        val marcador = Marker(mapa).apply {
            position = ponto
            title = local.nome
            icon = icon.mutate().apply { setTint(Color.RED) }
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }
        marcadorDestino = marcador
        mapa.overlays.add(marcador)

        mapa.controller.setZoom(15.0)
        mapa.controller.animateTo(ponto)
        mapa.invalidate()
    }

    override fun onResume() {
        super.onResume()
        _binding?.map?.onResume()
    }

    override fun onPause() {
        _binding?.map?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        binding.map.onDetach()
        marcadoresLobbies.clear()
        marcadorDestino = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        private val COVILHA = GeoPoint(40.2806, -7.5031)
        private const val TAG_LISTA = "listaLobbies"
    }

    private fun preencherCampo(nome: String) {
        if (binding.etDestino.text.toString() == nome) return
        aPreencherTexto = true
        binding.etDestino.setText(nome, false)
        aPreencherTexto = false
    }
}
