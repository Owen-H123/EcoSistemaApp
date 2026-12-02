package com.hannahlab.ecoapp.ui.main.fragments

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hannahlab.ecoapp.data.local.entity.MensajeContacto
import com.hannahlab.ecoapp.data.repository.ContactoRepository
import com.hannahlab.ecoapp.data.repository.FirestoreContactoRepository
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.mensajeDeDatos
import com.hannahlab.ecoapp.ui.ejecutar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Formulario de contacto: envía el mensaje a Firestore y cuenta los que ha enviado la cuenta. */
class ContactoViewModel : ViewModel() {

    private val repositorio: ContactoRepository = FirestoreContactoRepository()

    private val _envio = MutableStateFlow<Estado<Boolean>>(Estado.Reposo)

    /** `true` si el servidor confirmó el mensaje, `false` si quedó pendiente por falta de conexión. */
    val envio: StateFlow<Estado<Boolean>> = _envio

    /** Mensajes enviados por la cuenta; nulo mientras no se pueda leer, y entonces no se muestra. */
    val enviados: StateFlow<Int?> = repositorio.contarEnviados()
        .map<Int, Int?> { it }
        .catch { Log.w("Contactos", "No se pudo contar los mensajes", it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_MS), null)

    fun enviar(mensaje: MensajeContacto) {
        viewModelScope.launch {
            _envio.ejecutar(::mensajeDeDatos) { repositorio.enviar(mensaje) }
        }
    }

    fun consumir() {
        _envio.value = Estado.Reposo
    }

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
