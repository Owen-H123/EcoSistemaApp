package com.hannahlab.ecoapp.ui.planilla

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityPlanillaBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.trabajador.FichaSalario
import com.hannahlab.ecoapp.ui.trabajador.TrabajadorViewModel
import com.hannahlab.ecoapp.util.CalculoPlanilla
import com.hannahlab.ecoapp.util.Fechas
import com.hannahlab.ecoapp.util.Formato
import kotlinx.coroutines.launch
import java.util.Locale

/** Formulario del salario de un trabajador. Solo el admin puede cambiar la tarifa. */
class PlanillaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPlanillaBinding
    private val viewModel: TrabajadorViewModel by viewModels()
    private var ficha: FichaSalario? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val usuarioId = intent.getLongExtra(EXTRA_USUARIO_ID, -1L)
        val esAdmin = viewModel.esAdmin
        // Un developer solo puede ver su propia planilla
        if (!esAdmin && usuarioId != viewModel.usuarioId) {
            finish()
            return
        }

        binding = ActivityPlanillaBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.planilla_titulo)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.tvMes.text = Fechas.nombreMes()
        binding.etTarifa.isEnabled = esAdmin
        binding.btnGuardar.isVisible = esAdmin

        binding.btnCalcular.setOnClickListener { calcular() }
        binding.btnGuardar.setOnClickListener { leerTarifa()?.let(viewModel::guardarTarifa) }

        viewModel.cargar(usuarioId)
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.ficha.collect(::mostrarFicha) }
                launch { viewModel.tarifa.collect(::mostrarGuardado) }
            }
        }
    }

    private fun mostrarFicha(estado: Estado<FichaSalario>) {
        when (estado) {
            is Estado.Error -> finish()
            is Estado.Exito -> {
                val primera = ficha == null
                ficha = estado.dato
                val usuario = estado.dato.usuario
                binding.tvInicial.text = usuario.nombre.take(1).uppercase()
                binding.tvNombre.text = usuario.nombre
                binding.tvCargo.text = usuario.cargo
                binding.etHoras.setText(Formato.horas(estado.dato.horas))
                // La tarifa escrita solo se pisa al cargar: después puede estar a medio editar
                if (primera) binding.etTarifa.setText(String.format(Locale.US, "%.2f", usuario.tarifaHora))
                calcular()
            }
            else -> Unit
        }
    }

    private fun mostrarGuardado(estado: Estado<Boolean>) {
        binding.btnGuardar.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumirTarifa()
                val aviso = if (estado.dato) R.string.planilla_guardada else R.string.aviso_pendiente
                Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show()
            }
            is Estado.Error -> {
                viewModel.consumirTarifa()
                Toast.makeText(this, estado.mensaje, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }

    private fun leerTarifa(): Double? {
        val tarifa = binding.etTarifa.text?.toString()?.replace(',', '.')?.toDoubleOrNull()
        val valida = tarifa != null && tarifa > 0
        binding.tilTarifa.error = if (valida) null else getString(R.string.error_tarifa)
        return tarifa.takeIf { valida }
    }

    private fun calcular() {
        val tarifa = leerTarifa() ?: return
        val horas = ficha?.horas ?: return
        val calculo = CalculoPlanilla(horas, tarifa)
        binding.tvBruto.text = Formato.soles(calculo.bruto)
        binding.tvDescuento.text = "− ${Formato.soles(calculo.descuento)}"
        binding.tvNeto.text = Formato.soles(calculo.neto)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    companion object {
        private const val EXTRA_USUARIO_ID = "usuario_id"

        fun intent(context: Context, usuarioId: Long) =
            Intent(context, PlanillaActivity::class.java).putExtra(EXTRA_USUARIO_ID, usuarioId)
    }
}
