package com.hannahlab.ecoapp.ui.mensajes

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.hannahlab.ecoapp.R
import com.hannahlab.ecoapp.data.repository.MensajeRecibido
import com.hannahlab.ecoapp.databinding.ItemMensajeBinding
import com.hannahlab.ecoapp.util.Fechas

/** Tarjetas con el asunto, el remitente, la fecha y el texto de cada mensaje. */
class MensajeAdapter : ListAdapter<MensajeRecibido, MensajeAdapter.ViewHolder>(DIFF) {

    class ViewHolder(val binding: ItemMensajeBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemMensajeBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val contexto = holder.itemView.context
        with(holder.binding) {
            tvAsunto.text = item.asunto
            tvRemitente.text = "${item.nombre} · ${item.correo}"
            tvTelefono.isVisible = item.telefono.isNotEmpty()
            tvTelefono.text = contexto.getString(R.string.mensajes_telefono, item.telefono)
            tvFecha.isVisible = item.fecha != null
            tvFecha.text = item.fecha?.let(Fechas::formatoFechaHora).orEmpty()
            tvMensaje.text = item.mensaje
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<MensajeRecibido>() {
            override fun areItemsTheSame(oldItem: MensajeRecibido, newItem: MensajeRecibido) = oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: MensajeRecibido, newItem: MensajeRecibido) = oldItem == newItem
        }
    }
}
