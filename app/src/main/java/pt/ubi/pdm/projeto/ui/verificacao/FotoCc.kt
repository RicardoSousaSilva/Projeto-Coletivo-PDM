package pt.ubi.pdm.projeto.ui.verificacao

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.roundToInt

// Fotos do Cartão de Cidadão. Ficam em ficheiros temporários (cache) até serem submetidas.
// Tal como a foto de perfil, vão para o Firestore em Base64, mas com mais resolução:
// o texto do cartão tem de ser legível.
object FotoCc {

    enum class Lado(val ficheiro: String) {
        FRENTE("cc_frente.jpg"),
        VERSO("cc_verso.jpg")
    }

    private const val LADO_MAX = 1280               // px, no lado maior
    private const val MAX_CARACTERES = 500_000      // abaixo do limite de 1 MiB de um documento

    private fun pasta(contexto: Context) = File(contexto.cacheDir, "cc").apply { mkdirs() }

    fun ficheiro(contexto: Context, lado: Lado) = File(pasta(contexto), lado.ficheiro)

    // Endereço onde a app da câmara vai escrever a foto (ver file_paths.xml e o FileProvider
    // no AndroidManifest). Apaga a foto anterior desse lado para não ficar uma imagem velha
    // se o utilizador cancelar a câmara.
    fun uriParaCamara(contexto: Context, lado: Lado): Uri {
        val f = ficheiro(contexto, lado)
        f.delete()
        return FileProvider.getUriForFile(contexto, "${contexto.packageName}.fileprovider", f)
    }

    fun existe(contexto: Context, lado: Lado): Boolean {
        val f = ficheiro(contexto, lado)
        return f.exists() && f.length() > 0
    }

    fun limpar(contexto: Context) {
        pasta(contexto).listFiles()?.forEach { it.delete() }
    }

    // Bloqueante: chamar fora da thread principal.
    // O ImageDecoder já aplica a rotação (EXIF) que a câmara guardou.
    private fun abrir(f: File, ladoMax: Int): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { decoder, info, _ ->
            val maior = maxOf(info.size.width, info.size.height)
            if (maior > ladoMax) {
                val escala = ladoMax.toFloat() / maior
                decoder.setTargetSize(
                    (info.size.width * escala).roundToInt().coerceAtLeast(1),
                    (info.size.height * escala).roundToInt().coerceAtLeast(1)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    // Bloqueante. Imagem pequena para mostrar no ecrã. Null se o ficheiro não abrir.
    fun miniatura(contexto: Context, lado: Lado): Bitmap? =
        try { abrir(ficheiro(contexto, lado), 640) } catch (e: Exception) { null }

    // Bloqueante. Reduz, comprime em JPEG e devolve em Base64, pronto a guardar.
    fun prepararParaGuardar(contexto: Context, lado: Lado): String {
        val bitmap = abrir(ficheiro(contexto, lado), LADO_MAX)
        var qualidade = 85
        while (true) {
            val saida = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, qualidade, saida)
            val texto = Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
            if (texto.length <= MAX_CARACTERES || qualidade <= 40) return texto
            qualidade -= 15
        }
    }
}
