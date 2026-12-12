package pt.ubi.pdm.projeto

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.GoogleAuthProvider

class AuthRepository {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // callback: null = sucesso, texto = mensagem de erro
    fun login(email: String, password: String, onResult: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, password)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(traduzErro(it)) }
    }

    fun register(nome: String, email: String, password: String, onResult: (String?) -> Unit) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                val uid = result.user!!.uid
                // Perfil inicial do utilizador em users/{uid}
                val perfil = hashMapOf(
                    "nome" to nome,
                    "email" to email,
                    "notaMedia" to 0.0,
                    "numAvaliacoes" to 0,
                    "ccVerificado" to false
                )
                db.collection("users").document(uid).set(perfil)
                    .addOnSuccessListener { onResult(null) }
                    .addOnFailureListener { onResult("Conta criada, mas falhou guardar o perfil: ${it.message}") }
            }
            .addOnFailureListener { onResult(traduzErro(it)) }
    }

    fun logout() = auth.signOut()

    private fun traduzErro(e: Exception): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "A palavra-passe tem de ter pelo menos 6 caracteres."
        is FirebaseAuthUserCollisionException -> "Já existe uma conta com este e-mail."
        is FirebaseAuthInvalidCredentialsException -> "E-mail ou palavra-passe incorretos."
        else -> "Erro: ${e.message ?: "tenta outra vez"}"
    }

    // Entra no Firebase com o token do Google. Se for a primeira vez, cria users/{uid}.
    fun loginComGoogle(idToken: String, onResult: (String?) -> Unit) {
        val credencial = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credencial)
            .addOnSuccessListener { result ->
                val user = result.user ?: return@addOnSuccessListener onResult("Erro: sem utilizador.")
                val ref = db.collection("users").document(user.uid)
                ref.get().addOnSuccessListener { doc ->
                    if (doc.exists()) {
                        onResult(null)
                    } else {
                        val perfil = hashMapOf(
                            "nome" to (user.displayName ?: "Utilizador"),
                            "email" to (user.email ?: ""),
                            "notaMedia" to 0.0,
                            "numAvaliacoes" to 0,
                            "ccVerificado" to false
                        )
                        ref.set(perfil)
                            .addOnSuccessListener { onResult(null) }
                            .addOnFailureListener { onResult("Falhou guardar o perfil: ${it.message}") }
                    }
                }.addOnFailureListener { onResult("Erro ao ler o perfil: ${it.message}") }
            }
            .addOnFailureListener { onResult(traduzErro(it)) }
    }
}