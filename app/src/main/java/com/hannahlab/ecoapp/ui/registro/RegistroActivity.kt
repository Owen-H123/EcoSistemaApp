package com.hannahlab.ecoapp.ui.registro

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.textfield.TextInputLayout
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityRegistroBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.AuthViewModel
import com.hannahlab.ecoapp.ui.acceso.abrirComoInicio
import com.hannahlab.ecoapp.ui.main.MainActivity
import kotlinx.coroutines.launch

/** Crea una cuenta nueva y entra a la app. */
class RegistroActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegistroBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegistroBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnCrearCuenta.setOnClickListener { registrar() }
        binding.tvYaTengoCuenta.setOnClickListener { finish() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.estado.collect(::mostrar) }
        }
    }

    private fun mostrar(estado: Estado<Unit>) {
        binding.btnCrearCuenta.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumir()
                Toast.makeText(this, R.string.registro_creado, Toast.LENGTH_SHORT).show()
                abrirComoInicio(MainActivity::class.java)
            }
            is Estado.Error -> {
                viewModel.consumir()
                Toast.makeText(this, estado.mensaje, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }

    private fun registrar() {
        val nombre = binding.etNombre.text?.toString()?.trim().orEmpty()
        val correo = binding.etCorreo.text?.toString()?.trim()?.lowercase().orEmpty()
        val contrasena = binding.etContrasena.text?.toString().orEmpty()
        val repetida = binding.etRepetir.text?.toString().orEmpty()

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
            validar(
                binding.tilContrasena,
                if (contrasena.length < LARGO_MINIMO) R.string.error_contrasena_corta else null,
            ),
            validar(
                binding.tilRepetir,
                if (repetida != contrasena) R.string.error_contrasena_distinta else null,
            ),
        ).all { it }
        if (!valido) return

        viewModel.registrar(nombre, correo, contrasena)
    }

    private fun validar(campo: TextInputLayout, @StringRes error: Int?): Boolean {
        campo.error = error?.let(::getString)
        return error == null
    }

    private companion object {
        const val LARGO_MINIMO = 6
    }
}
