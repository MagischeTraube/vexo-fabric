package xyz.vexo.features.impl.chat.rules

import xyz.vexo.Vexo.mc
import xyz.vexo.config.impl.ButtonSetting
import xyz.vexo.events.EventHandler
import xyz.vexo.events.impl.ChatMessageCancelEvent
import xyz.vexo.features.Module
import xyz.vexo.features.impl.chat.ChatScroll
import xyz.vexo.features.impl.chat.ChatStacking
import xyz.vexo.features.impl.chat.filter.MessagePattern
import xyz.vexo.mixin.ChatComponentAccessor
import xyz.vexo.utils.modClickableMessage
import xyz.vexo.utils.modMessage
import xyz.vexo.utils.removeFormatting

object CustomFilterRules : Module(
    name = "Custom Filter Rules",
    description = "Hides or replaces chat messages with your own rules",
    toggled = false
) {
    private const val REPLACE_SEPARATOR = " -> "

    private val editRules by ButtonSetting("Rules", "Create and edit your rules") { openGui() }

    @EventHandler
    fun onChat(event: ChatMessageCancelEvent) {
        val rule = RuleStore.firstMatch(event.unformattedMessage) ?: return
        rule.replacementFor(event.unformattedMessage)?.let { modMessage(it, prefix = "") }
        event.cancel()
    }

    /** Whether a rule takes care of this message, so that other filters leave it alone. */
    fun handles(message: String) = enabled && RuleStore.firstMatch(message) != null

    fun openGui() = mc.gui.setScreen(FilterRulesGui(mc.gui.screen()))

    fun hideSimilar(message: String) {
        val rule = FilterRule(MessagePattern.similarTo(ChatStacking.withoutStackCounter(message)).text)
        if (!rule.isValid) return tooBroad()
        RuleStore.add(rule)
        removeFromChat(rule)
        modClickableMessage("§aHiding messages like this from now on. §7[Click to undo]", "/vexo filter remove ${RuleStore.rules.size}")
    }

    fun addHide(text: String) {
        add(FilterRule(text))
    }

    fun addReplace(input: String) {
        val text = input.substringBefore(REPLACE_SEPARATOR, missingDelimiterValue = "")
        val replacement = input.substringAfter(REPLACE_SEPARATOR, missingDelimiterValue = "")
        if (text.isBlank() || replacement.isBlank()) {
            modMessage("§cUsage: /vexo filter replace <message>$REPLACE_SEPARATOR<new message>")
            return
        }
        add(FilterRule(text, replacement))
    }

    private fun tooBroad() = modMessage("§cThat would catch almost every message, so no rule was added.")

    private fun add(rule: FilterRule) {
        if (!rule.isValid) return tooBroad()
        RuleStore.add(rule)
        modMessage("§aAdded rule §7#${RuleStore.rules.size}§a.")
        if (!enabled) modMessage("§eEnable the Custom Filter Rules module for your rules to work.")
    }

    fun remove(number: Int) {
        val rule = RuleStore.rules.getOrNull(number - 1)
        if (rule == null) {
            modMessage("§cNo rule #$number.")
            return
        }
        RuleStore.remove(rule)
        modMessage("§aRemoved rule: §7${rule.text}")
    }

    fun test(message: String) {
        val rule = RuleStore.firstMatch(message)
        val replacement = rule?.replacementFor(message)
        when {
            rule == null -> modMessage("§7No rule matches this message.")
            replacement == null -> modMessage("§7This message would be hidden.")
            else -> modMessage("§7Would become: §r$replacement")
        }
    }

    private fun removeFromChat(rule: FilterRule) {
        val accessor = mc.gui.hud.chat as ChatComponentAccessor
        val all = accessor.vexoAllMessages()
        val matching = all.filter { rule.matches(it.content().string.removeFormatting()) }
        all.removeAll(matching.toSet())
        matching.forEach { ChatScroll.removeLines(accessor, it) }
    }
}
