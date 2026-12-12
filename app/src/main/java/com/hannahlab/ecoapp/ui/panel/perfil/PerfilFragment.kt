package com.hannahlab.ecoapp.ui.panel.perfil

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.FragmentPerfilBinding
import com.hannahlab.ecoapp.ui.acceso.LoginActivity
import com.hannahlab.ecoapp.ui.acceso.abrirComoInicio
import com.hannahlab.ecoapp.ui.mensajes.MensajesActivity
import com.hannahlab.ecoapp.ui.panel.PanelViewModel
import com.hannahlab.ecoapp.ui.trabajador.TrabajadorFormActivity
import com.hannahlab.ecoapp.util.Formato
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

class PerfilFragment : Fragment(R.layout.fragment_perfil) {

    private var _binding: FragmentPerfilBinding? = null
    private val binding get() = _binding!!
    private val viewModel: PanelViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPerfilBinding.bind(view)

        binding.btnNuevoTrabajador.isVisible = viewModel.esAdmin
        binding.btnNuevoTrabajador.setOnClickListener {
            startActivity(Intent(requireContext(), TrabajadorFormActivity::class.java))
        }
        binding.btnMensajes.isVisible = viewModel.esAdmin
        binding.btnMensajes.setOnClickListener {
            startActivity(Intent(requireContext(), MensajesActivity::class.java))
        }
        binding.btnCerrarSesion.setOnClickListener {
            viewModel.cerrarSesion()
            requireContext().abrirComoInicio(LoginActivity::class.java)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.perfil.filterNotNull().collect { usuario ->
                    binding.tvInicial.text = usuario.nombre.take(1).uppercase()
                    binding.tvNombre.text = usuario.nombre
                    binding.tvRol.setText(if (usuario.esAdmin) R.string.rol_admin else R.string.rol_developer)
                    binding.tvCorreo.text = usuario.correo
                    binding.tvCargo.text = usuario.cargo
                    binding.tvMeta.text = Formato.horas(usuario.metaHoras)
                    binding.tvTarifa.text = Formato.soles(usuario.tarifaHora)
                }
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
