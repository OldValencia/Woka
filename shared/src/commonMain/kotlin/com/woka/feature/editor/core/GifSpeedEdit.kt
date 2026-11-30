package com.woka.feature.editor.core

import com.woka.core.ui.components.frames.FrameSpeedScale

internal const val GIF_SPEED_OP = "gif-speed"
private const val FACTOR = "factor"

internal fun gifSpeedOp(speed: Float): ToolOp =
    ToolOp(GIF_SPEED_OP, ParamSet(mapOf(FACTOR to FloatValue(speed))))

internal fun EditDocument.gifSpeed(): Float {
    val op = pending?.takeIf { it.toolId == GIF_SPEED_OP } ?: ops.lastOrNull { it.toolId == GIF_SPEED_OP }
    val speed = (op?.params?.values?.get(FACTOR) as? FloatValue)?.value
    return speed?.takeIf { it in FrameSpeedScale.MIN..FrameSpeedScale.MAX } ?: 1f
}

internal fun EditorSession.settleGifSpeed() {
    val document = _document.value
    if (document.pending?.toolId != GIF_SPEED_OP) return
    when {
        document.gifSpeed() == 1f -> drop(GIF_SPEED_OP)
        document.pending == document.ops.lastOrNull { it.toolId == GIF_SPEED_OP } -> cancelPending()
        else -> commit(ToolCardinality.Single)
    }
}
