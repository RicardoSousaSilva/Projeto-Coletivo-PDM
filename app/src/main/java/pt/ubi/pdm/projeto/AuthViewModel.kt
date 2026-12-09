package pt.ubi.pdm.projeto

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel

sealed class AuthState {
    object Idle : AuthState()
    object Loading : AuthState()
    object Success : AuthState()
    data class Error(val mensagem: String) : AuthState()
}

class AuthViewModel : ViewModel() {
    private val repo = AuthRepository()
    private val _state = MutableLiveData<AuthState>(AuthState.Idle)
    val state: LiveData<AuthState> = _state

    fun login(email: String, password: String) {
        _state.value = AuthState.Loading
        repo.login(email, password) { erro -> _state.value = resultado(erro) }
    }

    fun loginGoogle(idToken: String) {
        _state.value = AuthState.Loading
        repo.loginComGoogle(idToken) { erro -> _state.value = resultado(erro) }
    }

    fun register(nome: String, email: String, password: String) {
        _state.value = AuthState.Loading
        repo.register(nome, email, password) { erro -> _state.value = resultado(erro) }
    }

    // Chamado depois de mostrar o erro, para não repetir ao rodar o ecrã
    fun limparEstado() { _state.value = AuthState.Idle }

    private fun resultado(erro: String?) =
        if (erro == null) AuthState.Success else AuthState.Error(erro)
}