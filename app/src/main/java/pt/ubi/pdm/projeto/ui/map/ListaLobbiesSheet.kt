package pt.ubi.pdm.projeto.ui.map

import android.content.DialogInterface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import pt.ubi.pdm.projeto.R
import androidx.core.os.bundleOf
import androidx.navigation.fragment.findNavController

// Folha com a lista de lobbies do destino pesquisado (ocupa metade do ecrã).
class ListaLobbiesSheet : BottomSheetDialogFragment() {

    // Partilha o ViewModel com o MapFragment (que é o fragmento "pai" desta folha)
    private val viewModel: MapViewModel by viewModels(ownerProducer = { requireParentFragment() })

    private val adaptador = LobbyAdapter { lobby ->
        // Guarda o controlador antes de fechar a folha
        val nav = requireParentFragment().findNavController()
        viewModel.fecharLista()
        nav.navigate(R.id.lobbyFragment, bundleOf("lobbyId" to lobby.id))
    }

    // Avisa o mapa de onde está o topo da folha, para ele a acompanhar ao subir e descer
    private val acompanharFolha = object : BottomSheetBehavior.BottomSheetCallback() {
        override fun onSlide(bottomSheet: View, slideOffset: Float) = avisarTopo(bottomSheet)
        override fun onStateChanged(bottomSheet: View, newState: Int) = avisarTopo(bottomSheet)
    }

    private fun avisarTopo(folha: View) {
        val posicao = IntArray(2)
        folha.getLocationOnScreen(posicao)
        viewModel.mudarTopoFolha(posicao[1])
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_lobbies, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val lista = view.findViewById<RecyclerView>(R.id.rvLobbies)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adaptador

        // A lista depende do destino e dos lobbies: refaz-se sempre que um deles muda
        viewModel.destino.observe(viewLifecycleOwner) { atualizar(view) }
        viewModel.lobbies.observe(viewLifecycleOwner) { atualizar(view) }
        viewModel.posicao.observe(viewLifecycleOwner) { atualizar(view) }
    }

    private fun atualizar(raiz: View) {
        val destino = viewModel.destino.value
        raiz.findViewById<TextView>(R.id.tvTituloLista).text = "Lobbies para ${destino?.nome ?: ""}"

        val lobbies = viewModel.lobbiesDoDestino()
        adaptador.atualizar(lobbies) { viewModel.distanciaRecolha(it) }
        raiz.findViewById<View>(R.id.tvVazio).visibility =
            if (lobbies.isEmpty()) View.VISIBLE else View.GONE
    }

    override fun onStart() {
        super.onStart()
        val dlg = dialog as? BottomSheetDialog ?: return

        // Altura da folha = metade do ecrã, sempre aberta (sem estado "meio fechado")
        val folha = dlg.findViewById<FrameLayout>(com.google.android.material.R.id.design_bottom_sheet)
        folha?.layoutParams?.height = requireActivity().window.decorView.height / 2
        folha?.requestLayout()
        dlg.behavior.state = BottomSheetBehavior.STATE_EXPANDED
        dlg.behavior.skipCollapsed = true
        dlg.behavior.addBottomSheetCallback(acompanharFolha)

        // Não escurecer o mapa que fica por trás
        dlg.window?.setDimAmount(0f)
    }

    override fun onStop() {
        (dialog as? BottomSheetDialog)?.behavior?.removeBottomSheetCallback(acompanharFolha)
        super.onStop()
    }

    // Fechada com o botão voltar, a arrastar para baixo ou a tocar fora da folha:
    // avisa o ViewModel para o mapa voltar ao tamanho normal
    override fun onCancel(dialog: DialogInterface) {
        super.onCancel(dialog)
        viewModel.fecharLista()
    }
}
