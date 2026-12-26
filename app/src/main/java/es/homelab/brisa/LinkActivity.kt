package es.homelab.brisa

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Entrada de los enlaces que mandan otras apps. No pinta nada: los pasa a [MainActivity] en la tarea de Brisa.
 * Si los recibiera MainActivity, una app que abre el enlace esperando respuesta (el inicio de sesión de Nextcloud)
 * se quedaba con Brisa DENTRO de su tarea: tapada por ella, sin poder volver y sin poder cerrar una sin la otra.
 */
class LinkActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Solo la dirección: ni los extras ni las opciones de quien llama
        intent?.dataString?.let(::safeIncoming)?.let {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(it), this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }
}
