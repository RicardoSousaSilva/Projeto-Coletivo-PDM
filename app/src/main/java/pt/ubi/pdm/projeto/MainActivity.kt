package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.fragment.NavHostFragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import org.osmdroid.config.Configuration
import pt.ubi.pdm.projeto.data.RelogioServidor
import pt.ubi.pdm.projeto.ui.nav.Abas
import pt.ubi.pdm.projeto.ui.nav.irParaAba

class MainActivity : AppCompatActivity() {

    // Sempre que a app volta ao ecrã, acerta outra vez o relógio com o servidor
    override fun onStart() {
        super.onStart()
        RelogioServidor.sincronizar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        Tema.aplicarGuardado(this)
        super.onCreate(savedInstanceState)

        // (Pessoa B) Configuração do osmdroid, antes de criar qualquer MapView
        val cfg = Configuration.getInstance()
        cfg.load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
        cfg.userAgentValue = packageName

        setContentView(R.layout.activity_main)

        val raiz = findViewById<View>(R.id.raiz)
        val barra = findViewById<BottomNavigationView>(R.id.barraAbas)
        var destinoEAba = false   // o ecrã atual é uma aba?

        ViewCompat.setOnApplyWindowInsetsListener(raiz) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val tecladoAberto = insets.isVisible(WindowInsetsCompat.Type.ime())
            val teclado = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom
            // Com o teclado aberto esconde a barra de abas, senão ela sobe com o teclado
            // e tapa o campo de pesquisa e as sugestões
            barra.visibility = if (destinoEAba && !tecladoAberto) View.VISIBLE else View.GONE
            val fundo = if (barra.visibility == View.VISIBLE) 0 else maxOf(b.bottom, teclado)
            v.setPadding(b.left, b.top, b.right, fundo)
            insets
        }

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host) as NavHostFragment
        val navController = navHost.navController

        // Define sempre o grafo. Quando a Activity é recriada (mudança de tema, rotação),
        // o NavController repõe aqui a pilha de ecrãs que tinha guardado, e o destino
        // inicial só conta se não houver estado guardado.
        val graph = navController.navInflater.inflate(R.navigation.nav_graph)
        graph.setStartDestination(
            // Mesmo com sessão iniciada, passa primeiro pela verificação do CC
            // (se já estiver verificado, segue logo para o ecrã principal)
            if (FirebaseAuth.getInstance().currentUser != null) R.id.verificacaoCcFragment
            else R.id.loginFragment
        )
        navController.setGraph(graph, null)

        // Barra de abas: os ids dos itens são os ids dos destinos
        barra.setOnItemSelectedListener { item ->
            navController.irParaAba(item.itemId)
            true
        }

        navController.addOnDestinationChangedListener { _, destino, _ ->
            destinoEAba = destino.id in Abas.ordem
            barra.menu.findItem(destino.id)?.isChecked = true
            ViewCompat.requestApplyInsets(raiz)   // recalcula a visibilidade da barra e o espaço
        }
    }
}