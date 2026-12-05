package com.hannahlab.ecoapp.ui.main.fragments

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.FragmentLoginBinding
import com.hannahlab.ecoapp.ui.Estado
import com.hannahlab.ecoapp.ui.acceso.AuthViewModel
import com.hannahlab.ecoapp.ui.acceso.ContactoPublicoActivity
import com.hannahlab.ecoapp.ui.acceso.abrirComoInicio
import com.hannahlab.ecoapp.ui.main.MainActivity
import com.hannahlab.ecoapp.ui.recuperar.RecuperarContrasenaActivity
import com.hannahlab.ecoapp.ui.registro.RegistroActivity
import kotlinx.coroutines.launch

class LoginFragment : Fragment(R.layout.fragment_login) {

    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private val viewModel: AuthViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentLoginBinding.bind(view)

        binding.btnIngresar.setOnClickListener {
            if (isFormValid()) {
                val correo = binding.etCorreo.text.toString().trim().lowercase()
                viewModel.iniciarSesion(correo, binding.etContrasena.text.toString())
            }
        }
        binding.btnRegistrarse.setOnClickListener {
            startActivity(Intent(requireContext(), RegistroActivity::class.java))
        }
        binding.tvOlvide.setOnClickListener {
            startActivity(Intent(requireContext(), RecuperarContrasenaActivity::class.java))
        }
        binding.tvContactanos.setOnClickListener {
            startActivity(Intent(requireContext(), ContactoPublicoActivity::class.java))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.estado.collect(::mostrar)
            }
        }
    }

    private fun mostrar(estado: Estado<Unit>) {
        binding.btnIngresar.isEnabled = estado !is Estado.Cargando
        when (estado) {
            is Estado.Exito -> {
                viewModel.consumir()
                requireContext().abrirComoInicio(MainActivity::class.java)
            }
            is Estado.Error -> {
                viewModel.consumir()
                Toast.makeText(requireContext(), estado.mensaje, Toast.LENGTH_LONG).show()
            }
            else -> Unit
        }
    }

    private fun isFormValid(): Boolean {
        val correo = binding.etCorreo.text?.toString()?.trim().orEmpty()
        val contrasena = binding.etContrasena.text?.toString().orEmpty()

        binding.tilCorreo.error = when {
            correo.isEmpty() -> getString(R.string.error_obligatorio)
            !Patterns.EMAIL_ADDRESS.matcher(correo).matches() -> getString(R.string.error_correo)
            else -> null
        }
        binding.tilContrasena.error =
            if (contrasena.isEmpty()) getString(R.string.error_obligatorio) else null

        return binding.tilCorreo.error == null && binding.tilContrasena.error == null
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
