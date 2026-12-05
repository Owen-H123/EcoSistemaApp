package com.hannahlab.ecoapp.ui.acceso

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.databinding.ActivityContactoPublicoBinding

/** Contáctanos para quien no tiene cuenta: aloja el formulario de ContactosFragment desde el Login. */
class ContactoPublicoActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityContactoPublicoBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.title = getString(R.string.contactos_titulo)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
