package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.*
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.*
import gg.essential.elementa.dsl.*
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.GuiPrefs
import xyz.vexo.clickgui.components.BorderedPanel
import xyz.vexo.clickgui.components.HueBar
import xyz.vexo.clickgui.components.PillButton
import xyz.vexo.clickgui.components.SvBox
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.gsib
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.Theme.withAlpha
import xyz.vexo.clickgui.theme.colorTo
import java.awt.Color
import kotlin.reflect.KMutableProperty0

class GuiSettingsOverlay(
    private val onApply: () -> Unit
) : UIContainer() {

    init {
        constrain {
            width = 100.percent()
            height = 100.percent()
        }

        val scrim = UIBlock(Theme.overlayScrim()).constrain {
            width = 100.percent()
            height = 100.percent()
        } childOf this
        scrim.onMouseClick { dismiss() }

        val card = BorderedPanel(6f, Theme.window().withAlpha(255)).constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            width = 300.gpx()
            height = 335.gpx()
        } childOf this
        card.onMouseClick { it.stopPropagation() }

        GuiText("GUI Settings", GuiFont.bold).constrain {
            x = 16.gpx()
            y = 16.gpx()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf card

        GuiText("Tune the look & feel").constrain {
            x = 16.gpx()
            y = 31.gpx()
            textScale = 1.textScale()
        }.setColor(Theme.textMuted()) childOf card

        val content = UIContainer().constrain {
            x = 14.gpx()
            y = 50.gpx()
            width = 100.percent() - 28.gpx()
            height = 100.percent() - 90.gpx()
        } childOf card

        var first = true
        fun nextY() = if (first) 0.pixels().also { first = false } else gsib(2f)

        toggleRow("Animations", GuiPrefs.animations) { GuiPrefs.animations = it }
            .constrain { y = nextY() } childOf content
        toggleRow("Glass / Transparency", GuiPrefs.blurGlass) { GuiPrefs.blurGlass = it }
            .constrain { y = nextY() } childOf content
        toggleRow("Glow", GuiPrefs.glow) { GuiPrefs.glow = it }
            .constrain { y = nextY() } childOf content
        toggleRow("Tooltips", GuiPrefs.tooltips) { GuiPrefs.tooltips = it }
            .constrain { y = nextY() } childOf content
        sizeRow("GUI Size", GuiPrefs::scale).constrain { y = nextY() } childOf content
        sizeRow("Feature Size", GuiPrefs::featureScale).constrain { y = nextY() } childOf content
        accentRow().constrain { y = nextY() } childOf content

        PillButton("Done", ::dismiss).constrain {
            x = CenterConstraint()
            y = 12.gpx(true)
        } childOf card
    }

    private fun dismiss() {
        GuiPrefs.save()
        parent.removeChild(this)
        onApply()
    }

    private fun toggleRow(label: String, initial: Boolean, onSet: (Boolean) -> Unit): UIComponent {
        return UIContainer().constrain {
            width = 100.percent()
            height = 21.gpx()
        }.apply {
            GuiText(label).constrain {
                x = 2.gpx()
                y = CenterConstraint()
                textScale = 1.textScale()
            }.setColor(Theme.textPrimary()) childOf this

            var value = initial
            val toggle = ToggleSwitch(value).constrain {
                x = 0.pixels(true)
                y = CenterConstraint()
            } childOf this

            toggle.onMouseClick {
                value = !value
                onSet(value)
                toggle.show(value)
            }
        }
    }

    private fun sizeRow(label: String, level: KMutableProperty0<Int>): UIComponent {
        return UIContainer().constrain {
            width = 100.percent()
            height = 21.gpx()
        }.apply {
            GuiText(label).constrain {
                x = 2.gpx()
                y = CenterConstraint()
                textScale = 1.textScale()
            }.setColor(Theme.textPrimary()) childOf this

            val row = UIContainer().constrain {
                x = 0.pixels(true)
                y = CenterConstraint()
                width = 80.gpx()
                height = 18.gpx()
            } childOf this

            val valueText = GuiText(level.get().toString()).constrain {
                x = CenterConstraint()
                y = CenterConstraint()
                textScale = 1.textScale()
            }.apply { setColor(Theme.accent()) } childOf row

            fun stepBtn(symbol: String, xRight: Boolean, delta: Int) {
                val b = UIRoundedRectangle(5f).constrain {
                    x = if (xRight) 0.pixels(true) else 0.pixels()
                    y = CenterConstraint()
                    width = 18.gpx()
                    height = 18.gpx()
                }.setColor(Theme.control()) childOf row

                GuiText(symbol).constrain {
                    x = CenterConstraint()
                    y = CenterConstraint()
                    textScale = 1.textScale()
                }.setColor(Theme.textPrimary()) childOf b

                b.onMouseEnter { b.colorTo(Theme.accent()) }
                b.onMouseLeave { b.colorTo(Theme.control()) }
                b.onMouseClick {
                    level.set(level.get() + delta)
                    valueText.setText(level.get().toString())
                }
            }

            stepBtn("-", false, -1)
            stepBtn("+", true, 1)
        }
    }

    private fun accentRow(): UIComponent {
        return UIContainer().constrain {
            width = 100.percent()
            height = (22f + HueBar.HEIGHT + 4f + ACCENT_BOX_HEIGHT).gpx()
        }.apply {
            GuiText("Accent color").constrain {
                x = 2.gpx()
                y = 6.gpx()
                textScale = 1.textScale()
            }.setColor(Theme.textPrimary()) childOf this

            val preview = UIRoundedRectangle(4f).constrain {
                x = 0.pixels(true)
                y = 3.gpx()
                width = 22.gpx()
                height = 14.gpx()
            }.setColor(GuiPrefs.accentColor) childOf this

            val hsb = Color.RGBtoHSB(
                GuiPrefs.accentColor.red,
                GuiPrefs.accentColor.green,
                GuiPrefs.accentColor.blue,
                null
            )
            var hue = hsb[0]
            var saturation = hsb[1]
            var brightness = hsb[2]
            var svBox: SvBox? = null

            fun applyAccent() {
                val color = Color.getHSBColor(hue, saturation, brightness)
                GuiPrefs.accentColor = color
                preview.setColor(color)
            }

            val hueBar = HueBar(hue) { newHue ->
                hue = newHue
                svBox!!.updateColor(Color.getHSBColor(hue, 1f, 1f))
                applyAccent()
            }.constrain {
                x = 0.gpx()
                y = 22.gpx()
                width = 100.percent()
                height = HueBar.HEIGHT.gpx()
            } childOf this

            svBox = SvBox(GuiPrefs.accentColor, onChange = { s, b ->
                saturation = s
                brightness = b
                applyAccent()
            }, initHeight = ACCENT_BOX_HEIGHT).constrain {
                x = 0.gpx()
                y = (22f + HueBar.HEIGHT + 4f).gpx()
                width = 100.percent()
                height = ACCENT_BOX_HEIGHT.gpx()
            } childOf this
        }
    }

    private companion object {
        const val ACCENT_BOX_HEIGHT = 60f
    }
}
