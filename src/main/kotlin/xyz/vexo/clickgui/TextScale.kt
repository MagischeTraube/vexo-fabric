package xyz.vexo.clickgui

import gg.essential.elementa.UIComponent
import gg.essential.elementa.constraints.ConstraintType
import gg.essential.elementa.constraints.HeightConstraint
import gg.essential.elementa.constraints.resolution.ConstraintVisitor

/** Text scale that keeps its exact value; Elementa rounds others to whole pixels, which distorts text in small windows. */
private class ExactTextScale(private val scale: Float) : HeightConstraint {
    override var cachedValue = scale
    override var recalculate = false
    override var constrainTo: UIComponent? = null

    override fun getHeightImpl(component: UIComponent): Float = scale

    override fun getTextScale(component: UIComponent): Float = scale

    override fun visitImpl(visitor: ConstraintVisitor, type: ConstraintType) = Unit
}

fun Number.textScale(): HeightConstraint = ExactTextScale(toFloat() * guiScale)
