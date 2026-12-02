package com.hannahlab.ecoapp.ui.main

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.fragment.app.Fragment
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityMainBinding
import com.hannahlab.ecoapp.ui.acceso.AuthViewModel
import com.hannahlab.ecoapp.ui.acceso.LoginActivity
import com.hannahlab.ecoapp.ui.acceso.abrirComoInicio
import com.hannahlab.ecoapp.ui.main.fragments.ContactosFragment
import com.hannahlab.ecoapp.ui.main.fragments.CuentaFragment
import com.hannahlab.ecoapp.ui.main.fragments.InicioFragment
import com.hannahlab.ecoapp.ui.main.fragments.NosotrosFragment

class MainActivity : AppCompatActivity() {

    private val authViewModel: AuthViewModel by viewModels()

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!authViewModel.haySesion) {
            abrirComoInicio(LoginActivity::class.java)
            finish()
            return
        }
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        // El DrawerLayout pinta la barra de estado con el color primario (lima); la dejamos negra
        binding.drawerLayout.setStatusBarBackgroundColor(getColor(R.color.eco_negro))

        val toggle = ActionBarDrawerToggle(
            this, binding.drawerLayout, binding.toolbar,
            R.string.drawer_open, R.string.drawer_close,
        )
        binding.drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        binding.navView.setNavigationItemSelectedListener { item ->
            if (item.itemId == R.id.nav_cerrar_sesion) {
                cerrarSesion()
                return@setNavigationItemSelectedListener false
            }
            showSection(item.itemId)
            binding.drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    binding.drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        if (savedInstanceState == null) {
            binding.navView.setCheckedItem(R.id.nav_inicio)
            showSection(R.id.nav_inicio)
        }
    }

    /** Permite que un fragment lleve a otra sección del drawer (ej. Inicio → Contactos). */
    fun navigateTo(itemId: Int) {
        binding.navView.setCheckedItem(itemId)
        showSection(itemId)
    }

    private fun showSection(itemId: Int) {
        val (fragment, title) = when (itemId) {
            R.id.nav_nosotros -> NosotrosFragment() to R.string.menu_nosotros
            R.id.nav_contactos -> ContactosFragment() to R.string.menu_contactos
            R.id.nav_login -> CuentaFragment() to R.string.menu_login
            else -> InicioFragment() to R.string.menu_inicio
        }
        replaceFragment(fragment)
        supportActionBar?.title = getString(title)
    }

    private fun cerrarSesion() {
        authViewModel.cerrarSesion()
        abrirComoInicio(LoginActivity::class.java)
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)
            .commit()
    }
}
