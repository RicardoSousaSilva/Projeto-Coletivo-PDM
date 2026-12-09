package pt.ubi.pdm.projeto

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {

    private val viewModel: AuthViewModel by viewModels()
    private var modoRegisto = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val titulo = view.findViewById<TextView>(R.id.txtTitulo)
        val tilNome = view.findViewById<TextInputLayout>(R.id.tilNome)
        val tilEmail = view.findViewById<TextInputLayout>(R.id.tilEmail)
        val tilPassword = view.findViewById<TextInputLayout>(R.id.tilPassword)
        val etNome = view.findViewById<TextInputEditText>(R.id.etNome)
        val etEmail = view.findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = view.findViewById<TextInputEditText>(R.id.etPassword)
        val btnAcao = view.findViewById<Button>(R.id.btnAcao)
        val btnGoogle = view.findViewById<Button>(R.id.btnGoogle)
        val txtAlternar = view.findViewById<TextView>(R.id.txtAlternar)
        val progress = view.findViewById<ProgressBar>(R.id.progress)

        // Mostra o formulário certo (entrar ou criar conta)
        fun atualizarModo() {
            tilNome.visibility = if (modoRegisto) View.VISIBLE else View.GONE
            titulo.text = if (modoRegisto) "Criar conta" else "Entrar"
            btnAcao.text = if (modoRegisto) "Criar conta" else "Entrar"
            txtAlternar.text = if (modoRegisto) "Já tens conta? Entrar"
            else "Não tens conta? Criar conta"
        }
        atualizarModo()

        txtAlternar.setOnClickListener {
            modoRegisto = !modoRegisto
            atualizarModo()
        }

        btnGoogle.setOnClickListener { entrarComGoogle(view) }

        btnAcao.setOnClickListener {
            val nome = etNome.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            // Validação dos campos
            tilNome.error = null; tilEmail.error = null; tilPassword.error = null
            var valido = true
            if (modoRegisto && nome.isEmpty()) {
                tilNome.error = "Escreve o teu nome"; valido = false
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tilEmail.error = "E-mail inválido"; valido = false
            }
            if (password.length < 6) {
                tilPassword.error = "Mínimo 6 caracteres"; valido = false
            }
            if (!valido) return@setOnClickListener

            if (modoRegisto) viewModel.register(nome, email, password)
            else viewModel.login(email, password)
        }

        // Reage ao estado do ViewModel
        viewModel.state.observe(viewLifecycleOwner) { estado ->
            progress.visibility = if (estado is AuthState.Loading) View.VISIBLE else View.GONE
            btnAcao.isEnabled = estado !is AuthState.Loading
            btnGoogle.isEnabled = estado !is AuthState.Loading
            when (estado) {
                is AuthState.Success ->
                    findNavController().navigate(R.id.action_login_to_home)
                is AuthState.Error -> {
                    Snackbar.make(view, estado.mensagem, Snackbar.LENGTH_LONG).show()
                    viewModel.limparEstado()
                }
                else -> {}
            }
        }
    }

    // Abre a janela do Google e entra no Firebase com o token recebido
    private fun entrarComGoogle(view: View) {
        val activity = requireActivity()
        val opcao = GetGoogleIdOption.Builder()
            .setServerClientId(getString(R.string.default_web_client_id))
            .setFilterByAuthorizedAccounts(false) // mostra todas as contas, também para criar conta
            .build()
        val pedido = GetCredentialRequest.Builder().addCredentialOption(opcao).build()

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val resposta = CredentialManager.create(activity).getCredential(activity, pedido)
                val cred = resposta.credential
                if (cred is CustomCredential &&
                    cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    viewModel.loginGoogle(GoogleIdTokenCredential.createFrom(cred.data).idToken)
                } else {
                    Snackbar.make(view, "Credencial do Google inválida.", Snackbar.LENGTH_LONG).show()
                }
            } catch (e: GetCredentialCancellationException) {
                // O utilizador fechou a janela: não é erro
            } catch (e: GetCredentialException) {
                Snackbar.make(view, "Erro no Google: ${e.message}", Snackbar.LENGTH_LONG).show()
            }
        }
    }
}