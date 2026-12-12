package pt.ubi.pdm.projeto.ui.verificacao

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.UserRepository
import pt.ubi.pdm.projeto.data.RelogioServidor
import pt.ubi.pdm.projeto.ui.verificacao.FotoCc.Lado

// Porta de entrada da app. Sem o CC verificado (foto da frente e do verso) o utilizador
// não passa daqui. Se já estiver verificado, segue logo para o ecrã principal.
class VerificacaoCcFragment : Fragment(R.layout.fragment_verificacao_cc) {

    private val viewModel: VerificacaoCcViewModel by viewModels()
    private val repo = UserRepository()
    private var aSubmeter = false   // só enquanto o ecrã existe: ao rodar, recomeça livre

    // Câmara do sistema (não precisa de permissões). A foto vai para o endereço que lhe damos.
    private val tirarFoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val lado = viewModel.pendente
        viewModel.pendente = null
        val ctx = context ?: return@registerForActivityResult
        if (lado != null && !ok) FotoCc.ficheiro(ctx, lado).delete()   // cancelou: não fica lixo
        view?.let { atualizar(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Só no primeiro arranque: apaga fotos de tentativas antigas
        if (savedInstanceState == null) FotoCc.limpar(requireContext())

        // "Atrás" não deve deixar entrar na app: sai dela
        requireActivity().onBackPressedDispatcher.addCallback(this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() { requireActivity().finish() }
            })
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid == null) {
            irParaLogin()
            return
        }

        view.findViewById<Button>(R.id.btnFrente).setOnClickListener { abrirCamara(Lado.FRENTE, view) }
        view.findViewById<Button>(R.id.btnVerso).setOnClickListener { abrirCamara(Lado.VERSO, view) }
        view.findViewById<Button>(R.id.btnSubmeter).setOnClickListener { submeter(uid, view) }
        view.findViewById<Button>(R.id.btnSair).setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            irParaLogin()
        }

        RelogioServidor.sincronizar()   // também acerta o relógio logo a seguir ao login
        atualizar(view)
        verificarEstado(uid, view)
    }

    // Já está verificado? Se sim, vai para a app. Se não, mostra o formulário.
    private fun verificarEstado(uid: String, view: View) {
        repo.cartaoVerificado(uid) { verificado ->
            if (this.view == null) return@cartaoVerificado
            when (verificado) {
                true -> irParaHome()
                false -> mostrarFormulario(view)
                null -> {
                    // Sem rede (ou erro): não deixa passar, mas deixa tentar outra vez
                    mostrarFormulario(view)
                    Snackbar.make(view, "Não foi possível confirmar o estado da verificação.",
                        Snackbar.LENGTH_INDEFINITE)
                        .setAction("Tentar outra vez") { verificarEstado(uid, view) }
                        .show()
                }
            }
        }
    }

    private fun mostrarFormulario(view: View) {
        view.findViewById<View>(R.id.progressInicial).visibility = View.GONE
        view.findViewById<View>(R.id.conteudo).visibility = View.VISIBLE
    }

    private fun abrirCamara(lado: Lado, view: View) {
        val ctx = requireContext()
        viewModel.pendente = lado
        try {
            tirarFoto.launch(FotoCc.uriParaCamara(ctx, lado))
        } catch (e: ActivityNotFoundException) {
            viewModel.pendente = null
            Snackbar.make(view, "Não foi encontrada nenhuma app de câmara.", Snackbar.LENGTH_LONG).show()
        }
    }

    // Redesenha as miniaturas e o estado dos botões conforme as fotos que já existem
    private fun atualizar(view: View) {
        val ctx = requireContext().applicationContext
        val temFrente = FotoCc.existe(ctx, Lado.FRENTE)
        val temVerso = FotoCc.existe(ctx, Lado.VERSO)

        mostrarMiniatura(view, Lado.FRENTE, R.id.imgFrente, temFrente)
        mostrarMiniatura(view, Lado.VERSO, R.id.imgVerso, temVerso)

        view.findViewById<Button>(R.id.btnFrente).text =
            if (temFrente) "Repetir foto da frente" else "Tirar foto da frente"
        view.findViewById<Button>(R.id.btnVerso).text =
            if (temVerso) "Repetir foto do verso" else "Tirar foto do verso"
        definirAOcupar(view, aSubmeter)
    }

    private fun mostrarMiniatura(view: View, lado: Lado, idImagem: Int, existe: Boolean) {
        val img = view.findViewById<ImageView>(idImagem)
        if (!existe) {
            img.setImageDrawable(null)
            return
        }
        val ctx = requireContext().applicationContext
        Thread {
            val bmp = FotoCc.miniatura(ctx, lado)
            activity?.runOnUiThread {
                if (this.view != null && FotoCc.existe(ctx, lado)) img.setImageBitmap(bmp)
            }
        }.start()
    }

    // Bloqueia os botões enquanto se guarda, e só deixa submeter com as duas fotos
    private fun definirAOcupar(view: View, ocupado: Boolean) {
        val ctx = requireContext().applicationContext
        val completo = FotoCc.existe(ctx, Lado.FRENTE) && FotoCc.existe(ctx, Lado.VERSO)
        view.findViewById<Button>(R.id.btnSubmeter).isEnabled = completo && !ocupado
        view.findViewById<Button>(R.id.btnFrente).isEnabled = !ocupado
        view.findViewById<Button>(R.id.btnVerso).isEnabled = !ocupado
        view.findViewById<Button>(R.id.btnSair).isEnabled = !ocupado
        view.findViewById<ProgressBar>(R.id.progressSubmeter).visibility =
            if (ocupado) View.VISIBLE else View.GONE
    }

    private fun submeter(uid: String, view: View) {
        val ctx = requireContext().applicationContext
        if (!FotoCc.existe(ctx, Lado.FRENTE) || !FotoCc.existe(ctx, Lado.VERSO)) return
        aSubmeter = true
        definirAOcupar(view, true)

        Thread {
            val fotos = try {
                FotoCc.prepararParaGuardar(ctx, Lado.FRENTE) to FotoCc.prepararParaGuardar(ctx, Lado.VERSO)
            } catch (e: Exception) {
                null
            }
            activity?.runOnUiThread {
                if (this.view == null) return@runOnUiThread
                if (fotos == null) {
                    terminarSubmissao(view, "Não foi possível ler as fotos. Tira-as outra vez.")
                    return@runOnUiThread
                }
                repo.submeterCartao(uid, fotos.first, fotos.second) { erro ->
                    if (this.view == null) return@submeterCartao
                    if (erro != null) {
                        terminarSubmissao(view, erro)
                    } else {
                        FotoCc.limpar(ctx)   // as fotos já estão guardadas
                        aSubmeter = false
                        irParaHome()
                    }
                }
            }
        }.start()
    }

    private fun terminarSubmissao(view: View, erro: String) {
        aSubmeter = false
        definirAOcupar(view, false)
        Snackbar.make(view, erro, Snackbar.LENGTH_LONG).show()
    }

    // As guardas evitam navegar duas vezes se este ecrã já estiver a sair
    private fun irParaHome() {
        val nav = findNavController()
        if (nav.currentDestination?.id == R.id.verificacaoCcFragment)
            nav.navigate(R.id.action_verificacao_to_home)
    }

    private fun irParaLogin() {
        val nav = findNavController()
        if (nav.currentDestination?.id == R.id.verificacaoCcFragment)
            nav.navigate(R.id.action_verificacao_to_login)
    }
}
