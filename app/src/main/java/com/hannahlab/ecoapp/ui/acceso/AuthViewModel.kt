package com.hannahlab.ecoapp.ui.acceso

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.ecoApp
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.ejecutar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Sesión y cuenta: inicio de sesión, registro, recuperación de contraseña y cierre de sesión. */
class AuthViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val app = aplicacion.ecoApp
    private val _estado = MutableStateFlow<Estado<Unit>>(Estado.Reposo)

    /** Resultado de la última operación; la pantalla lo reacciona y luego llama a [consumir]. */
    val estado: StateFlow<Estado<Unit>> = _estado

    /** Usuario con la sesión iniciada, para la pantalla de cuenta. */
    val perfil: StateFlow<Usuario?> =
        (app.session.usuarioId?.let { app.trabajadores.observarUsuario(it) } ?: flowOf(null))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_MS), null)

    /** Hay una cuenta con la sesión iniciada. */
    val haySesion: Boolean get() = app.auth.haySesion

    fun iniciarSesion(correo: String, contrasena: String) {
        viewModelScope.launch {
            _estado.ejecutar(::mensajeDeError) { app.auth.iniciarSesion(correo, contrasena) }
        }
    }

    fun registrar(nombre: String, correo: String, contrasena: String) {
        viewModelScope.launch {
            _estado.ejecutar(::mensajeDeError) { app.auth.registrar(nombre, correo, contrasena) }
        }
    }

    fun enviarRecuperacion(correo: String) {
        viewModelScope.launch {
            _estado.ejecutar(::mensajeDeError) { app.auth.enviarRecuperacion(correo) }
        }
    }

    fun cerrarSesion() = app.auth.cerrarSesion()

    /** La pantalla ya mostró el resultado: vuelve al reposo para no repetirlo al girar. */
    fun consumir() {
        _estado.value = Estado.Reposo
    }

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
