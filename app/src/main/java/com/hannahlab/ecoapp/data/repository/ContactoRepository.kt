package com.hannahlab.ecoapp.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.hannahlab.ecoapp.data.auth.esperar
import com.hannahlab.ecoapp.data.local.entity.MensajeContacto
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withTimeoutOrNull

/** Mensaje del formulario de contacto tal como lo lee el administrador. */
data class MensajeRecibido(
    val id: String,
    val nombre: String,
    val correo: String,
    val telefono: String,
    val asunto: String,
    val mensaje: String,
    /** Milisegundos desde 1970; nulo mientras el servidor no le pone fecha. */
    val fecha: Long?,
)

interface ContactoRepository {
    /** Devuelve false si el mensaje quedó pendiente de enviarse por falta de conexión. */
    suspend fun enviar(mensaje: MensajeContacto): Boolean

    /** Cantidad de mensajes enviados por la cuenta actual; sin sesión no emite nada. */
    fun contarEnviados(): Flow<Int>

    /** Los mensajes más recientes de todos los clientes. Solo el administrador puede leerlos. */
    fun observarRecibidos(): Flow<List<MensajeRecibido>>
}

/** Mensajes del formulario de contacto en la colección `mensajes` de Firestore. */
class FirestoreContactoRepository : ContactoRepository {

    private val mensajes = FirebaseFirestore.getInstance().collection("mensajes")

    /** Cuenta que escribe, o nulo si el mensaje lo envía alguien sin sesión iniciada. */
    private val uid: String?
        get() = FirebaseAuth.getInstance().currentUser?.uid

    override suspend fun enviar(mensaje: MensajeContacto): Boolean {
        val datos = mutableMapOf<String, Any>(
            "nombre" to mensaje.nombre,
            "correo" to mensaje.correo,
            "telefono" to mensaje.telefono,
            "asunto" to mensaje.asunto,
            "mensaje" to mensaje.mensaje,
            "creadoEn" to FieldValue.serverTimestamp(),
        )
        uid?.let { datos["uid"] = it }
        val tarea = mensajes.add(datos)
        return withTimeoutOrNull(ESPERA_MS) { tarea.esperar(); true } ?: false
    }

    override fun contarEnviados(): Flow<Int> {
        val cuenta = uid ?: return emptyFlow()
        return callbackFlow {
            val oyente = mensajes.whereEqualTo("uid", cuenta).addSnapshotListener { consulta, error ->
                if (error != null) close(error) else trySend(consulta?.size() ?: 0)
            }
            awaitClose { oyente.remove() }
        }
    }

    override fun observarRecibidos(): Flow<List<MensajeRecibido>> = callbackFlow {
        val oyente = mensajes.orderBy("creadoEn", Query.Direction.DESCENDING)
            .limit(LIMITE_RECIBIDOS)
            .addSnapshotListener { consulta, error ->
                if (error != null) close(error)
                else trySend(consulta?.documents.orEmpty().map { it.aMensajeRecibido() })
            }
        awaitClose { oyente.remove() }
    }

    private fun DocumentSnapshot.aMensajeRecibido() = MensajeRecibido(
        id = id,
        nombre = getString("nombre").orEmpty(),
        correo = getString("correo").orEmpty(),
        telefono = getString("telefono").orEmpty(),
        asunto = getString("asunto").orEmpty(),
        mensaje = getString("mensaje").orEmpty(),
        fecha = getTimestamp("creadoEn", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time,
    )

    private companion object {
        const val ESPERA_MS = 10_000L
        const val LIMITE_RECIBIDOS = 200L
    }
}
