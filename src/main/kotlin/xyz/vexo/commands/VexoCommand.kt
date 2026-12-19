package xyz.vexo.commands

import com.github.stivais.commodore.Commodore
import gg.essential.universal.UScreen
import xyz.vexo.clickgui.ClickGui
import xyz.vexo.features.impl.mining.MineshaftMiningProfitTracker
import xyz.vexo.utils.MayorTracker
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
}
