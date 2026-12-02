package com.hannahlab.ecoapp.ui.horas

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.viewModels
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.databinding.ActivityRegistrarHorasBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.util.Fechas
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Formulario de horas trabajadas. El admin elige al trabajador; el resto registra las suyas. */
class RegistrarHorasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistrarHorasBinding
    private val viewModel: HorasViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (viewModel.usuarioId == null) {
            finish()
            return
        }
        binding = ActivityRegistrarHorasBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.horas_titulo)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.grupoTrabajador.isVisible = viewModel.esAdmin
        binding.etFecha.setOnClickListener { elegirFecha() }
        binding.btnGuardar.setOnClickListener { guardar() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.fecha.collect { binding.etFecha.setText(it.format(FORMATO_FECHA)) } }
                launch { viewModel.equipo.collect { if (viewModel.esAdmin) mostrarEquipo(it) } }
                launch { viewModel.guardado.collect(::mostrarGuardado) }
            }
        }
    }

    private fun mostrarEquipo(equipo: List<Usuario>) {
        binding.actvTrabajador.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, equipo.map { it.nombre }),
        )
        binding.actvTrabajador.setOnItemClickListener { _, _, posicion, _ ->
            viewModel.elegirTrabajador(equipo[posicion])
            binding.tilTrabajador.error = null
        }
    }

    private fun mostrarGuardado(estado: Estado<Boolean>) {
        binding.btnGuardar.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumir()
                val aviso = if (estado.dato) R.string.horas_guardadas else R.string.aviso_pendiente
                Toast.makeText(this, aviso, Toast.LENGTH_SHORT).show()
                finish()
            }
            is Estado.Error -> {
                viewModel.consumir()
                Toast.makeText(this, estado.mensaje, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }

    private fun elegirFecha() {
        // El selector de Material trabaja con la medianoche en UTC
        val selector = MaterialDatePicker.Builder.datePicker()
            .setSelection(viewModel.fecha.value.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
            .setCalendarConstraints(
                CalendarConstraints.Builder().setValidator(DateValidatorPointBackward.now()).build(),
            )
            .build()
        selector.addOnPositiveButtonClickListener { milisegundos ->
            viewModel.cambiarFecha(LocalDate.ofEpochDay(Math.floorDiv(milisegundos, MILISEGUNDOS_POR_DIA)))
        }
        selector.show(supportFragmentManager, "fecha")
    }

    private fun guardar() {
        val proyecto = texto(binding.etProyecto)
        val actividad = texto(binding.etActividad)
        val horas = texto(binding.etHoras).replace(',', '.').toDoubleOrNull()
        val elegido = viewModel.trabajador.value

        val valido = listOf(
            validar(binding.tilTrabajador, if (elegido == null) R.string.error_obligatorio else null),
            validar(binding.tilProyecto, if (proyecto.isEmpty()) R.string.error_obligatorio else null),
            validar(binding.tilActividad, if (actividad.isEmpty()) R.string.error_obligatorio else null),
            validar(binding.tilHoras, if (horas == null || horas <= 0 || horas > 24) R.string.error_horas else null),
        ).all { it }
        if (!valido || horas == null) return

        viewModel.guardar(proyecto, actividad, horas, binding.swCompletada.isChecked)
    }

    private fun texto(campo: TextInputEditText) = campo.text?.toString()?.trim().orEmpty()

    private fun validar(campo: TextInputLayout, @StringRes error: Int?): Boolean {
        campo.error = error?.let(::getString)
        return error == null
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private companion object {
        const val MILISEGUNDOS_POR_DIA = 86_400_000L
        val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Fechas.LOCALE)
    }
}
