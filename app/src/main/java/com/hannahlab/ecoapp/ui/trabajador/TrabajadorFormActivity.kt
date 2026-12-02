package com.hannahlab.ecoapp.ui.trabajador

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.local.entity.Usuario
import com.hannahlab.ecoapp.databinding.ActivityTrabajadorFormBinding
import com.hannahlab.ecoapp.ui.Estado
import kotlinx.coroutines.launch

/** Alta de un developer con su cuenta y su ficha. Solo el admin entra aquí. */
class TrabajadorFormActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTrabajadorFormBinding
    private val viewModel: TrabajadorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!viewModel.esAdmin) {
            finish()
            return
        }
        binding = ActivityTrabajadorFormBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.trabajador_titulo)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.btnGuardar.setOnClickListener { guardar() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.alta.collect(::mostrar) }
        }
    }

    private fun mostrar(estado: Estado<Unit>) {
        binding.btnGuardar.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumirAlta()
                Toast.makeText(this, R.string.trabajador_creado, Toast.LENGTH_SHORT).show()
                finish()
            }
            is Estado.Error -> {
                viewModel.consumirAlta()
                // El correo puede estar ocupado por una cuenta o por una ficha sin cuenta
                if (estado.mensaje == R.string.error_correo_duplicado) {
                    binding.tilCorreo.error = getString(estado.mensaje)
                } else {
                    Toast.makeText(this, estado.mensaje, Toast.LENGTH_LONG).show()
                }
            }
            else -> Unit
        }
    }

    private fun guardar() {
        val nombre = texto(binding.etNombre)
        val correo = texto(binding.etCorreo).lowercase()
        val contrasena = binding.etContrasena.text?.toString().orEmpty()
        val cargo = texto(binding.etCargo)
        val tarifa = numero(binding.etTarifa)
        val meta = numero(binding.etMeta)

        val valido = listOf(
            validar(binding.tilNombre, if (nombre.isEmpty()) R.string.error_obligatorio else null),
            validar(
                binding.tilCorreo,
                when {
                    correo.isEmpty() -> R.string.error_obligatorio
                    !Patterns.EMAIL_ADDRESS.matcher(correo).matches() -> R.string.error_correo
                    else -> null
                },
            ),
            validar(binding.tilContrasena, if (contrasena.length < 6) R.string.error_contrasena_corta else null),
            validar(binding.tilCargo, if (cargo.isEmpty()) R.string.error_obligatorio else null),
            validar(binding.tilTarifa, if (tarifa == null || tarifa <= 0) R.string.error_tarifa else null),
            validar(binding.tilMeta, if (meta == null || meta <= 0) R.string.error_numero else null),
        ).all { it }
        if (!valido) return

        val nuevo = Usuario(
            nombre = nombre,
            correo = correo,
            contrasenaHash = "", // La contraseña la guarda Firebase Authentication
            rol = Usuario.ROL_DEVELOPER,
            cargo = cargo,
            tarifaHora = tarifa!!,
            metaHoras = meta!!,
        )
        viewModel.crear(nuevo, contrasena)
    }

    private fun texto(campo: TextInputEditText) = campo.text?.toString()?.trim().orEmpty()

    private fun numero(campo: TextInputEditText) = texto(campo).replace(',', '.').toDoubleOrNull()

    private fun validar(campo: TextInputLayout, error: Int?): Boolean {
        campo.error = error?.let(::getString)
        return error == null
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
