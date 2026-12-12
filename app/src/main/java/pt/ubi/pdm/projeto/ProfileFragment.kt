package pt.ubi.pdm.projeto

import android.net.Uri
import android.text.InputFilter
import android.text.InputType
import android.widget.FrameLayout
import androidx.appcompat.app.AlertDialog
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import android.os.Bundle
import android.view.Menu
import android.view.View
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.RatingBar
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import pt.ubi.pdm.projeto.data.LobbyRepository
import pt.ubi.pdm.projeto.ui.nav.deslizarParaMudarDeAba
import pt.ubi.pdm.projeto.ui.perfil.Avatar
import pt.ubi.pdm.projeto.ui.perfil.ViagemAdapter
import androidx.core.os.bundleOf

class ProfileFragment : Fragment(R.layout.fragment_profile) {

    private val repo = UserRepository()
    private val lobbyRepo = LobbyRepository()
    private val adaptador = ViagemAdapter { viagem ->
        findNavController().navigate(R.id.viagemFragment, bundleOf("lobbyId" to viagem.lobby.id))
    }
    private var listener: ListenerRegistration? = null
    private var ultimaFoto: String? = null   // para só redesenhar a imagem quando ela muda

    // Seletor de fotos do Android (não precisa de permissões)
    private val escolherFoto = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) guardarNovaFoto(uri)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Deslizar da esquerda para a direita volta ao ecrã principal
        view.deslizarParaMudarDeAba(findNavController())

        val uid = FirebaseAuth.getInstance().currentUser?.uid
        ultimaFoto = null

        listener = uid?.let {
            repo.ouvirPerfil(it) { u ->
                if (u == null) return@ouvirPerfil
                val ctx = context ?: return@ouvirPerfil
                view.findViewById<TextView>(R.id.txtNome).text = u.nome
                view.findViewById<TextView>(R.id.txtEmail).text = u.email
                view.findViewById<RatingBar>(R.id.ratingMedia).rating = u.notaMedia.toFloat()
                view.findViewById<TextView>(R.id.txtNota).text =
                    if (u.numAvaliacoes == 0L) "Ainda sem avaliações"
                    else "%.1f (%d avaliações)".format(u.notaMedia, u.numAvaliacoes)

                // Foto de perfil (ou o avatar padrão)
                if (u.foto != ultimaFoto) {
                    ultimaFoto = u.foto
                    view.findViewById<ImageView>(R.id.imgAvatar).setImageDrawable(
                        Avatar.paraDrawable(ctx, u.foto)
                            ?: ContextCompat.getDrawable(ctx, R.drawable.ic_avatar)
                    )
                }
            }
        }

        // Tocar no avatar (ou no texto por baixo) abre a galeria
        val abrirGaleria = View.OnClickListener {
            escolherFoto.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        view.findViewById<View>(R.id.imgAvatar).setOnClickListener(abrirGaleria)
        view.findViewById<View>(R.id.txtAlterarFoto).setOnClickListener(abrirGaleria)

        // Tocar no nome (ou em "Alterar nome") abre a janela para o mudar
        val editarNome = View.OnClickListener {
            val atual = view.findViewById<TextView>(R.id.txtNome).text.toString()
            if (uid != null) pedirNovoNome(view, uid, atual)
        }
        view.findViewById<View>(R.id.txtNome).setOnClickListener(editarNome)
        view.findViewById<View>(R.id.txtAlterarNome).setOnClickListener(editarNome)

        // Registo de viagens (o deslizar também funciona por cima da lista, sem a bloquear)
        val lista = view.findViewById<RecyclerView>(R.id.rvViagens)
        lista.layoutManager = LinearLayoutManager(requireContext())
        lista.adapter = adaptador
        lista.deslizarParaMudarDeAba(findNavController(), consumir = false)
        if (uid != null) carregarViagens(view, uid)

        // Definições (canto superior direito)
        view.findViewById<View>(R.id.btnDefinicoes).setOnClickListener { mostrarDefinicoes(it) }

        // Terminar sessão, com confirmação
        view.findViewById<View>(R.id.btnLogout).setOnClickListener { pedirConfirmacaoLogout() }
    }

    // Janela com um campo de texto. Só fecha quando o nome é válido (2 a 40 caracteres).
    private fun pedirNovoNome(view: View, uid: String, nomeAtual: String) {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val til = TextInputLayout(ctx).apply { hint = "Nome" }
        // O campo tem de nascer com o contexto do TextInputLayout e o texto só entra depois
        // de ele lá estar, senão o rótulo "Nome" não sobe e fica por cima do texto
        val campo = TextInputEditText(til.context).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            filters = arrayOf(InputFilter.LengthFilter(NOME_MAX))
        }
        til.addView(campo)
        campo.setText(nomeAtual)
        campo.setSelection(campo.text?.length ?: 0)
        val contentor = FrameLayout(ctx).apply {
            val m = (24 * dp).toInt()
            setPadding(m, (8 * dp).toInt(), m, 0)
            addView(til)
        }

        val janela = MaterialAlertDialogBuilder(ctx)
            .setTitle("Alterar nome")
            .setView(contentor)
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Guardar", null)   // o clique é tratado abaixo, para não fechar com erro
            .create()
        janela.show()

        janela.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { botao ->
            val nome = campo.text.toString().trim().replace(Regex("\\s+"), " ")
            if (nome.length < NOME_MIN) {
                til.error = "Escreve pelo menos $NOME_MIN caracteres"
                return@setOnClickListener
            }
            if (nome == nomeAtual) { janela.dismiss(); return@setOnClickListener }
            botao.isEnabled = false
            repo.alterarNome(uid, nome) { erro ->
                if (erro != null) {
                    botao.isEnabled = true
                    til.error = erro
                } else {
                    janela.dismiss()
                    if (this.view != null) Snackbar.make(view, "Nome alterado.", Snackbar.LENGTH_SHORT).show()
                    // O listener do perfil atualiza o nome no ecrã sozinho
                }
            }
        }
    }

    // Reduz a imagem em segundo plano e guarda-a no perfil
    private fun guardarNovaFoto(uri: Uri) {
        val v = view ?: return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val legenda = v.findViewById<TextView>(R.id.txtAlterarFoto)
        legenda.text = "A guardar…"
        val contexto = requireContext().applicationContext

        Thread {
            val foto = try {
                Avatar.prepararFoto(contexto, uri)
            } catch (e: Exception) {
                null
            }
            activity?.runOnUiThread {
                if (this.view == null) return@runOnUiThread   // o ecrã pode já ter fechado
                if (foto == null) {
                    legenda.text = "Alterar foto"
                    Snackbar.make(v, "Não foi possível abrir essa imagem.", Snackbar.LENGTH_LONG).show()
                    return@runOnUiThread
                }
                repo.guardarFoto(uid, foto) { erro ->
                    if (this.view == null) return@guardarFoto
                    legenda.text = "Alterar foto"
                    if (erro != null) Snackbar.make(v, erro, Snackbar.LENGTH_LONG).show()
                    // Se correu bem, o listener do perfil atualiza a imagem sozinho
                }
            }
        }.start()
    }

    private fun carregarViagens(view: View, uid: String) {
        val vazio = view.findViewById<TextView>(R.id.txtSemViagens)
        lobbyRepo.obterViagens(
            uid,
            onResultado = { viagens ->
                if (this.view != null) {   // o ecrã pode já ter fechado
                    adaptador.atualizar(viagens)
                    vazio.text = "Ainda não fizeste nenhuma viagem."
                    vazio.visibility = if (viagens.isEmpty()) View.VISIBLE else View.GONE
                }
            },
            onErro = { msg ->
                if (this.view != null) {
                    vazio.text = "Não foi possível carregar as viagens."
                    Snackbar.make(view, msg, Snackbar.LENGTH_LONG).show()
                }
            }
        )
    }

    // Menu da engrenagem: por agora só tem o tema, mas dá para juntar mais opções
    private fun mostrarDefinicoes(ancora: View) {
        val menu = PopupMenu(requireContext(), ancora)
        menu.menu.add(Menu.NONE, ID_TEMA, Menu.NONE, "Tema")
        menu.setOnMenuItemClickListener { item ->
            if (item.itemId == ID_TEMA) mostrarTemas()
            true
        }
        menu.show()
    }

    // Janela com as três opções de tema (a atual vem marcada)
    private fun mostrarTemas() {
        val modos = arrayOf(Tema.CLARO, Tema.ESCURO, Tema.SISTEMA)
        val nomes = arrayOf("Claro", "Escuro", "Sistema")
        val atual = modos.indexOf(Tema.guardado(requireContext())).coerceAtLeast(0)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Tema")
            .setSingleChoiceItems(nomes, atual) { janela, escolha ->
                janela.dismiss()
                // Se o modo mudar, o Android recria o ecrã sozinho
                if (modos[escolha] != Tema.guardado(requireContext())) {
                    Tema.escolher(requireContext(), modos[escolha])
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun pedirConfirmacaoLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Terminar sessão")
            .setMessage("Tens a certeza de que queres terminar a sessão?")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Terminar sessão") { _, _ ->
                FirebaseAuth.getInstance().signOut()
                findNavController().navigate(R.id.action_profile_to_login)
            }
            .show()
    }

    override fun onDestroyView() {
        listener?.remove() // pára de ouvir quando o ecrã fecha
        super.onDestroyView()
    }

    companion object {
        private const val ID_TEMA = 1
        private const val NOME_MIN = 2
        private const val NOME_MAX = 40
    }
}
