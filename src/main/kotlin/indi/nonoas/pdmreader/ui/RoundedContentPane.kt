package indi.nonoas.pdmreader.ui

import javafx.scene.Node
import javafx.scene.layout.StackPane
import javafx.scene.shape.Rectangle

internal class RoundedContentPane(content: Node) : StackPane() {
    private val viewport = StackPane(content)
    private val contentClip = Rectangle()

    init {
        styleClass.addAll("rounded-content", "theme-surface")
        viewport.minWidth = 0.0
        viewport.minHeight = 0.0
        viewport.clip = contentClip
        children.add(viewport)
    }

    override fun layoutChildren() {
        super.layoutChildren()
        // Clip the inner background only; the outer CSS border stays fully visible.
        val outerRadius = border?.strokes?.firstOrNull()?.radii?.topLeftHorizontalRadius ?: 0.0
        val innerRadius = (outerRadius - maxOf(insets.top, insets.left)).coerceAtLeast(0.0)
        contentClip.width = viewport.width
        contentClip.height = viewport.height
        contentClip.arcWidth = innerRadius * 2
        contentClip.arcHeight = innerRadius * 2
    }
}
