package xyz.vexo.clickgui.components.panels

import gg.essential.elementa.UIComponent
import gg.essential.elementa.components.UIBlock
import gg.essential.elementa.components.UIContainer
import gg.essential.elementa.components.UIRoundedRectangle
import gg.essential.elementa.components.Window
import gg.essential.elementa.constraints.CenterConstraint
import gg.essential.elementa.constraints.FillConstraint
import gg.essential.elementa.constraints.SiblingConstraint
import gg.essential.elementa.dsl.*
import gg.essential.elementa.effects.ScissorEffect
import xyz.vexo.clickgui.components.GuiText
import xyz.vexo.clickgui.components.guiWrappedText
import xyz.vexo.clickgui.theme.GuiFont
import xyz.vexo.clickgui.components.SlimScrollArea
import xyz.vexo.clickgui.components.ToggleSwitch
import xyz.vexo.clickgui.components.settings.SettingCategoryHeader
import xyz.vexo.clickgui.components.settings.createSettingRow
import xyz.vexo.clickgui.gpx
import xyz.vexo.clickgui.textScale
import xyz.vexo.clickgui.gsib
import xyz.vexo.clickgui.theme.Theme
import xyz.vexo.clickgui.theme.colorTo
import xyz.vexo.config.ConfigManager
import xyz.vexo.config.Setting
import xyz.vexo.config.SettingCategory
import xyz.vexo.config.impl.KeybindSetting
import xyz.vexo.features.Module

class ModuleSettingsView(
    val module: Module,
    private val activeKeybindSettings: MutableList<KeybindSetting>,
    private val onBack: () -> Unit
) : UIContainer() {

    private val scrollArea = SlimScrollArea(sidePadding = 0f)
    private var shownRows = emptyList<Row>()

    init {
        constrain {
            width = 100.percent()
            height = 100.percent()
        }

        createHeader() childOf this

        if (module.description.isNotEmpty()) {
            guiWrappedText(module.description).constrain {
                x = SIDE_PADDING.gpx()
                y = SiblingConstraint()
                width = 100.percent() - (2 * SIDE_PADDING).gpx()
                textScale = 1.textScale()
            }.setColor(Theme.textMuted()) childOf this
        }
        createSpacer(8f) childOf this
        createDivider() childOf this

        scrollArea.constrain {
            y = SiblingConstraint()
            width = 100.percent()
            height = FillConstraint() - 8.gpx()
        } childOf this

        showSettings()
    }

    fun releaseKeybinds() {
        activeKeybindSettings.forEach { it.listening = false }
        activeKeybindSettings.clear()
    }

    private fun createHeader(): UIComponent {
        val header = UIContainer().constrain {
            width = 100.percent()
            height = 36.gpx()
        }

        createBackButton() childOf header

        val titleArea = UIContainer().constrain {
            x = gsib(10f)
            y = CenterConstraint()
            width = 100.percent() - (2 * SIDE_PADDING + BACK_WIDTH + ToggleSwitch.WIDTH + 44f).gpx()
            height = 16.gpx()
        } childOf header
        titleArea.enableEffect(ScissorEffect())

        GuiText(module.name, GuiFont.bold).constrain {
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.accent()) childOf titleArea

        val toggle = ToggleSwitch(module.enabled).constrain {
            x = SIDE_PADDING.gpx(true)
            y = CenterConstraint()
        } childOf header
        toggle.onMouseClick {
            module.toggle()
            toggle.show(module.enabled)
        }

        FavoriteStar(module) {}.constrain {
            x = (SIDE_PADDING + ToggleSwitch.WIDTH + 4f).gpx(true)
            y = CenterConstraint()
        } childOf header

        return header
    }

    private fun createBackButton(): UIComponent {
        val button = UIContainer().constrain {
            x = SIDE_PADDING.gpx()
            y = CenterConstraint()
            width = BACK_WIDTH.gpx()
            height = 20.gpx()
        }
        val background = UIRoundedRectangle(4f).constrain {
            width = 100.percent()
            height = 100.percent()
        }.setColor(Theme.control()) childOf button

        GuiText("◀ Back").constrain {
            x = CenterConstraint()
            y = CenterConstraint()
            textScale = 1.textScale()
        }.setColor(Theme.textPrimary()) childOf button

        button.onMouseEnter { background.colorTo(Theme.accent()) }
        button.onMouseLeave { background.colorTo(Theme.control()) }
        button.onMouseClick { onBack() }
        return button
    }

    private sealed interface Row {
        data class Header(val category: SettingCategory) : Row
        data class Entry(val setting: Setting<*>) : Row
    }

    private fun visibleRows(): List<Row> = rowsIn(
        category = null,
        settings = ConfigManager.getSettingsFromModule(module).filter { it.shouldShowInGui() }
    )

    private fun rowsIn(category: SettingCategory?, settings: List<Setting<*>>): List<Row> {
        val entries = settings.filter { it.category == category }.map { Row.Entry(it) }
        val subcategories = settings
            .mapNotNull { setting -> setting.category?.path?.firstOrNull { it.parent == category } }
            .distinct()
        return entries + subcategories.flatMap {
            listOf(Row.Header(it)) + if (it.expanded) rowsIn(it, settings) else emptyList()
        }
    }

    private fun showSettings() {
        releaseKeybinds()
        shownRows = visibleRows()
        activeKeybindSettings += shownRows.filterIsInstance<Row.Entry>().map { it.setting }.filterIsInstance<KeybindSetting>()

        val list = scrollArea.content
        list.clearChildren()
        createSpacer(4f) childOf list
        shownRows.forEachIndexed { index, row ->
            val component = when (row) {
                is Row.Header -> SettingCategoryHeader(row.category, ::refreshIfVisibilityChanged)
                is Row.Entry -> {
                    val indent = (row.setting.category?.path?.size ?: 0) * SettingCategoryHeader.INDENT
                    if (index > 0 && shownRows[index - 1] is Row.Entry) createDivider(indent) childOf list
                    createSettingRow(row.setting, ::refreshIfVisibilityChanged).constrain {
                        x = indent.gpx()
                        width = 100.percent() - indent.gpx()
                    }
                }
            }
            component.constrain { y = gsib() } childOf list
        }
    }

    // Elementa locks the children list while it dispatches an event, so rebuild on the next frame.
    private fun refreshIfVisibilityChanged() = Window.enqueueRenderOperation {
        if (visibleRows() != shownRows) showSettings()
    }

    private fun createSpacer(size: Float): UIComponent = UIContainer().constrain {
        y = SiblingConstraint()
        width = 100.percent()
        height = size.gpx()
    }

    private fun createDivider(indent: Float = 0f): UIComponent = UIBlock(Theme.divider()).constrain {
        x = (SIDE_PADDING + indent).gpx()
        y = SiblingConstraint()
        width = 100.percent() - (2 * SIDE_PADDING + indent).gpx()
        height = 1.pixel()
    }

    private companion object {
        const val SIDE_PADDING = 12f
        const val BACK_WIDTH = 56f
    }
}
