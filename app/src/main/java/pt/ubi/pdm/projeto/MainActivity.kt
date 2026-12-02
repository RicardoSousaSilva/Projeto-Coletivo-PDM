package pt.ubi.pdm.projeto

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host) as NavHostFragment
        val navController = navHost.navController

        // Só define o grafo na primeira criação (o Android restaura o estado depois)
        if (savedInstanceState == null) {
            val graph = navController.navInflater.inflate(R.navigation.nav_graph)
            // Se já há sessão iniciada, vai direto ao ecrã principal
            graph.setStartDestination(
                if (FirebaseAuth.getInstance().currentUser != null) R.id.homeFragment
                else R.id.loginFragment
            )
            navController.setGraph(graph, null)
        }
    }
}