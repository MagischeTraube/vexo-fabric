package xyz.vexo.features.impl.chat.filter

object FilterPatterns {
    val randomSpam = listOf(
        Regex("""This block is already occupied!"""),
        Regex("""AUTO-PICKUP! Drop sent to your inventory! \[I GET IT]"""),
        Regex("""Warping you to your SkyBlock island\.\.\."""),
        Regex("""You earned .+ Event EXP from playing SkyBlock!"""),
        Regex("""Warping\.\.\."""),
        Regex("""Watchdog has banned .+ players in the last 7 days\."""),
        Regex("""RARE REWARD!.+"""),
        Regex("""You are playing on profile: .+"""),
        Regex("""Profile ID:.+"""),
        Regex("""Woah! Slow down there!"""),
        Regex("""Woah slow down, you're doing that too fast!"""),
        Regex("""Command Failed: This command is on cooldown! Try again in about a second!"""),
        Regex("""Your Auto Recombobulator recombobulated.+"""),
        Regex("""Blacklisted modifications are a bannable offense!"""),
        Regex("""\[WATCHDOG ANNOUNCEMENT]"""),
        Regex("""Staff have banned an additional .+"""),
        Regex("""You sold .+ x.+ for .+"""),
        Regex("""You don't have enough space in your inventory to pick up this item!.+"""),
        Regex("""Inventory full\? Don't forget to check out your Storage inside the SkyBlock Menu!"""),
        Regex("""^\s+$"""),
        Regex("""You are not allowed to use Potion Effects.+"""),
        Regex("""You summoned your .+"""),
        Regex("""Moved .+ Ender Pearl from your Sacks to your inventory\."""),
        Regex("""There are blocks in the way!"""),
        Regex("""Click here to view them!"""),
        Regex(""".+ joined the lobby!.*"""),
        Regex("""Welcome to Hypixel SkyBlock!"""),
        Regex("""Latest update: SkyBlock .+"""),
        Regex("""BONUS! Temporarily earn 5% more skill experience!"""),
        Regex("""Sending to server .+"""),
        Regex("""Queuing\.\.\. .+"""),
        Regex("""Your .+ hit .+ for [\d,.]+ damage\."""),
        Regex("""You do not have enough mana to do this!"""),
        Regex("""\w+ Kill Combo"""),
        Regex("""You earned .+ GEXP.*"""),
        Regex("""This menu is disabled here!"""),
        Regex("""This item is on cooldown.+"""),
        Regex("""This ability is on cooldown.+"""),
        Regex("""Please wait a few seconds between refreshing!"""),
        Regex("""You cannot hit the silverfish while it's moving!"""),
        Regex("""Your Kill Combo has expired! You reached a .+ Kill Combo!"""),
        Regex("""Your active Potion Effects have been paused and stored\..+Dungeons!"""),
        Regex("""FISHING FESTIVAL The festival is now underway!.*"""),
        Regex("""Attempting to add you to the party\.\.\."""),
        Regex("""Mythological Rituals! A mythological creature spawned!"""),
        Regex("""HOPPITY'S HUNT You found a Hitman Egg!""")
    )

