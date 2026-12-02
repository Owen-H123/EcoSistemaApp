package com.hannahlab.ecoapp.ui.panel

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityPanelBinding
import com.hannahlab.ecoapp.ui.acceso.AuthViewModel
import com.hannahlab.ecoapp.ui.acceso.LoginActivity
import com.hannahlab.ecoapp.ui.acceso.abrirComoInicio
import com.hannahlab.ecoapp.ui.panel.analisis.AnalisisFragment
import com.hannahlab.ecoapp.ui.panel.inicio.PanelInicioFragment
import com.hannahlab.ecoapp.ui.panel.perfil.PerfilFragment
import com.hannahlab.ecoapp.ui.panel.planilla.PlanillaFragment
import kotlinx.coroutines.launch

/** Zona privada del trabajador: Inicio, Análisis, Planilla y Perfil. El contenido cambia según el rol. */
class PanelActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPanelBinding
    private val authViewModel: AuthViewModel by viewModels()
    private val viewModel: PanelViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!authViewModel.haySesion) {
            abrirComoInicio(LoginActivity::class.java)
            finish()
            return
        }
        binding = ActivityPanelBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.bottomNav.setOnItemSelectedListener { item ->
            showSection(item.itemId)
            true
        }
        binding.bottomNav.setOnItemReselectedListener { }

        if (savedInstanceState == null) showSection(R.id.panel_inicio)
        mantenerDatosAlDia()
    }

    /** Mientras el panel está a la vista, trae de Firestore los cambios en fichas y horas. */
    private fun mantenerDatosAlDia() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.avisos.collect { Toast.makeText(this@PanelActivity, it, Toast.LENGTH_LONG).show() }
                }
                viewModel.sincronizar()
            }
        }
    }

    private fun showSection(itemId: Int) {
        val fragment = when (itemId) {
            R.id.panel_analisis -> AnalisisFragment()
            R.id.panel_planilla -> PlanillaFragment()
            R.id.panel_perfil -> PerfilFragment()
            else -> PanelInicioFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.panel_container, fragment)
            .commit()
    }
}
