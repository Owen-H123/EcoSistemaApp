package com.hannahlab.ecoapp.ui.panel.analisis

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.databinding.FragmentAnalisisBinding
import com.hannahlab.ecoapp.databinding.ItemBarraBinding
import com.hannahlab.ecoapp.ui.panel.AnalisisUi
import com.hannahlab.ecoapp.ui.panel.PanelViewModel
import com.hannahlab.ecoapp.util.Fechas
import com.hannahlab.ecoapp.util.Formato
import kotlinx.coroutines.launch

/** Horas del mes por semana, proyecto y persona. Equivale al Reporte de horas del ecosistema web. */
class AnalisisFragment : Fragment(R.layout.fragment_analisis) {

    private var _binding: FragmentAnalisisBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PanelViewModel by activityViewModels()
    private var developers: List<Usuario> = emptyList()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAnalisisBinding.bind(view)

        binding.tvMes.text = Fechas.nombreMes()
        binding.tilFiltro.isVisible = viewModel.esAdmin
        configurarGrafico()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.analisis.collect { ui -> if (ui != null) render(ui) }
            }
        }
    }

    private fun configurarFiltro(lista: List<Usuario>) {
        if (lista.map { it.id } == developers.map { it.id }) return
        developers = lista
        val opciones = listOf(getString(R.string.analisis_todo_equipo)) + lista.map { it.nombre }
        binding.actvFiltro.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, opciones))
        if (binding.actvFiltro.text.isNullOrEmpty()) binding.actvFiltro.setText(opciones.first(), false)
        binding.actvFiltro.setOnItemClickListener { _, _, posicion, _ ->
            viewModel.filtrarPor(if (posicion == 0) null else lista[posicion - 1].id)
        }
    }

    private fun render(ui: AnalisisUi) {
        if (viewModel.esAdmin) configurarFiltro(ui.developers)
        binding.tvTotal.text = getString(R.string.analisis_total, Formato.horas(ui.total), Formato.horas(ui.meta))

        mostrarGrafico(
            etiquetas = (1..ui.semanas).map { "S$it" },
            valores = ui.horasPorSemana,
            metas = List(ui.semanas) { ui.metaSemanal },
        )

        renderBarras(binding.llProyectos, ui.proyectos)

        binding.tvTituloPersonas.isVisible = ui.verPersonas
        binding.llPersonas.isVisible = ui.verPersonas
        if (ui.verPersonas) renderBarras(binding.llPersonas, ui.personas)
    }

    /** Estilo del gráfico (MPAndroidChart) con la paleta y tipografía de la app. */
    private fun configurarGrafico() {
        val inter = ResourcesCompat.getFont(requireContext(), R.font.inter_400)
        val gris = requireContext().getColor(R.color.eco_texto_suave)
        with(binding.chartSemanas) {
            description.isEnabled = false
            legend.isEnabled = false
            setTouchEnabled(false)
            setNoDataText(getString(R.string.analisis_sin_datos))
            axisRight.isEnabled = false
            axisLeft.apply {
                axisMinimum = 0f
                textColor = gris
                typeface = inter
                gridColor = requireContext().getColor(R.color.eco_borde)
                setDrawAxisLine(false)
                enableGridDashedLine(12f, 12f, 0f)
            }
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                granularity = 1f
                textColor = gris
                typeface = inter
                setDrawGridLines(false)
                setCenterAxisLabels(true)
            }
        }
    }

    /** Barras agrupadas por semana: meta (gris) y horas registradas (lima). */
    private fun mostrarGrafico(etiquetas: List<String>, valores: List<Float>, metas: List<Float>) {
        val contexto = requireContext()
        val meta = BarDataSet(metas.mapIndexed { i, v -> BarEntry(i.toFloat(), v) }, getString(R.string.analisis_leyenda_meta))
            .apply {
                color = contexto.getColor(R.color.eco_meta)
                setDrawValues(false)
            }
        val horas = BarDataSet(valores.mapIndexed { i, v -> BarEntry(i.toFloat(), v) }, getString(R.string.analisis_leyenda_horas))
            .apply {
                color = contexto.getColor(R.color.eco_lima_oscuro)
                setDrawValues(false)
            }

        // (ancho + espacio) × 2 barras + espacio de grupo = 1 unidad por semana
        val espacioGrupo = 0.3f
        val espacioBarra = 0.05f
        val datos = BarData(meta, horas).apply { barWidth = 0.3f }

        with(binding.chartSemanas) {
            data = datos
            xAxis.valueFormatter = IndexAxisValueFormatter(etiquetas)
            xAxis.axisMinimum = 0f
            xAxis.axisMaximum = datos.getGroupWidth(espacioGrupo, espacioBarra) * etiquetas.size
            groupBars(0f, espacioGrupo, espacioBarra)
            animateY(600)
            invalidate()
        }
    }

    private fun renderBarras(contenedor: LinearLayout, datos: List<Pair<String, Double>>) {
        contenedor.removeAllViews()
        if (datos.isEmpty()) {
            contenedor.addView(TextView(requireContext()).apply {
                setText(R.string.analisis_sin_datos)
                setTextColor(requireContext().getColor(R.color.eco_texto_suave))
            })
            return
        }
        val maximo = datos.maxOf { it.second }
        datos.forEach { (nombre, horas) ->
            val fila = ItemBarraBinding.inflate(layoutInflater, contenedor, true)
            fila.tvNombre.text = nombre
            fila.tvValor.text = Formato.horas(horas)
            fila.progress.progress = (horas / maximo * 100).toInt()
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
