package pt.ubi.pdm.projeto.ui.verificacao

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel

// Guarda o ponto da verificação onde o utilizador vai, para sobreviver a rotações e ao
// Android ter de fechar a app enquanto a câmara está aberta.
class VerificacaoCcViewModel(private val estado: SavedStateHandle) : ViewModel() {

    // Lado cuja foto está a ser tirada neste momento (null = nenhum)
    var pendente: FotoCc.Lado?
        get() = estado.get<String>(PENDENTE)?.let { FotoCc.Lado.valueOf(it) }
        set(v) { estado[PENDENTE] = v?.name }

    companion object {
        private const val PENDENTE = "pendente"
    }
}
