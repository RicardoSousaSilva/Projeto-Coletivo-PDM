package pt.ubi.pdm.projeto.ui.perfil

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import pt.ubi.pdm.projeto.R
import pt.ubi.pdm.projeto.data.Viagem
import java.text.SimpleDateFormat
import java.util.Locale

// Lista das viagens feitas (lobbies pagos). A lista é pequena: notifyDataSetChanged() basta.
class ViagemAdapter(private val aoClicar: (Viagem) -> Unit) : RecyclerView.Adapter<ViagemAdapter.LinhaViewHolder>() {

    private var lista: List<Viagem> = emptyList()
    private val pt = Locale.forLanguageTag("pt-PT")
    private val formatoData = SimpleDateFormat("dd/MM/yyyy HH:mm", pt)

    fun atualizar(nova: List<Viagem>) {
        lista = nova
        notifyDataSetChanged()
    }

    class LinhaViewHolder(v: View) : RecyclerView.ViewHolder(v) {
        val titulo: TextView = v.findViewById(R.id.tvViagemTitulo)
        val detalhe: TextView = v.findViewById(R.id.tvViagemDetalhe)
        val valor: TextView = v.findViewById(R.id.tvViagemValor)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = LinhaViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_viagem, parent, false)
    )

    override fun getItemCount() = lista.size

    override fun onBindViewHolder(holder: LinhaViewHolder, position: Int) {
        val viagem = lista[position]
        val lobby = viagem.lobby
        val origem = if (lobby.recolhaNome.isNotEmpty()) "${lobby.recolhaNome} → " else "→ "
        holder.titulo.text = origem + lobby.destino

        val data = viagem.pagoEm?.toDate()?.let { formatoData.format(it) } ?: "—"
        holder.detalhe.text = "$data · ${lobby.membros.size} pessoas"
        holder.valor.text = String.format(pt, "%.2f €", viagem.valor)
        holder.itemView.setOnClickListener { aoClicar(viagem) }
    }
}