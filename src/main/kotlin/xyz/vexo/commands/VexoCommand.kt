package xyz.vexo.commands

import com.github.stivais.commodore.Commodore
import com.github.stivais.commodore.utils.GreedyString
import gg.essential.universal.UScreen
import xyz.vexo.clickgui.ClickGui
import xyz.vexo.features.impl.mining.MineshaftMiningProfitTracker
import xyz.vexo.features.impl.mining.MiningStatsScanner
import xyz.vexo.utils.MayorTracker
import xyz.vexo.features.impl.chat.filter.CustomFilterRules
import xyz.vexo.features.impl.misc.reminders.ReminderCommands
import xyz.vexo.utils.runAfterClientTicks
import xyz.vexo.hud.MoveActiveHudsGui

val VexoCommand = Commodore("vexo") {
    runs {
        runAfterClientTicks(1) {
            UScreen.displayScreen(ClickGui())
        }
    }

    literal("move").runs {
        runAfterClientTicks(1) {
            UScreen.displayScreen(MoveActiveHudsGui())
        }
    }

    literal("miningprofit") {
        literal("reset").runs { MineshaftMiningProfitTracker.reset() }
    }

    literal("mayor").runs { MayorTracker.update() }

    literal("gems").runs { showGemPrices() }

    literal("miningstats") {
        runs { MiningStatsScanner.start() }
        literal("ready").runs { MiningStatsScanner.ready() }
        literal("skip").runs { MiningStatsScanner.skip() }
        literal("cancel").runs { MiningStatsScanner.cancel() }
    }

    literal("filter") {
        runs { CustomFilterRules.printList() }
        literal("hide").runs { pattern: GreedyString -> CustomFilterRules.addHide(pattern.string) }
        literal("replace").runs { rule: GreedyString -> CustomFilterRules.addReplace(rule.string) }
        literal("remove").runs { number: Int -> CustomFilterRules.remove(number) }
        literal("test").runs { message: GreedyString -> CustomFilterRules.test(message.string) }
    }

    literal("reminder") {
        runs { ReminderCommands.printList() }
        literal("in").runs { reminder: GreedyString -> ReminderCommands.addOnce(reminder.string) }
        literal("every").runs { reminder: GreedyString -> ReminderCommands.addRepeating(reminder.string) }
        literal("daily").runs { reminder: GreedyString -> ReminderCommands.addDaily(reminder.string) }
        literal("chat").runs { reminder: GreedyString -> ReminderCommands.addChat(reminder.string) }
        literal("remove").runs { number: Int -> ReminderCommands.remove(number) }
        literal("ubik").runs { ReminderCommands.startUbiksCube() }
    }
}
