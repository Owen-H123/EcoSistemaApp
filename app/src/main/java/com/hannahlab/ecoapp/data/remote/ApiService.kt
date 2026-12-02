package com.hannahlab.ecoapp.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import java.util.concurrent.TimeUnit

/** Servicio REST público de tipos de cambio (ExchangeRate-API, plan abierto, sin clave). */
interface ApiService {

    /** Tasas de cambio de una moneda base, por ejemplo `v6/latest/USD`. */
    @GET("v6/latest/USD")
    suspend fun tasasDelDolar(): TasasResponse
}

/** Respuesta de `GET /v6/latest/USD`; solo se leen los campos que usa la app. */
data class TasasResponse(
    @SerializedName("result") val resultado: String?,
    @SerializedName("time_last_update_utc") val actualizado: String?,
    @SerializedName("rates") val tasas: Map<String, Double>?,
)

/** Cliente HTTP único de la app. */
object ServicioRest {
    const val URL_BASE = "https://open.er-api.com/"
    private const val ESPERA_SEGUNDOS = 10L

    val api: ApiService by lazy {
        val cliente = OkHttpClient.Builder()
            .connectTimeout(ESPERA_SEGUNDOS, TimeUnit.SECONDS)
            .readTimeout(ESPERA_SEGUNDOS, TimeUnit.SECONDS)
            .build()
        Retrofit.Builder()
            .baseUrl(URL_BASE)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ApiService::class.java)
    }
}
