package com.hannahlab.ecoapp.ui.mensajes

import android.os.Bundle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.repository.MensajeRecibido
import com.hannahlab.ecoapp.databinding.ActivityMensajesBinding
import com.hannahlab.ecoapp.ui.Estado
import kotlinx.coroutines.launch

/** Lista de mensajes recibidos desde Contáctanos. Solo el administrador entra aquí. */
class MensajesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMensajesBinding
    private val viewModel: MensajesViewModel by viewModels()
    private val adapter = MensajeAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!viewModel.esAdmin) {
            finish()
            return
        }
        binding = ActivityMensajesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.mensajes_titulo)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        binding.rvMensajes.layoutManager = LinearLayoutManager(this)
        binding.rvMensajes.adapter = adapter

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.mensajes.collect(::mostrar) }
        }
    }

    private fun mostrar(estado: Estado<List<MensajeRecibido>>) {
        binding.progreso.isVisible = estado is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                adapter.submitList(estado.dato)
                binding.tvVacio.setText(R.string.mensajes_vacio)
                binding.tvVacio.isVisible = estado.dato.isEmpty()
            }
            is Estado.Error -> {
                adapter.submitList(emptyList())
                binding.tvVacio.setText(estado.mensaje)
                binding.tvVacio.isVisible = true
            }
            else -> Unit
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
