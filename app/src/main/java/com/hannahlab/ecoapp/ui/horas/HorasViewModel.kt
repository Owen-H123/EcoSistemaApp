package com.hannahlab.ecoapp.ui.horas

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hannahlab.ecoapp.data.local.entity.RegistroHoras
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.ecoApp
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.mensajeDeDatos
import com.hannahlab.ecoapp.ui.ejecutar
import com.hannahlab.ecoapp.util.Fechas
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Formulario de horas: a quién se registran, la fecha elegida y el resultado de guardar. */
class HorasViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val app = aplicacion.ecoApp
    private val trabajadores = app.trabajadores

    /** Sin sesión, la pantalla se cierra. */
    val usuarioId: Long? = app.session.usuarioId
    val esAdmin: Boolean = app.session.esAdmin

    /** Trabajadores entre los que elige el admin. */
    val equipo: StateFlow<List<Usuario>> = trabajadores.observarActivos()
        .map { lista -> lista.filterNot { it.esAdmin } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_MS), emptyList())

    private val _fecha = MutableStateFlow(Fechas.hoy())
    val fecha: StateFlow<LocalDate> = _fecha

    private val _trabajador = MutableStateFlow<Usuario?>(null)

    /** Trabajador al que se le registran las horas: el elegido por el admin o el propio usuario. */
    val trabajador: StateFlow<Usuario?> = _trabajador

    private val _guardado = MutableStateFlow<Estado<Boolean>>(Estado.Reposo)

    /** `true` si el servidor confirmó el registro, `false` si quedó pendiente por falta de conexión. */
    val guardado: StateFlow<Estado<Boolean>> = _guardado

    init {
        if (!esAdmin && usuarioId != null) {
            viewModelScope.launch { _trabajador.value = trabajadores.buscar(usuarioId) }
        }
    }

    fun elegirTrabajador(usuario: Usuario) {
        _trabajador.value = usuario
    }

    fun cambiarFecha(fecha: LocalDate) {
        _fecha.value = fecha
    }

    fun guardar(proyecto: String, actividad: String, horas: Double, completada: Boolean) {
        val elegido = _trabajador.value ?: return
        val registro = RegistroHoras(
            usuarioId = elegido.id,
            fecha = _fecha.value.toEpochDay(),
            proyecto = proyecto,
            actividad = actividad,
            horas = horas,
            completada = completada,
        )
        viewModelScope.launch {
            _guardado.ejecutar(::mensajeDeDatos) { app.registros.registrar(elegido, registro) }
        }
    }

    fun consumir() {
        _guardado.value = Estado.Reposo
    }

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
