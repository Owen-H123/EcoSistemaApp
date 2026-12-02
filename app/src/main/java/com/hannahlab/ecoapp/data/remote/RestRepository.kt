package com.hannahlab.ecoapp.data.remote

/** El servicio respondió, pero sin la tasa del sol peruano. */
class TasaNoDisponibleException : Exception()

/** Cuántos soles vale un dólar y cuándo lo actualizó el servicio. */
data class TipoCambio(val solesPorDolar: Double, val actualizado: String)

/** Datos que vienen del servicio REST. Los errores de red o del servidor suben a quien lo llame. */
class RestRepository(private val api: ApiService) {

    suspend fun tipoCambio(): TipoCambio {
        val respuesta = api.tasasDelDolar()
        val soles = respuesta.tasas?.get("PEN")
        if (respuesta.resultado != "success" || soles == null || soles <= 0) throw TasaNoDisponibleException()
        return TipoCambio(soles, respuesta.actualizado.orEmpty())
    }
}
