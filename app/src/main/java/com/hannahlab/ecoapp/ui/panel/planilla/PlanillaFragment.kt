package com.hannahlab.ecoapp.ui.panel.planilla

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.remote.TipoCambio
import com.hannahlab.ecoapp.databinding.FragmentPlanillaBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.panel.PanelViewModel
import com.hannahlab.ecoapp.ui.panel.PlanillaUi
import com.hannahlab.ecoapp.ui.planilla.PlanillaActivity
import com.hannahlab.ecoapp.util.Fechas
import com.hannahlab.ecoapp.util.Formato
import kotlinx.coroutines.launch
import java.util.Locale

/** Planilla del mes: el admin ve a todo el equipo, el developer solo su fila. */
class PlanillaFragment : Fragment(R.layout.fragment_planilla) {

    private var _binding: FragmentPlanillaBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PanelViewModel by activityViewModels()

    private var totalSoles = 0.0
    private var cambio: Estado<TipoCambio> = Estado.Reposo

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlanillaBinding.bind(view)

        binding.tvMes.text = Fechas.nombreMes()
        binding.tvLabelTotal.setText(if (viewModel.esAdmin) R.string.planilla_total_admin else R.string.planilla_total_dev)

        val adapter = TrabajadorPlanillaAdapter { usuario ->
            startActivity(PlanillaActivity.intent(requireContext(), usuario.id))
        }
        binding.rvTrabajadores.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTrabajadores.adapter = adapter
        binding.btnReintentarCambio.setOnClickListener { viewModel.consultarTipoCambio() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.planilla.collect { ui: PlanillaUi? ->
                        if (ui == null) return@collect
                        adapter.submitList(ui.filas)
                        totalSoles = ui.total
                        binding.tvTotal.text = Formato.soles(ui.total)
                        mostrarCambio()
                    }
                }
                launch {
                    viewModel.tipoCambio.collect {
                        cambio = it
                        mostrarCambio()
                    }
                }
            }
        }
    }

    /** Equivalente del total en dólares según el servicio REST, con sus estados de carga y de error. */
    private fun mostrarCambio() {
        val estado = cambio
        binding.progressCambio.isVisible = estado is Estado.Cargando
        binding.btnReintentarCambio.isVisible = estado is Estado.Error
        when (estado) {
            is Estado.Cargando, is Estado.Reposo -> {
                binding.tvCambio.setText(R.string.cambio_consultando)
                binding.tvCambioDetalle.text = ""
            }
            is Estado.Error -> {
                binding.tvCambio.setText(estado.mensaje)
                binding.tvCambioDetalle.text = ""
            }
            is Estado.Exito -> {
                val soles = estado.dato.solesPorDolar
                binding.tvCambio.text = getString(R.string.cambio_equivalente, Formato.dolares(totalSoles / soles))
                binding.tvCambioDetalle.text = getString(
                    R.string.cambio_detalle,
                    String.format(Locale.US, "%.3f", soles),
                )
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
