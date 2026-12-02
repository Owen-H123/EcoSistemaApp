package com.hannahlab.ecoapp.ui.panel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hannahlab.ecoapp.data.local.entity.RegistroDetalle
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.data.remote.TipoCambio
import com.hannahlab.ecoapp.ecoApp
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.mensajeDeDatos
import com.hannahlab.ecoapp.ui.acceso.mensajeDeError
import com.hannahlab.ecoapp.ui.ejecutar
import com.hannahlab.ecoapp.ui.panel.planilla.FilaPlanilla
import com.hannahlab.ecoapp.util.CalculoPlanilla
import com.hannahlab.ecoapp.util.Fechas
import com.hannahlab.ecoapp.util.Periodo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Resumen del mes para la pestaña Inicio, ya calculado: del propio usuario o de todo el equipo. */
data class InicioUi(
    val usuario: Usuario,
    val horasMes: Double,
    /** Neto estimado propio, o planilla del mes de todo el equipo si es admin. */
    val netoMes: Double,
    /** Meta del trabajador, o suma de las metas del equipo si es admin. */
    val metaHoras: Double,
    val horasSemanaPasada: Double,
    val completadas: Int,
    val tarifas: Map<Long, Double>,
    /** Registros del período elegido. */
    val lista: List<RegistroDetalle>,
)

/** Horas del mes por semana, proyecto y persona, para la pestaña Análisis. */
data class AnalisisUi(
    val developers: List<Usuario>,
    val total: Double,
    val meta: Double,
    val semanas: Int,
    val horasPorSemana: List<Float>,
    val metaSemanal: Float,
    val proyectos: List<Pair<String, Double>>,
    val personas: List<Pair<String, Double>>,
    val verPersonas: Boolean,
)

/** Planilla del mes para la pestaña Planilla. */
data class PlanillaUi(val filas: List<FilaPlanilla>, val total: Double)

