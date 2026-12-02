package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController

class HomeFragment : Fragment(R.layout.fragment_home) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<Button>(R.id.btnPerfil).setOnClickListener {
            findNavController().navigate(R.id.action_home_to_profile)
        }
    }
}