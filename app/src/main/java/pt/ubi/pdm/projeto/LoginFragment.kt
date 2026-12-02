package pt.ubi.pdm.projeto

import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout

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
}