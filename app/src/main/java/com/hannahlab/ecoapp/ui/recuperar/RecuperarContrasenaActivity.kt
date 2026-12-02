package com.hannahlab.ecoapp.ui.recuperar

import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityRecuperarContrasenaBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.AuthViewModel
import kotlinx.coroutines.launch

/** Pide a Firebase que envíe el correo para restablecer la contraseña. */
class RecuperarContrasenaActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRecuperarContrasenaBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRecuperarContrasenaBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnSiguiente.setOnClickListener {
            val correo = binding.etCorreo.text?.toString()?.trim()?.lowercase().orEmpty()
            binding.tilCorreo.error = when {
                correo.isEmpty() -> getString(R.string.error_obligatorio)
                !Patterns.EMAIL_ADDRESS.matcher(correo).matches() -> getString(R.string.error_correo)
                else -> null
            }
            if (binding.tilCorreo.error == null) viewModel.enviarRecuperacion(correo)
        }
        binding.tvVolver.setOnClickListener { finish() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.estado.collect(::mostrar) }
        }
    }

    private fun mostrar(estado: Estado<Unit>) {
        binding.btnSiguiente.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumir()
                Toast.makeText(this, R.string.recuperar_enviado, Toast.LENGTH_LONG).show()
                finish()
            }
            is Estado.Error -> {
                viewModel.consumir()
                Toast.makeText(this, estado.mensaje, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }
}
