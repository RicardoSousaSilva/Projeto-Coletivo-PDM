package pt.ubi.pdm.projeto.ui.map

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Filter
import android.widget.Filterable
import android.widget.TextView
import pt.ubi.pdm.projeto.data.LocalPesquisado

// Lista de sugestões da barra de pesquisa.
class SugestoesAdapter(private val contexto: Context) : BaseAdapter(), Filterable {

    private var lista: List<LocalPesquisado> = emptyList()

    fun atualizar(novas: List<LocalPesquisado>) {
        lista = novas
        notifyDataSetChanged()
    }

    // Verdadeiro se o texto é exatamente o nome de uma sugestão (ou seja, foi escolhida)
    fun temNome(texto: String): Boolean = lista.any { it.nome == texto }

    override fun getCount() = lista.size
    override fun getItem(position: Int): LocalPesquisado = lista[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val linha = (convertView as? TextView) ?: LayoutInflater.from(contexto)
            .inflate(android.R.layout.simple_dropdown_item_1line, parent, false) as TextView
        linha.text = lista[position].nome
        return linha
    }

    // Filtro que não filtra: a lista já vem filtrada do servidor.
    // Sem isto, o Android esconderia sugestões que não começam pelo texto escrito.
    override fun getFilter(): Filter = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults =
            FilterResults().apply { values = lista; count = lista.size }

        override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
            notifyDataSetChanged()
        }

        // Texto que fica no campo quando se escolhe uma sugestão
        override fun convertResultToString(resultValue: Any?): CharSequence =
            (resultValue as LocalPesquisado).nome
    }
}