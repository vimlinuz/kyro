package io.github.vimlinuz.kyro

import android.appwidget.AppWidgetHostView
import android.content.Context
import android.graphics.drawable.Drawable
import android.view.View

// Only the provider's separate background may fade. Text, images and controls stay opaque.
internal class WidgetSurface(
    context: Context,
) : AppWidgetHostView(context) {
    private var originalAlpha = 255
    private var adjusted: Drawable? = null
    var opacity = 100
        set(value) {
            if (field == value) return
            field = value
            applyOpacity()
        }

    override fun onLayout(
        changed: Boolean,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        super.onLayout(changed, left, top, right, bottom)
        applyOpacity()
    }

    private fun applyOpacity() {
        if (opacity == 100 && adjusted == null) return
        val root = getChildAt(0)
        val background = root?.findViewById<View>(android.R.id.background)?.background ?: root?.background
        if (adjusted !== background || opacity == 100) {
            adjusted?.alpha = originalAlpha
            adjusted = null
            if (background == null || opacity == 100) return
            adjusted = background.mutate()
            originalAlpha = background.alpha
        }
        val target = originalAlpha * opacity / 100
        adjusted?.let { if (it.alpha != target) it.alpha = target }
    }
}
