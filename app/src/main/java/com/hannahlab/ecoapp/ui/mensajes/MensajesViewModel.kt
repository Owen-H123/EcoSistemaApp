package com.hannahlab.ecoapp.ui.mensajes

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hannahlab.ecoapp.data.repository.ContactoRepository
import com.hannahlab.ecoapp.data.repository.FirestoreContactoRepository
import com.hannahlab.ecoapp.data.repository.MensajeRecibido
import com.hannahlab.ecoapp.ecoApp
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.mensajeDeDatos
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Mensajes que han enviado los clientes desde Contáctanos. Solo el administrador entra a esta pantalla. */
class MensajesViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val repositorio: ContactoRepository = FirestoreContactoRepository()

    val esAdmin: Boolean = aplicacion.ecoApp.session.esAdmin

    /** Lista en vivo, de la más reciente a la más antigua. */
    val mensajes: StateFlow<Estado<List<MensajeRecibido>>> = repositorio.observarRecibidos()
        .map<List<MensajeRecibido>, Estado<List<MensajeRecibido>>> { Estado.Exito(it) }
        .catch { emit(Estado.Error(mensajeDeDatos((it as? Exception) ?: RuntimeException(it)))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_MS), Estado.Cargando)

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
