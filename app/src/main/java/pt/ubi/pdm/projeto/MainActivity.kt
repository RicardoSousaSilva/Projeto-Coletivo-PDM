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
import pt.ubi.pdm.projeto.ui.nav.Abas
import pt.ubi.pdm.projeto.ui.nav.irParaAba

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        Tema.aplicarGuardado(this)
        super.onCreate(savedInstanceState)

        // (Pessoa B) Configuração do osmdroid, antes de criar qualquer MapView
        val cfg = Configuration.getInstance()
        cfg.load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
        cfg.userAgentValue = packageName

        setContentView(R.layout.activity_main)

        // Respeita a barra de estado (topo). O fundo fica para a barra de abas tratar.
        ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(R.id.raiz)) { v, insets ->
            val b = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(b.left, b.top, b.right, 0)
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
            if (FirebaseAuth.getInstance().currentUser != null) R.id.homeFragment
            else R.id.loginFragment
        )
        navController.setGraph(graph, null)

        // Barra de abas: os ids dos itens são os ids dos destinos
        val barra = findViewById<BottomNavigationView>(R.id.barraAbas)
        barra.setOnItemSelectedListener { item ->
            navController.irParaAba(item.itemId)
            true
        }

        // Mostra a barra só nos ecrãs que são abas e marca a aba atual
        navController.addOnDestinationChangedListener { _, destino, _ ->
            barra.visibility = if (destino.id in Abas.ordem) View.VISIBLE else View.GONE
            barra.menu.findItem(destino.id)?.isChecked = true
        }
    }
}