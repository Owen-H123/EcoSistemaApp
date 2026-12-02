package com.hannahlab.ecoapp.ui.trabajador

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.data.repository.FichaExistenteException
import com.hannahlab.ecoapp.ecoApp
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.mensajeDeDatos
import com.hannahlab.ecoapp.ui.ejecutar
import com.hannahlab.ecoapp.util.Fechas
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Un trabajador y las horas que lleva en el mes, para calcular su salario. */
data class FichaSalario(val usuario: Usuario, val horas: Double)

/** Altas y ediciones de trabajadores (solo admin): cuenta y ficha nuevas, y cambio de tarifa. */
class TrabajadorViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val app = aplicacion.ecoApp

    /** Rol y usuario de la sesión, para que las pantallas decidan qué mostrar. */
    val esAdmin: Boolean = app.session.esAdmin
    val usuarioId: Long? = app.session.usuarioId

    private val _alta = MutableStateFlow<Estado<Unit>>(Estado.Reposo)

    /** Resultado del alta. El error `error_correo_duplicado` indica que el correo ya está en uso. */
    val alta: StateFlow<Estado<Unit>> = _alta

    private val _ficha = MutableStateFlow<Estado<FichaSalario>>(Estado.Reposo)
    val ficha: StateFlow<Estado<FichaSalario>> = _ficha

    private val _tarifa = MutableStateFlow<Estado<Boolean>>(Estado.Reposo)

    /** Resultado de guardar la tarifa: `true` si el servidor lo confirmó, `false` si quedó pendiente. */
    val tarifa: StateFlow<Estado<Boolean>> = _tarifa

    fun crear(nuevo: Usuario, contrasena: String) {
        viewModelScope.launch {
            _alta.ejecutar(::mensajeDeAlta) { app.trabajadores.crear(nuevo, contrasena) }
        }
    }

    /** Carga al trabajador y sus horas del mes; solo la primera vez, el resto lo conserva el ViewModel. */
    fun cargar(usuarioId: Long) {
        if (_ficha.value !is Estado.Reposo) return
        viewModelScope.launch {
            _ficha.ejecutar(::mensajeDeDatos) {
                val usuario = app.trabajadores.buscar(usuarioId) ?: throw NoSuchElementException()
                val horas = app.registros
                    .observarHorasUsuario(usuarioId, Fechas.inicioMes(), Fechas.hoyEpoch())
                    .first()
                FichaSalario(usuario, horas)
            }
        }
    }

    fun guardarTarifa(tarifa: Double) {
        val actual = (_ficha.value as? Estado.Exito)?.dato ?: return
        viewModelScope.launch {
            _tarifa.ejecutar(::mensajeDeDatos) {
                val actualizado = actual.usuario.copy(tarifaHora = tarifa)
                val confirmado = app.trabajadores.guardar(actualizado)
                _ficha.value = Estado.Exito(actual.copy(usuario = actualizado))
                confirmado
            }
        }
    }

    fun consumirAlta() {
        _alta.value = Estado.Reposo
    }

    fun consumirTarifa() {
        _tarifa.value = Estado.Reposo
    }

    /** Un correo puede estar ocupado por una cuenta o por una ficha sin cuenta. */
    private fun mensajeDeAlta(error: Exception): Int =
        if (error is FirebaseAuthUserCollisionException || error is FichaExistenteException) {
            R.string.error_correo_duplicado
        } else {
            mensajeDeDatos(error)
        }
}
