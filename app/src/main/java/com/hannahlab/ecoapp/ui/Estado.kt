package com.hannahlab.ecoapp.ui

import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow

/** Estado de una operación que muestra una pantalla: cargando, éxito o error (más el reposo inicial). */
sealed interface Estado<out T> {
    data object Reposo : Estado<Nothing>
    data object Cargando : Estado<Nothing>
    data class Exito<T>(val dato: T) : Estado<T>
    data class Error(@StringRes val mensaje: Int) : Estado<Nothing>
}

/**
 * Ejecuta [bloque] publicando Cargando, y luego Exito o Error en [estado].
 * [aMensaje] traduce la excepción al aviso que verá el usuario.
 */
suspend fun <T> MutableStateFlow<Estado<T>>.ejecutar(aMensaje: (Exception) -> Int, bloque: suspend () -> T) {
    value = Estado.Cargando
    value = try {
        Estado.Exito(bloque())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Estado.Error(aMensaje(e))
    }
}
