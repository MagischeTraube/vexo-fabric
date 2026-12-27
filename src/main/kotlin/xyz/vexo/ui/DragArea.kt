package xyz.vexo.ui

/** Reports the pressed or dragged position as fractions of its size, each between 0 and 1. */
abstract class DragArea : Element() {
    protected abstract fun onMove(x: Float, y: Float)

    override fun onPress(x: Float, y: Float, button: Int): Boolean {
        onDrag(x, y)
        return true
    }

    override fun onDrag(x: Float, y: Float) =
        onMove(((x - left) / actualWidth).coerceIn(0f, 1f), ((y - top) / actualHeight).coerceIn(0f, 1f))
}
