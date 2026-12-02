package com.hannahlab.ecoapp.ui.panel.inicio

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.FragmentPanelInicioBinding
import com.hannahlab.ecoapp.ui.horas.RegistrarHorasActivity
import com.hannahlab.ecoapp.ui.panel.InicioUi
import com.hannahlab.ecoapp.ui.panel.PanelViewModel
import com.hannahlab.ecoapp.util.Fechas
import com.hannahlab.ecoapp.util.Formato
import com.hannahlab.ecoapp.util.Periodo
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Resumen del mes: del propio trabajador (developer) o de todo el equipo (admin). */
class PanelInicioFragment : Fragment(R.layout.fragment_panel_inicio) {

    private var _binding: FragmentPanelInicioBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PanelViewModel by activityViewModels()
    private lateinit var adapter: RegistroAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPanelInicioBinding.bind(view)

        adapter = RegistroAdapter(mostrarNombre = viewModel.esAdmin)
        binding.rvRegistros.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRegistros.adapter = adapter

        binding.btnRegistrarHoras.setOnClickListener {
            startActivity(Intent(requireContext(), RegistrarHorasActivity::class.java))
        }

        binding.togglePeriodo.check(
            when (viewModel.periodo.value) {
                Periodo.HOY -> R.id.btn_hoy
                Periodo.MES -> R.id.btn_mes
                Periodo.SEMANA -> R.id.btn_semana
            },
        )
        binding.togglePeriodo.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.elegirPeriodo(
                when (checkedId) {
                    R.id.btn_semana -> Periodo.SEMANA
                    R.id.btn_mes -> Periodo.MES
                    else -> Periodo.HOY
                },
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.inicio.collect { ui -> if (ui != null) render(ui) }
            }
        }
    }

    private fun render(ui: InicioUi) {
        val usuario = ui.usuario

        binding.tvSaludo.setText(Fechas.saludo())
        binding.tvNombre.text = getString(R.string.panel_hola, usuario.nombre.substringBefore(' '))
        binding.tvValor1.text = Formato.horas(ui.horasMes)
        binding.tvValor2.text = Formato.soles(ui.netoMes)

        if (usuario.esAdmin) {
            binding.tvLabel1.setText(R.string.panel_horas_equipo)
            binding.tvLabel2.setText(R.string.panel_planilla_mes)
            renderMeta(ui.horasMes, ui.metaHoras, R.string.panel_meta_equipo)
        } else {
            binding.tvLabel1.setText(R.string.panel_horas_mes)
            binding.tvLabel2.setText(R.string.panel_neto_estimado)
            renderMeta(ui.horasMes, ui.metaHoras, R.string.panel_meta_propia)
        }

        binding.tvSemanaPasada.text = Formato.horas(ui.horasSemanaPasada)
        binding.tvCompletadas.text = ui.completadas.toString()

        adapter.tarifas = ui.tarifas
        adapter.submitList(ui.lista)
        binding.tvVacio.isVisible = ui.lista.isEmpty()
    }

    private fun renderMeta(horas: Double, meta: Double, @StringRes texto: Int) {
        val porcentaje = if (meta > 0) (horas / meta * 100).roundToInt() else 0
        binding.progressMeta.setProgressCompat(porcentaje.coerceAtMost(100), true)
        binding.progressCirculo.setProgressCompat(porcentaje.coerceAtMost(100), true)
        binding.tvPorcentaje.text = "$porcentaje%"
        binding.tvMeta.text = getString(texto, porcentaje, Formato.horas(meta))
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
