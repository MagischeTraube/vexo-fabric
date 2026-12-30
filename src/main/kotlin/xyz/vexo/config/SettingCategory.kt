package xyz.vexo.config

/**
 * Collapsible heading in a module's settings. Assign settings to it with [Setting.category]; with a [parent] it
 * becomes a subcategory. Declare it above the settings that use it, otherwise it is still null for them.
 */
class SettingCategory(val name: String, val parent: SettingCategory? = null) {

    /** This category and everything it is nested in, outermost first. */
    val path: List<SettingCategory> = parent?.path.orEmpty() + this

    /** Reset every time the module's settings are opened. */
    var expanded = false
}
