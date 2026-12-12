package pt.ubi.pdm.projeto.ui.perfil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.drawable.RoundedBitmapDrawableFactory
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

// Fotos de perfil. O Cloud Storage do Firebase já não está disponível no plano gratuito,
// por isso a foto é reduzida para 256x256, comprimida em JPEG e guardada como texto
// (Base64) no próprio documento users/{uid}, campo "foto".
object Avatar {

    private const val LADO = 256                  // px
    private const val MAX_CARACTERES = 100_000    // bem abaixo do limite de 1 MiB de um documento

    // Bloqueante: chamar fora da thread principal. Devolve a foto pronta a guardar.
    fun prepararFoto(contexto: Context, uri: Uri): String {
        val origem = ImageDecoder.createSource(contexto.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(origem) { decoder, info, _ ->
            // Abre já reduzida (o lado mais curto fica com LADO px): poupa memória
            val escala = LADO.toFloat() / minOf(info.size.width, info.size.height)
            if (escala < 1f) {
                decoder.setTargetSize(
                    (info.size.width * escala).roundToInt().coerceAtLeast(LADO),
                    (info.size.height * escala).roundToInt().coerceAtLeast(LADO)
                )
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

        // Corta um quadrado ao centro e põe-no a LADO x LADO
        val lado = minOf(bitmap.width, bitmap.height)
        val quadrado = Bitmap.createBitmap(
            bitmap, (bitmap.width - lado) / 2, (bitmap.height - lado) / 2, lado, lado
        )
        val reduzido = if (lado != LADO) Bitmap.createScaledBitmap(quadrado, LADO, LADO, true) else quadrado

        // Comprime em JPEG; se ficar grande, baixa a qualidade
        var qualidade = 85
        while (true) {
            val saida = ByteArrayOutputStream()
            reduzido.compress(Bitmap.CompressFormat.JPEG, qualidade, saida)
            val texto = Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
            if (texto.length <= MAX_CARACTERES || qualidade <= 40) return texto
            qualidade -= 15
        }
    }

    // Transforma o texto guardado num desenho redondo. Devolve null se não houver foto.
    fun paraDrawable(contexto: Context, base64: String): Drawable? {
        if (base64.isEmpty()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            RoundedBitmapDrawableFactory.create(contexto.resources, bitmap).apply { isCircular = true }
        } catch (e: IllegalArgumentException) {
            null   // texto inválido: usa o avatar padrão
        }
    }
}