package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.constraints.SiblingConstraint
import gg.essential.elementa.dsl.*
import gg.essential.elementa.effects.ScissorEffect
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.Tooltip
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.config.ConfigManager
import xyz.vexo.features.Module

class ModuleCard(
    private val module: Module,
    private val searchText: String,
    private val onOpenSettings: (ModuleCard) -> Unit,
    onFavoriteChanged: () -> Unit
) : UIContainer() {

    private val toggle = ToggleSwitch(module.enabled)
    private val star = FavoriteStar(module, onFavoriteChanged)
    private val hasSettings = ConfigManager.getSettingsFromModule(module).any { it.visible }

    init {
        constrain {
            width = 100.percent()
            height = 30.gpx()
        }

        val background = UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.moduleRow()) childOf this

        createName() childOf this
        if (hasSettings) createSettingsArrow() childOf this

        toggle.constrain {
            x = 30.gpx(true)
            y = CenterConstraint()
        } childOf this

        star.constrain {
            x = (34f + ToggleSwitch.WIDTH).gpx(true)
            y = CenterConstraint()
        } childOf this

        onMouseEnter {
            background.colorTo(Theme.moduleRowHover())
            Tooltip.show(module.description, this)
        }
        onMouseLeave {
            background.colorTo(Theme.moduleRow())
            Tooltip.hide()
        }
        onMouseClick { event ->
            when (event.mouseButton) {
                0 -> {
                    module.toggle()
                    toggle.show(module.enabled)
                }
                1 -> if (hasSettings) onOpenSettings(this@ModuleCard)
            }
        }
    }

    fun refresh() {
        toggle.show(module.enabled)
        star.refresh()
    }

    private fun createName(): UIComponent {
        val name = module.name
        val matchStart = if (searchText.isEmpty()) -1 else name.indexOf(searchText, ignoreCase = true)
        val matchEnd = matchStart + searchText.length
        val parts = if (matchStart < 0) listOf(name to Theme.textPrimary()) else listOf(
            name.substring(0, matchStart) to Theme.textPrimary(),
            name.substring(matchStart, matchEnd) to Theme.accent(),
            name.substring(matchEnd) to Theme.textPrimary()
        )

        return UIContainer().constrain {
            x = 12.gpx()
            y = CenterConstraint()
            width = 100.percent() - 110.gpx()
            height = 16.gpx()
        }.apply {
            enableEffect(ScissorEffect())
            parts.filter { (text, _) -> text.isNotEmpty() }.forEach { (text, color) ->
                GuiText(text).constrain {
                    x = SiblingConstraint()
                    y = CenterConstraint()
                    textScale = 1.textScale()
                }.setColor(color) childOf this
            }
        }
    }

    private fun createSettingsArrow(): UIComponent {
        val area = UIContainer().constrain {
            x = 6.gpx(true)
            width = 20.gpx()
            height = 100.percent()
        }
        val arrow = GuiText("▶").constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textMuted()) childOf area

        area.onMouseEnter { arrow.colorTo(Theme.accent()) }
        area.onMouseLeave { arrow.colorTo(Theme.textMuted()) }
        area.onMouseClick { event ->
            event.stopPropagation()
            onOpenSettings(this@ModuleCard)
        }
        return area
    }
}
