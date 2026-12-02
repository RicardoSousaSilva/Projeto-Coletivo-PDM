package pt.ubi.pdm.projeto

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment

class PaymentFragment : Fragment(R.layout.fragment_payment) {
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val lobbyId = requireArguments().getString("lobbyId")
        view.findViewById<TextView>(R.id.txtLobby).text = "Pagamento do lobby $lobbyId"
    }
}