/**
 * Estado del panel del trabajador. Lo comparten la actividad y sus cuatro pestañas:
 * mantiene la sincronización con Firestore, calcula lo que muestra cada pestaña y consulta el tipo de cambio.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PanelViewModel(aplicacion: Application) : AndroidViewModel(aplicacion) {

    private val app = aplicacion.ecoApp
    private val trabajadores = app.trabajadores
    private val registros = app.registros

    val usuarioId: Long = app.session.usuarioId ?: -1L
    val esAdmin: Boolean = app.session.esAdmin

    private val avisosInternos = Channel<Int>(Channel.BUFFERED)

    /** Errores de sincronización para mostrar una sola vez; las pantallas siguen con la copia local. */
    val avisos: Flow<Int> = avisosInternos.receiveAsFlow()

    /** Al cerrar la sesión Firestore rechaza la escucha en curso: ese error no es un aviso para el usuario. */
    @Volatile
    private var cerrando = false

    private val preparacion = viewModelScope.launch { app.registros.preparar(usuarioId) }

    /** Perfil del usuario con la sesión iniciada. */
    val perfil: StateFlow<Usuario?> = trabajadores.observarUsuario(usuarioId).enEstado(null)

    // ---- Inicio
    private val _periodo = MutableStateFlow(Periodo.SEMANA)
    val periodo: StateFlow<Periodo> = _periodo

    val inicio: StateFlow<InicioUi?> = combine(
        trabajadores.observarUsuario(usuarioId),
        trabajadores.observarActivos(),
        // Un solo rango cubre el mes y la semana pasada; el resto se filtra en memoria
        registros.observarDetalle(
            if (esAdmin) null else usuarioId,
            minOf(Fechas.inicioMes(), Fechas.semanaPasada().first),
            Fechas.hoyEpoch(),
        ),
        _periodo,
    ) { usuario, equipo, registros, periodo ->
        usuario?.let { calcularInicio(it, equipo, registros, periodo) }
    }.enEstado(null)

    fun elegirPeriodo(periodo: Periodo) {
        _periodo.value = periodo
    }

    // ---- Análisis
    /** Usuario filtrado; nulo = todo el equipo (solo admin). */
    private val _filtro = MutableStateFlow<Long?>(if (esAdmin) null else usuarioId)
    val filtro: StateFlow<Long?> = _filtro

    val analisis: StateFlow<AnalisisUi?> = combine(
        trabajadores.observarActivos(),
        _filtro.flatMapLatest { id -> registros.observarDetalle(id, Fechas.inicioMes(), Fechas.hoyEpoch()) },
        _filtro,
    ) { equipo, registros, id -> calcularAnalisis(equipo, registros, id) }.enEstado(null)

    fun filtrarPor(usuarioId: Long?) {
        if (esAdmin) _filtro.value = usuarioId
    }

    // ---- Planilla
    val planilla: StateFlow<PlanillaUi?> = combine(
        trabajadores.observarActivos(),
        registros.observarHorasPorUsuario(Fechas.inicioMes(), Fechas.hoyEpoch()),
    ) { equipo, totales ->
        val horasPorId = totales.associate { it.usuarioId to it.horas }
        val filas = equipo
            .filter { if (esAdmin) !it.esAdmin else it.id == usuarioId }
            .map { FilaPlanilla(it, CalculoPlanilla(horasPorId[it.id] ?: 0.0, it.tarifaHora)) }
        PlanillaUi(filas, filas.sumOf { it.calculo.neto })
    }.enEstado(null)

    // ---- Servicio REST
    private val _tipoCambio = MutableStateFlow<Estado<TipoCambio>>(Estado.Reposo)

    /** Dólar en soles, consultado al servicio REST. */
    val tipoCambio: StateFlow<Estado<TipoCambio>> = _tipoCambio

    init {
        consultarTipoCambio()
    }

    fun consultarTipoCambio() {
        if (_tipoCambio.value is Estado.Cargando) return
        viewModelScope.launch {
            _tipoCambio.ejecutar(::mensajeDeError) { app.rest.tipoCambio() }
        }
    }

    // ---- Sincronización y sesión
    /** Copia de Firestore a Room mientras se la deje correr; la actividad la liga a su ciclo de vida. */
    suspend fun sincronizar() {
        preparacion.join()
        try {
            app.registros.sincronizar(usuarioId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!cerrando) avisosInternos.trySend(mensajeDeDatos(e))
        }
    }

    fun cerrarSesion() {
        cerrando = true
        app.auth.cerrarSesion()
    }

    private fun calcularInicio(
        usuario: Usuario,
        equipo: List<Usuario>,
        registros: List<RegistroDetalle>,
        periodo: Periodo,
    ): InicioUi {
        val registrosMes = registros.filter { it.registro.fecha >= Fechas.inicioMes() }
        val horasMes = registrosMes.sumOf { it.registro.horas }
        val tarifas = equipo.associate { it.id to it.tarifaHora }
        val netoMes: Double
        val meta: Double
        if (usuario.esAdmin) {
            netoMes = registrosMes.groupBy { it.registro.usuarioId }.entries.sumOf { (id, lista) ->
                CalculoPlanilla(lista.sumOf { it.registro.horas }, tarifas[id] ?: 0.0).neto
            }
            meta = equipo.filterNot { it.esAdmin }.sumOf { it.metaHoras }
        } else {
            netoMes = CalculoPlanilla(horasMes, usuario.tarifaHora).neto
            meta = usuario.metaHoras
        }
        val semanaPasada = Fechas.semanaPasada()
        val rango = Fechas.rango(periodo)
        return InicioUi(
            usuario = usuario,
            horasMes = horasMes,
            netoMes = netoMes,
            metaHoras = meta,
            horasSemanaPasada = registros.filter { it.registro.fecha in semanaPasada }.sumOf { it.registro.horas },
            completadas = registrosMes.count { it.registro.completada },
            tarifas = tarifas,
            lista = registros.filter { it.registro.fecha in rango },
        )
    }

    private fun calcularAnalisis(equipo: List<Usuario>, registros: List<RegistroDetalle>, id: Long?): AnalisisUi {
        val developers = equipo.filterNot { it.esAdmin }
        val meta = if (id == null) developers.sumOf { it.metaHoras } else equipo.find { it.id == id }?.metaHoras ?: 0.0

        // Barras por semana del mes contra la meta repartida en semanas
        val semanas = (Fechas.diasDelMes() + 6) / 7
        val valores = FloatArray(semanas)
        registros.forEach { valores[Fechas.semanaDelMes(it.registro.fecha)] += it.registro.horas.toFloat() }

        fun agrupar(clave: (RegistroDetalle) -> String) = registros.groupBy(clave)
            .map { (nombre, lista) -> nombre to lista.sumOf { it.registro.horas } }
            .sortedByDescending { it.second }

        val verPersonas = esAdmin && id == null
        return AnalisisUi(
            developers = developers,
            total = registros.sumOf { it.registro.horas },
            meta = meta,
            semanas = semanas,
            horasPorSemana = valores.toList(),
            metaSemanal = (meta / semanas).toFloat(),
            proyectos = agrupar { it.registro.proyecto },
            personas = if (verPersonas) agrupar { it.nombreUsuario } else emptyList(),
            verPersonas = verPersonas,
        )
    }

    private fun <T> Flow<T>.enEstado(inicial: T): StateFlow<T> =
        stateIn(viewModelScope, SharingStarted.WhileSubscribed(ESPERA_MS), inicial)

    private companion object {
        const val ESPERA_MS = 5_000L
    }
}
