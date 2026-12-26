package es.homelab.brisa

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.view.MotionEvent
import android.view.TextureView
import android.view.ViewConfiguration
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.PanZoomController

/**
 * GeckoView con «estirar hacia abajo para recargar». Solo se activa si Gecko dice que la web NO ha
 * usado el toque y que la página puede pasarse por arriba (no en mapas, chats o carruseles con
 * scroll propio). Es lo mismo que hace Firefox para Android (SwipeRefreshFeature).
 */
class PullGeckoView(ctx: Context) : GeckoView(ctx) {
    /**
     * Pinta la web en una TextureView, que el resto de la app puede leer: lo necesita el cristal real (Glass.kt).
     * Solo al crear la vista, antes de darle una sesión, y sin vuelta atrás: al volver a SurfaceView, GeckoView
     * ya no se entera de los cambios de superficie y se quedaría en blanco.
     */
    fun useReadableSurface() {
        setViewBackend(BACKEND_TEXTURE_VIEW)
        val tv = (0 until childCount).map { getChildAt(it) }.filterIsInstance<TextureView>().firstOrNull() ?: return
        val gecko = tv.surfaceTextureListener ?: return
        // GeckoView vuelve a registrar la superficie en CADA fotograma (y espera al compositor en el hilo principal).
        // Con saber cuándo se crea, cambia de tamaño o se destruye basta.
        tv.surfaceTextureListener = object : TextureView.SurfaceTextureListener by gecko {
            override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
        }
    }

    /** Distancia estirada en píxeles (0 = nada). */
    var onPull: ((Float) -> Unit)? = null
    /** Al soltar, con la distancia final. */
    var onRelease: ((Float) -> Unit)? = null
    var pullEnabled = true
    /** Toque suelto en la web: ni arrastrar, ni mantener pulsado, ni dos dedos. */
    var onTap: (() -> Unit)? = null

    private val slop = ViewConfiguration.get(ctx).scaledTouchSlop
    private var maybeTap = false
    private var startX = 0f
    private var startY = 0f
    private var canPull = false
    private var pulling = false
    /** Hay un dedo puesto que Gecko ya ha visto (ACTION_DOWN sin su UP/CANCEL). */
    private var touching = false

    /**
     * Cierra el toque a medias antes de quitarle la sesión a la vista (#53). Si no, a la sesión que se va
     * nunca le llega el UP/CANCEL, Gecko toma el dedo «quieto» por una pulsación larga y saca el menú de
     * enlace de esa pestaña encima de la siguiente.
     */
    fun cancelTouch() {
        if (!touching) return
        val now = android.os.SystemClock.uptimeMillis()
        val ev = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0f, 0f, 0)
        runCatching { onTouchEvent(ev) }
        ev.recycle()
        touching = false
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startX = ev.x; startY = ev.y; maybeTap = true; canPull = false; pulling = false; touching = true
                if (pullEnabled) {
                    // Este método ya entrega el toque a Gecko y además dice qué ha hecho con él
                    onTouchEventForDetailResult(ev).accept { d ->
                        if (d != null) canPull =
                            d.handledResult() != PanZoomController.INPUT_RESULT_HANDLED_CONTENT &&
                            (d.scrollableDirections() and PanZoomController.SCROLLABLE_FLAG_TOP) == 0 &&
                            (d.overscrollDirections() and PanZoomController.OVERSCROLL_FLAG_VERTICAL) != 0
                    }
                    return true
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> maybeTap = false
            MotionEvent.ACTION_MOVE -> {
                if (Math.hypot((ev.x - startX).toDouble(), (ev.y - startY).toDouble()) > slop) maybeTap = false
                if (canPull) {
                    val dy = ev.y - startY
                    if (dy > 0) { pulling = true; onPull?.invoke(dy) }
                    else if (pulling) { pulling = false; onPull?.invoke(0f) }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false
                if (maybeTap && ev.actionMasked == MotionEvent.ACTION_UP &&
                    ev.eventTime - ev.downTime < ViewConfiguration.getLongPressTimeout()) onTap?.invoke()
                maybeTap = false
                if (pulling) {
                    pulling = false
                    onRelease?.invoke(if (ev.actionMasked == MotionEvent.ACTION_UP) ev.y - startY else 0f)
                }
            }
        }
        return super.onTouchEvent(ev)
    }
}