    val dungeonSpam = listOf(
        Regex("""Creeper Veil Activated!"""),
        Regex("""Creeper Veil De-activated!"""),
        Regex("""\w+ has obtained Revive Stone!"""),
        Regex("""^\[NPC] Mort:.*$"""),
        Regex("""The Crusher hit you for .+ damage!"""),
        Regex("""Your Spirit Pet healed .+ for .+ health!"""),
        Regex(""".+ granted you .+"""),
        Regex(""".+ Granted you .+"""),
        Regex("""Goldor's TNT Trap hit you for .+ true damage\."""),
        Regex("""A Blood Key was picked up"""),
        Regex("""This Terminal doesn't seem to be responsive at the moment\."""),
        Regex("""⚠ Maxor is enraged! ⚠"""),
        Regex("""⚠ Storm is enraged! ⚠"""),
        Regex("""Giga Lightning.+"""),
        Regex("""Necron's Nuclear Frenzy hit you for .+ damage\."""),
        Regex("""Maxor's Frenzy hit you for .+ damage\."""),
        Regex("""Goldor's Frenzy hit you for .+ damage\."""),
        Regex("""Someone has already activated this lever!"""),
        Regex("""Goldor's Greatsword hit you for .+ damage\."""),
        Regex("""A mystical force in this room prevents you from using that ability!"""),
        Regex("""The Frozen Adventurer used Ice Spray on you!"""),
        Regex("""It isn't your turn!"""),
        Regex("""That chest is locked!"""),
        Regex("""Don't move diagonally! Bad!"""),
        Regex("""Oops! You stepped on the wrong block!"""),
        Regex("""A shiver runs down your spine\.\.\."""),
        Regex("""The BLOOD DOOR has been opened!"""),
        Regex("""Your Ultimate is currently on cooldown for .+ seconds\."""),
        Regex("""ESSENCE! .+ found .+ Essence!"""),
        Regex("""This lever has already been used\."""),
        Regex("""You hear the sound of something opening\.\.\."""),
        Regex("""This chest has already been searched!"""),
        Regex(""".+ has obtained .+!"""),
        Regex(""".*Also granted you.+"""),
        Regex("""The Lost Adventurer used Dragon's Breath on you!"""),
        Regex("""Throwing Axe is now available!"""),
        Regex("""Used Throwing Axe!"""),
        Regex("""\[STATUE] Oruo the Omniscient: (?!I am Oruo the Omniscient\.).+"""),
        Regex("""\[NPC] Hugo"""),
        Regex("""PUZZLE SOLVED!.+"""),
        Regex("""DUNGEON BUFF! .+"""),
        Regex("""A Crypt Wither Skull exploded, hitting you for .+ damage\."""),
        Regex("""\w+ opened a WITHER door!"""),
        Regex("""\[(Tank|Healer|Mage|Archer|Berserk)] .+"""),
        Regex("""\[SKULL] .+"""),
        Regex("""\[BOMB] Creeper:.+"""),
        Regex("""\[BOSS].+"""),
        Regex("""\[CROWD] .+"""),
        Regex("""The .+ Trap hit you for .+ damage!"""),
        Regex("""(Healer|Archer|Mage|Tank|Berserk) Milestone.+"""),
        Regex("""Your .+ stats are doubled because you are the only player using this class!"""),
        Regex(""".+ is now (available|ready)!"""),
        Regex("""\w+ Milestone \d+:.+"""),
        Regex("""RIGHT CLICK on .+ to open it\..+"""),
        Regex("""Thunderstorm is ready to use! Press DROP to activate it!"""),
        Regex(""".+ unlocked .+ Essence( x\d+)?!"""),
        Regex("""You do not have the key for this door!"""),
        Regex("""The Stormy .+ struck you for .+ damage!"""),
        Regex(""".+ has obtained Blood Key!"""),
        Regex("""The Flamethrower hit you for .+ damage!"""),
        Regex(""".+ found a Wither Essence! Everyone gains an extra essence!"""),
        Regex(""".+ is ready to use! Press DROP to activate it!"""),
        Regex("""This creature is immune to this kind of magic!"""),
        Regex("""Moved .+ from your Sacks to your inventory\."""),
        Regex("""◕ \w+ picked up your .+ Orb!"""),
        Regex("""Your tether with .+ healed you for .+ health!"""),
        Regex("""Guided Sheep is now available!"""),
        Regex("""Your bone plating reduced the damage you took by .+""")
    )

    val rareDrops = listOf(
        Regex("""^RARE DROP!(?!.*Ice Spray).+""")
    )

    val sacks = listOf(
        Regex("""\[Sacks] .+ item.+""")
    )

