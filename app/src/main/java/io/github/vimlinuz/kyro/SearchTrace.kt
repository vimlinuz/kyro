package io.github.vimlinuz.kyro

import android.os.Trace
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent

// Only installed in benchmark builds. Never write query text to the system trace.
internal class SearchTrace : InputTransformation {
    private var edit = 0
    private var drawn = 0

    override fun TextFieldBuffer.transformInput() {
        edit++
        mark("input", edit)
    }

    fun currentEdit() = edit

    fun mark(
        stage: String,
        id: Int,
    ) {
        Trace.beginSection("Kyro.search.$stage.$id")
        Trace.endSection()
    }

    fun results(
        viewport: Modifier,
        id: Int,
    ) = viewport.drawWithContent {
        drawContent()
        if (id > drawn) {
            drawn = id
            mark("draw", id)
        }
    }
}
