package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController

class LoginFragment : Fragment(R.layout.fragment_login) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        // Temporário: o login a sério vem no passo 2
        view.findViewById<Button>(R.id.btnTemp).setOnClickListener {
            findNavController().navigate(R.id.action_login_to_home)
        }
    }
}