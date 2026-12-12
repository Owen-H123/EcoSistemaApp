package com.hannahlab.ecoapp.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Source
import com.hannahlab.ecoapp.data.auth.esperar
import com.hannahlab.ecoapp.data.local.SeedData
import com.hannahlab.ecoapp.data.local.dao.UsuarioDao
import com.hannahlab.ecoapp.data.local.entity.Usuario
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** El servidor no respondió a tiempo. */
class SinRespuestaException : Exception()

/** Ya hay un trabajador con ese correo. */
class FichaExistenteException : Exception()

/**
 * Fichas recibidas de Firestore. [confirmada] es verdadera cuando las confirmó el servidor
 * y no solo la copia en caché del equipo, que puede estar incompleta.
 */
data class FichasRecibidas(val fichas: List<Usuario>, val confirmada: Boolean)

/**
 * Ficha de cada trabajador (cargo, tarifa y meta) en Firestore: `trabajadores/{correo}`.
 * Firestore manda y Room guarda una copia, que es la que leen las pantallas del panel.
 */
class TrabajadoresRepository(
    private val context: Context,
    private val usuarioDao: UsuarioDao,
) {
    private val fichas by lazy { FirebaseFirestore.getInstance().collection(COLECCION) }

    /** Usuario local en vivo; es la copia en Room que leen las pantallas. */
    fun observarUsuario(id: Long): Flow<Usuario?> = usuarioDao.observeById(id)

    /** Trabajadores activos en vivo, desde la copia en Room. */
    fun observarActivos(): Flow<List<Usuario>> = usuarioDao.observeActivos()

    suspend fun buscar(id: Long): Usuario? = usuarioDao.findById(id)

    /** Crea la ficha propia si todavía no existe. Un trabajador siempre nace sin tarifa. */
    suspend fun asegurarFicha(usuario: Usuario) {
        val referencia = fichas.document(usuario.correo)
        if (referencia.get().esperar().exists()) return
        val propia = if (usuario.esAdmin) {
            usuario
        } else {
            usuario.copy(cargo = Usuario.CARGO_POR_DEFECTO, tarifaHora = 0.0, activo = true)
        }
        referencia.set(propia.aFicha()).esperar()
    }

    /** Deja listos los datos al abrir el panel. Si falla, la sincronización igual continúa. */
    suspend fun preparar(usuarioId: Long) {
        val usuario = usuarioDao.findById(usuarioId) ?: return
        try {
            withTimeoutOrNull(ESPERA_MS) {
                if (usuario.esAdmin) subirDemostracion()
                asegurarFicha(usuario)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(ETIQUETA, "No se pudieron preparar las fichas", e)
        }
    }

    /**
     * Guarda la ficha de un trabajador (solo admin).
     * Devuelve false si quedó pendiente de enviarse por falta de conexión.
     */
    suspend fun guardar(usuario: Usuario): Boolean {
        val tarea = fichas.document(usuario.correo).set(usuario.aFicha())
        val confirmado = withTimeoutOrNull(ESPERA_MS) { tarea.esperar(); true } ?: false
        usuarioDao.update(usuario)
        return confirmado
    }

    /**
     * Alta de un trabajador (solo admin): crea su cuenta y su ficha.
     * Un correo que ya tiene ficha se rechaza, aunque todavía no tenga cuenta.
     * La cuenta se crea en una segunda instancia de Firebase para no cerrar la sesión del admin.
     */
    suspend fun crear(nuevo: Usuario, contrasena: String) {
        exigirCorreoSinFicha(nuevo.correo)
        val auth = authDeAltas()
        try {
            val cuenta = checkNotNull(auth.createUserWithEmailAndPassword(nuevo.correo, contrasena).esperar().user)
            try {
                val cambios = UserProfileChangeRequest.Builder().setDisplayName(nuevo.nombre).build()
                cuenta.updateProfile(cambios).esperar()
                crearFicha(nuevo)
            } catch (e: Exception) {
                // Sin ficha, la cuenta se elimina para que el alta se pueda repetir
                withContext(NonCancellable) {
                    runCatching { cuenta.delete().esperar() }
                }
                throw e
            }
            guardarLocal(nuevo)
        } finally {
            auth.signOut()
        }
    }

    /** Se consulta al servidor: la copia local puede no conocer una ficha creada desde otro equipo. */
    private suspend fun exigirCorreoSinFicha(correo: String) {
        val ficha = withTimeoutOrNull(ESPERA_MS) { fichas.document(correo).get(Source.SERVER).esperar() }
            ?: throw SinRespuestaException()
        if (ficha.exists()) throw FichaExistenteException()
    }

    /**
     * Escribe la ficha solo si el correo sigue libre. Se usa una transacción porque no deja
     * escrituras en cola: sin conexión falla, y no hay envío posterior que pise otros datos.
     */
    private suspend fun crearFicha(nuevo: Usuario) {
        val referencia = fichas.document(nuevo.correo)
        val creada = referencia.firestore.runTransaction { transaccion ->
            val libre = !transaccion.get(referencia).exists()
            if (libre) transaccion.set(referencia, nuevo.aFicha())
            libre
        }.esperar()
        if (!creada) throw FichaExistenteException()
    }

    private fun authDeAltas(): FirebaseAuth {
        val app = FirebaseApp.getApps(context).firstOrNull { it.name == APP_DE_ALTAS }
            ?: FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, APP_DE_ALTAS)
        return FirebaseAuth.getInstance(app)
    }

    /** Sube a Firestore los trabajadores de demostración que aún no estén. */
    private suspend fun subirDemostracion() {
        SeedData.correosDeTrabajadores().forEach { correo ->
            val local = usuarioDao.findByCorreo(correo) ?: return@forEach
            val referencia = fichas.document(correo)
            // Se consulta al servidor para no pisar una ficha que esta copia local no conozca
            if (!referencia.get(Source.SERVER).esperar().exists()) referencia.set(local.aFicha()).esperar()
        }
    }

    /** Fichas en vivo. El admin recibe todo el equipo; el resto, solo la suya. */
    fun cambios(usuario: Usuario): Flow<FichasRecibidas> = callbackFlow {
        // Con MetadataChanges.INCLUDE llega también el aviso de que el servidor confirmó la lista
        val oyente = if (usuario.esAdmin) {
            fichas.addSnapshotListener(MetadataChanges.INCLUDE) { consulta, error ->
                if (error != null) {
                    close(error)
                } else {
                    val lista = consulta?.documents?.mapNotNull { it.aTrabajador() }.orEmpty()
                    trySend(FichasRecibidas(lista, confirmada = consulta?.metadata?.isFromCache == false))
                }
            }
        } else {
            fichas.document(usuario.correo).addSnapshotListener(MetadataChanges.INCLUDE) { documento, error ->
                if (error != null) {
                    close(error)
                } else {
                    val lista = listOfNotNull(documento?.aTrabajador())
                    trySend(FichasRecibidas(lista, confirmada = documento?.metadata?.isFromCache == false))
                }
            }
        }
        awaitClose { oyente.remove() }
    }

    /**
     * Quita de Room a quien ya no tiene ficha en Firestore, como un trabajador creado en una versión
     * anterior que solo existía en este equipo. Se conserva siempre a quien tiene la sesión iniciada.
     * Llamar solo con una lista [FichasRecibidas.confirmada] por el servidor.
     */
    suspend fun quitarSinFicha(fichas: List<Usuario>, conservarId: Long) {
        usuarioDao.borrarFueraDe(conservarId, fichas.map { it.correo })
    }

    /** Crea o actualiza en Room la copia de una ficha. */
    suspend fun guardarLocal(ficha: Usuario) {
        val existente = usuarioDao.findByCorreo(ficha.correo)
        if (existente == null) {
            usuarioDao.insert(ficha)
            return
        }
        // El id, el rol y la contraseña local no vienen de la ficha
        val actualizado = existente.copy(
            nombre = ficha.nombre,
            cargo = ficha.cargo,
            tarifaHora = ficha.tarifaHora,
            metaHoras = ficha.metaHoras,
            activo = ficha.activo,
        )
        if (actualizado != existente) usuarioDao.update(actualizado)
    }

    private fun Usuario.aFicha() = mapOf(
        "nombre" to nombre,
        "cargo" to cargo,
        "tarifaHora" to tarifaHora,
        "metaHoras" to metaHoras,
        "activo" to activo,
    )

    private fun DocumentSnapshot.aTrabajador(): Usuario? {
        val nombre = getString("nombre") ?: return null
        return Usuario(
            nombre = nombre,
            correo = id,
            contrasenaHash = "",
            rol = Usuario.ROL_DEVELOPER,
            cargo = getString("cargo").orEmpty(),
            tarifaHora = getDouble("tarifaHora") ?: 0.0,
            metaHoras = getDouble("metaHoras") ?: Usuario.META_POR_DEFECTO,
            activo = getBoolean("activo") ?: true,
        )
    }

    private companion object {
        const val COLECCION = "trabajadores"
        const val APP_DE_ALTAS = "altas"
        const val ESPERA_MS = 10_000L
        const val ETIQUETA = "Trabajadores"
    }
}