    val shardDrops = listOf(
        Regex("""^NAGA.*$"""),
        Regex("""^CHARM.*$"""),
        Regex("""^SALT.*$"""),
        Regex("""LOOT SHARE You received .* Shards for assisting .*!""")
    )

    val ringOfLove = listOf(
        Regex("""^Your Legendary Ring of Love requires higher quest completion!"""),
        Regex("""^Its stats and effects don't apply!""")
    )

    val tedKernel = listOf(
        Regex("""\[NPC] Feast Chef Ted: Thanks for the donation! I've added a Kernel to your purse\.""")
    )

    val torrhusNoise = listOf(
        Regex("""You stick your hand into the honeyhive and feel around..."""),
        Regex("""A Honeybuzz appeared, angry at you for stealing its honey!""")
    )

    val safari = listOf(
        Regex("""^FLOOR DROP! You found .+ on the ground!$"""),
        Regex("""Your Critter Capsule doesn't seem to work on this creature..."""),
        Regex("""You threw a Critter Capsule at the .+!"""),
        Regex("""The .+ escaped your Critter Capsule!"""),
        Regex("""You startled the Bloodbat!"""),
        Regex("""You used the Soothing Incense to light the candle! +."""),
        Regex("""This candle is already lit..."""),
        Regex("""A rumbling sound can be heard, and the door at the back of the chamber opens..."""),
        Regex("""Your ritual summoned a Doomspiral into this world. Stay still."""),
        Regex(""" Something stirs in the Haunted Biome..."""),
        Regex("""The darkness in the Haunted Biome fades away..."""),
        Regex("""You hear the sound of massive footsteps echoing through the Icy Biome... What could it be?"""),
        Regex("""You found a Duplico that was disguised as a block!"""),
        Regex("""The cave is collapsing..."""),
        Regex("""The cave opens up again..."""),
        Regex("""You wake up suddenly..."""),
        Regex("""A Gimmiegold appeared out of nowhere and gobbled up your Shining Coin!""")
    )

    val kuudraElle = listOf(
        Regex("""^\[NPC] Elle:.*$"""),
        Regex("""Elle has been eaten by Kuudra!"""),
        Regex("""You do not have enough tokens to upgrade this perk!"""),
        Regex("""The Supply Chest is too heavy to use abilities while carrying it!""")
    )

    val separatorNoise = listOf(
        Regex("""^\[hypixel]""")
    )

    val ringReminders = listOf(
        Regex("""(RING\.\.\. ){2,}""")
    )

    val bazaar = listOf(
        Regex("""^\[Bazaar] Executing instant (sell|buy)\.\.\.""")
    )

    val autopetAny = Regex("""Autopet equipped your .+""")
    val autopet = Regex("""^Autopet equipped your \[Lvl (\d+)] (.+)! VIEW RULE(?: \(x(\d+)\))?$""")

    val pickaxeCooldown = Regex("""^Your Pickaxe ability is on cooldown for (.+)s\.""")

    val lootShare = Regex("""^LOOT SHARE! You received (a|\d+x) (.+) Shard from (.+) catching a .+$""")

    val capture = listOf(
        Regex("""^CAPTURE! You found the (.+), and as a reward it gave you (a|\d+x) .+ Shard!$"""),
        Regex("""^CAPTURE! You caught a (.+) and gained (a|\d+x) .+ Shard!$""")
    )

    val hive = Regex("""^HIVE! You found (.+?)(?: x(\d+))? and (.+?)(?: x(\d+))?!$""")

    val hoppityFind = Regex("""^HOPPITY'S HUNT You found (.+) \((\w+)\)!$""")
    val hoppityDuplicate = Regex("""^DUPLICATE RABBIT! \+([\d,]+) Chocolate$""")

    val stash = Regex("""^You have (\d+) (materials?|items?) stashed away!$""")
    val stashNoise = listOf(
        Regex("""This totals \d+ types of materials stashed!"""),
        Regex(""">>> CLICK HERE to pick them up! <<<""")
    )
}
