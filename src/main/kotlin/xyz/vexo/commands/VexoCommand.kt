package xyz.vexo.commands

import com.github.stivais.commodore.Commodore
import com.github.stivais.commodore.utils.GreedyString
import gg.essential.universal.UScreen
import xyz.vexo.clickgui.ClickGui
import xyz.vexo.features.impl.mining.MineshaftMiningProfitTracker
import xyz.vexo.features.impl.mining.MiningStatsScanner
import xyz.vexo.utils.MayorTracker
import xyz.vexo.features.impl.chat.filter.CustomFilterRules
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
}
