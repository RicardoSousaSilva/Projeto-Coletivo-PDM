package pt.ubi.pdm.projeto.ui.lobby

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.Timestamp
import pt.ubi.pdm.projeto.data.RelogioServidor
import com.google.firebase.auth.FirebaseAuth
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Lobby
import pt.ubi.pdm.projeto.data.LobbyRepository
import android.location.LocationManager
import androidx.core.location.LocationManagerCompat

class CriarLobbyFragment : Fragment(R.layout.fragment_criar_lobby) {

    private val repo = LobbyRepository()
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(requireContext()) }

    private var recolhaLat = 0.0
    private var recolhaLng = 0.0
    private var preco = 0.0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val args = requireArguments()
        val destino = args.getString("destinoNome") ?: ""
        val destLat = args.getDouble("destinoLat")
        val destLng = args.getDouble("destinoLng")
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        val txtPreco = view.findViewById<TextView>(R.id.txtPreco)
        val btnCriar = view.findViewById<Button>(R.id.btnCriar)
        val progress = view.findViewById<ProgressBar>(R.id.progress)
        val etRecolha = view.findViewById<TextInputEditText>(R.id.etRecolha)
        val rgTempo = view.findViewById<RadioGroup>(R.id.rgTempo)
        val rgJanela = view.findViewById<RadioGroup>(R.id.rgJanela)

        view.findViewById<TextView>(R.id.txtDestino).text = "Destino: $destino"
        txtPreco.text = "A obter a tua localização…"

        // A recolha é a localização atual; o preço depende da distância ao destino
        obterRecolha(view) { lat, lng ->
            recolhaLat = lat
            recolhaLng = lng
            preco = estimarPreco(lat, lng, destLat, destLng)
            txtPreco.text = "Preço estimado: %.2f € no total".format(preco)
            btnCriar.isEnabled = uid != null
        }

        btnCriar.setOnClickListener {
            if (uid == null) return@setOnClickListener
            val minutos = when (rgTempo.checkedRadioButtonId) {
                R.id.rbT1 -> 1
                R.id.rbT2 -> 2
                R.id.rbT10 -> 10
                else -> 5
            }
            val janela = when (rgJanela.checkedRadioButtonId) {
                R.id.rbJ5 -> 5
                R.id.rbJ15 -> 15
                else -> 10
            }
            val lobby = Lobby(
                criadorUid = uid,
                recolhaLat = recolhaLat,
                recolhaLng = recolhaLng,
                recolhaNome = etRecolha.text.toString().trim().ifEmpty { "Localização atual" },
                destino = destino,
                destinoLat = destLat,
                destinoLng = destLng,
                fechaEm = Timestamp(RelogioServidor.agora().seconds + minutos * 60L, 0),
                lotacao = 4,
                estado = "aberto",
                membros = listOf(uid),   // o criador entra logo
                precoTotal = preco,
                janelaCancelS = janela
            )

            btnCriar.isEnabled = false
            progress.visibility = View.VISIBLE
            repo.criar(lobby) { id, erro ->
                if (!isAdded) return@criar
                progress.visibility = View.GONE
                if (erro != null || id == null) {
                    btnCriar.isEnabled = true
                    Snackbar.make(view, erro ?: "Erro ao criar o lobby.", Snackbar.LENGTH_LONG).show()
                } else {
                    // Segue para o lobby e tira este ecrã da pilha
                    findNavController().navigate(
                        R.id.lobbyFragment,
                        bundleOf("lobbyId" to id),
                        navOptions { popUpTo(R.id.criarLobbyFragment) { inclusive = true } }
                    )
                }
            }
        }
    }

    // Preço simulado (não há API da Uber): base + valor por km. A distância em
    // linha reta é multiplicada por 1,3 para aproximar a distância por estrada.
    private fun estimarPreco(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = FloatArray(1)
        Location.distanceBetween(lat1, lng1, lat2, lng2, r)
        val km = r[0] / 1000.0 * 1.3
        return Math.round((2.50 + 0.90 * km) * 100) / 100.0
    }

    @SuppressLint("MissingPermission")
    private fun obterRecolha(view: View, aoObter: (Double, Double) -> Unit) {
        val ctx = requireContext()
        val txtPreco = view.findViewById<TextView>(R.id.txtPreco)

        // Sem localização não se cria o lobby: a recolha tem de ser verdadeira
        fun semLocalizacao(motivo: String) {
            if (!isAdded) return
            txtPreco.text = motivo
            Snackbar.make(view, motivo, Snackbar.LENGTH_INDEFINITE)
                .setAction("Tentar de novo") { obterRecolha(view, aoObter) }
                .show()
        }

        val temPermissao =
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                    PackageManager.PERMISSION_GRANTED
        if (!temPermissao) {
            semLocalizacao("Sem permissão de localização. Permite-a nas definições da app.")
            return
        }
        val gerente = ctx.getSystemService(LocationManager::class.java)
        if (!LocationManagerCompat.isLocationEnabled(gerente)) {
            semLocalizacao("Liga a localização (GPS) para criar o lobby.")
            return
        }

        txtPreco.text = "A obter a tua localização…"
        fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { l ->
                if (!isAdded) return@addOnSuccessListener
                if (l != null) aoObter(l.latitude, l.longitude)
                else semLocalizacao("Não foi possível obter a tua localização.")
            }
            .addOnFailureListener { semLocalizacao("Não foi possível obter a tua localização.") }
    }
}