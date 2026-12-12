package pt.ubi.pdm.projeto.data

import android.os.SystemClock
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

// Cada telemóvel tem o relógio um pouco diferente, por isso os temporizadores dos lobbies
// (fecho e janela de cancelamento) usam a hora do servidor do Firestore.
//
// Como funciona: escreve-se um serverTimestamp no perfil e lê-se de volta. A diferença
// entre essa hora e a do telemóvel (a meio do pedido) é o "desvio". Depois,
// agoraMs() = hora do telemóvel + desvio, igual em todos os dispositivos.
object RelogioServidor {

    @Volatile private var desvioMs = 0L
    private var aSincronizar = false
    private var inicioPedido = 0L            // SystemClock.elapsedRealtime() do último pedido
    private const val TIMEOUT_MS = 15_000L   // sem rede, o pedido fica pendente: volta-se a tentar
    private const val MAX_IDA_VOLTA_MS = 5_000L   // pedidos lentos dão um desvio pouco fiável

    fun agoraMs(): Long = System.currentTimeMillis() + desvioMs
    fun agora(): Timestamp {
        val ms = agoraMs()
        return Timestamp(ms / 1000, ((ms % 1000) * 1_000_000).toInt())
    }

    // Pode ser chamado as vezes que se quiser (ao abrir a app, ao iniciar sessão...)
    fun sincronizar() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val agoraReal = SystemClock.elapsedRealtime()
        if (aSincronizar && agoraReal - inicioPedido < TIMEOUT_MS) return
        aSincronizar = true
        inicioPedido = agoraReal

        val ref = FirebaseFirestore.getInstance().collection("users").document(uid)
        val t0 = System.currentTimeMillis()
        val e0 = SystemClock.elapsedRealtime()
        ref.update("relogio", FieldValue.serverTimestamp())
            .addOnSuccessListener {
                val idaVolta = SystemClock.elapsedRealtime() - e0
                val t1 = t0 + idaVolta
                ref.get(Source.SERVER)
                    .addOnSuccessListener { doc ->
                        val servidor = doc.getTimestamp("relogio")
                        if (servidor != null && idaVolta < MAX_IDA_VOLTA_MS) {
                            // A hora do servidor corresponde ao meio do pedido
                            desvioMs = servidor.toDate().time - (t0 + t1) / 2
                        }
                        aSincronizar = false
                    }
                    .addOnFailureListener { aSincronizar = false }
            }
            .addOnFailureListener { aSincronizar = false }
    }
}
