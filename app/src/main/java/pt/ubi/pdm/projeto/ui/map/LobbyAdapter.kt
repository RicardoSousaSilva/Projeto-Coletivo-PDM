package pt.ubi.pdm.projeto.ui.map

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Lobby
import java.util.Locale

// Lista de lobbies da folha. A lista é pequena, por isso basta notifyDataSetChanged().
class LobbyAdapter(private val aoClicar: (Lobby) -> Unit) :
    RecyclerView.Adapter<LobbyAdapter.LinhaViewHolder>() {

    private var lista: List<Lobby> = emptyList()

    fun atualizar(nova: List<Lobby>) {
        lista = nova
        notifyDataSetChanged()
    }

    class LinhaViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val titulo: TextView = v.findViewById(R.id.tvTitulo)
        val detalhe: TextView = v.findViewById(R.id.tvDetalhe)
        val preco: TextView = v.findViewById(R.id.tvPreco)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = LinhaViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_lobby, parent, false)
    )

    override fun getItemCount() = lista.size

    override fun onBindViewHolder(holder: LinhaViewHolder, position: Int) {
        val lobby = lista[position]
        val origem = if (lobby.recolhaNome.isNotEmpty()) "${lobby.recolhaNome} → " else "→ "
        holder.titulo.text = origem + lobby.destino
        holder.detalhe.text = "${lobby.membros.size}/${lobby.lotacao} lugares ocupados"
        holder.preco.text = String.format(
            Locale.forLanguageTag("pt-PT"), "%.2f €", lobby.precoPorPessoa()
        )
        holder.itemView.setOnClickListener { aoClicar(lobby) }
    }
}