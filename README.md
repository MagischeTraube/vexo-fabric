# vexo-fabric

![release](https://img.shields.io/github/v/release/MagischeTraube/vexo-fabric?color=blue&label=Release)
![downloads](https://img.shields.io/github/downloads/MagischeTraube/vexo-fabric/total?color=blue&label=GitHub%20Downloads)
[![modrinth](https://img.shields.io/modrinth/dt/vexo-mod?color=blue&label=Modrinth%20Downloads&logo=modrinth)](https://modrinth.com/mod/vexo-mod)
![license](https://img.shields.io/github/license/MagischeTraube/vexo-fabric?color=blue&label=License)
[![discord](https://img.shields.io/discord/1385629270352859296?color=blue&label=Discord)](https://discord.gg/wfW3aEEpVA)

A Hypixel SkyBlock mod for Minecraft 26.3 built on Fabric, focused on Dungeons, Kuudra, and Quality of Life improvements.

> [!NOTE]
> If you have a GitHub account, **please consider leaving a ⭐ Star** and forking the repo! It helps us get more feedback and deliver better features.

---

## Features

<details>
<summary>Dungeons</summary>

| Feature | Description |
|---|---|
| **Healer P5 Leap Alert** | Displays a HUD message when all players have leaped to P5 in M7 — customizable text |
| **Rag Axe Alert** | Shows a HUD title when it's time to use the Rag Axe |
| **Crystal Pickup Alert** | Displays a HUD title when you pick up an Energy Crystal |
| **Pad Timer** | Calculates when to crush Storm based on your chosen crush order (Green-Yellow or Purple-Yellow) |
| **Storm Pillar Timer** | Displays a HUD title confirming when Storm has been crushed |
| **Particle Hider** | Hides distracting particles during dungeon runs |
| **Party Finder** | Enhances the Party Finder UI with extra player info (secrets, Fairy Perk, etc.) |
| **Positional Messages** | Automatically sends party messages when standing on specific positions in M7 |
| **Auto Dungeon Requeue** | Automatically starts a new run of the current floor after a configurable delay |
| **Dungeon Splits** | HUD with split timers for each phase of your dungeon run |
| **Dungeon Profit Tracker** | Shows the profit of your Dungeon Croesus chests — values the loot and subtracts the cost |

</details>

<details>
<summary>Kuudra</summary>

| Feature | Description |
|---|---|
| **Auto Kuudra Requeue** | Automatically starts a new Kuudra instance after each run, with configurable delay |
| **Solo Detector** | Alerts your party via `/pc` when all other teammates have been eliminated |
| **Chest Tracker** | Tracks your Kuudra chest count toward the 60-chest limit and displays it on a HUD |
| **Profit Tracker** | Shows the profit of your Kuudra Croesus chests — values the loot, subtracts the cost, and highlights the most profitable chest |
| **Kuudra Splits** | HUD with split timers for each phase of your Kuudra run |
| **Backbone Alert** | HUD bar that tracks Bonemerang backbone timing and tells you exactly when to Rend |
| **Eaten Timer** | Displays a countdown when you get eaten by Kuudra |
| **Fire Veil Overlay** | Shows the Fire Veil radius as a ring and marks the wand in the hotbar while active |
| **Kuudra Party Finder Info** | Shows Kuudra stats of players joining your group via Party Finder |
| **Recolor Lava** | Renders lava as water textures (or a custom color) for better visibility in Kuudra |

</details>

<details>
<summary>Mining</summary>

| Feature | Description |
|---|---|
| **Commission Overlay** | HUD with your active commissions and their progress. Needs the Commissions widget in the tab list |
| **Commission Highlight** | Highlights completed commissions in the Commissions menu |
| **Commission Waypoints** | Waypoints to the areas of your Dwarven Mines commissions, to the last Fallen Star (Star Sentries) and the Raffle of the lobby, and to an Emissary once one is completed |
| **Titanium Highlight** | Highlights nearby Titanium (outline, filled or both) while you have a Titanium commission |
| **Mineshaft Guide** | HUD for Glacite Mineshafts: mine or leave, fossil, corpses, scrap chance, mob kills and lantern. Needs a `/vexo miningstats` scan |
| **Mineshaft Mining Profit Tracker** | HUD with your profit from gemstones, scrap, tungsten, umber and corpses, per session and per Mineshaft, plus Coins/h over your active mining time. Needs the items to go into your sacks |
| **Fossil Highlight** | Highlights the fossil blocks in a Mineshaft in a color of your choice |
| **Lantern Alert** | Reminds you to place a lantern in a Mineshaft and warns before it runs out |
| **Loadout Swap Reminder** | Reminds you to swap loadouts after entering or leaving a Mineshaft |
| **Drill Fuel Alert** | Warns you after leaving a Mineshaft if your drill fuel is low |
| **Mining Consumable Timer** | HUD with the time left on your Powder Pie, Filet O' Fortune, Chilled Pristine Potato and Fiesta Flask, with reminders before they run out. |

</details>

<details>
<summary>Chat</summary>

| Feature | Description |
|---|---|
| **Chat Filter** | Per category: show, hide or compact spammy messages (dungeon spam, Loot Share, Hoppity, Autopet, …) with editable compact formats |
| **Custom Filter Rules** | Hide or replace messages with your own rules, edited in their own GUI (`/vexo filter`) |
| **Chat Stacking** | Stacks repeated messages into a single line with an optional counter |
| **Chat Copy** | Right-click a chat message to copy it, with or without timestamp and color codes |
| **Chat Scroll** | Scroll through chat without opening it and keep your scroll position when new messages arrive |
| **Continuous Chat Log** | Keeps your chat history across restarts instead of starting with an empty chat |
| **More Chat History** | Raises the chat history limit from 100 up to 100,000 messages |

</details>

<details>
<summary>Quality of Life</summary>

| Feature | Description |
|---|---|
| **Slayer Helper** | Shows how many Slayer bosses remain and estimates time to the next level |
| **Gummy Polar Bear Timer** | HUD with the time left on your Re-heated Gummy Polar Bear, with a reminder before it runs out. |
| **Hungry Hiker Solver** | Tells you in chat which food the Hungry Hiker wants and how much of it |
| **Reminders** | Reminds you of daily resets (Fetchur, commissions, Heavy Pearls), cooldowns (Puzzler, Ubik's Cube, Hungry Hiker, pests) and expiring buffs (Booster Cookie, God Potion). Add your own with `/vexo reminder` |
| **Auto Rejoin** | Automatically rejoins Hypixel SkyBlock after being kicked |
| **Screenshot Actions** | Adds crop/edit actions to screenshot notifications; supports auto-copy to clipboard |
| **Inventory Presets** | Slot Binding and Loadouts in one module — each with switchable named presets and its own on/off toggle |
| **Custom Recipe GUI** | Replaces Hypixel's `/recipe` command with a custom GUI for browsing recipes. Clicking "Go Back" ("To SkyBlock Menu") in an opened recipe leads back to the GUI with your search and scroll position |
| **Time Changer** | Change the in-game time with presets or a custom slider |

</details>

<details>
<summary>Commands</summary>

| Command | Description |
|---|---|
| `/vexo` | Opens the mod configuration menu |
| `/vexo move` | Opens the screen to move your HUD elements |
| `/vexo miningstats` | Scans your spawning and Mineshaft loadouts for the Mineshaft Guide |
| `/vexo miningprofit reset` | Resets the Mineshaft Mining Profit Tracker session |
| `/vexo mayor` | Updates and shows the current mayor |
| `/vexo gems` | Shows the best way to sell each gemstone (Bazaar or NPC) |
| `/vexo upgrades` | Shows which mining upgrades to buy next, needs a `/vexo miningstats` scan |
| `/recipe [item]` | Opens the custom recipe GUI (when Custom Recipe GUI is enabled) |
| `/tyfr` | Leaves the party after the current Dungeon or Kuudra run ends |
| `/kuudrastats [player]` | Shows Kuudra stats for yourself or the given player |
| `/rewarp <warp>` | Warps to your private island, then to the given warp (useful for resetting warp cooldowns) |
| `/dn` | Warps to the Dungeon Hub |
| `/entrance` | Queues for the Dungeon Entrance |
| `/f1` – `/f7` | Queues for Floor 1–7 |
| `/m1` – `/m7` | Queues for Master Mode Floor 1–7 |
| `/t1` – `/t5` | Queues for Kuudra Tiers 1–5 (e.g. `/t4` = Fiery Kuudra) |

</details>

**More to come!**

> [!NOTE]
> This mod is under active development. Join our [Discord](https://discord.gg/wfW3aEEpVA) to submit feature requests, report bugs, or just hang out.

---

## Installation

1. Install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.3.
2. Download and install the required dependencies (see below).
3. Download the latest release of Vexo from [Modrinth](https://modrinth.com/mod/vexo-mod) or the [Releases page](https://github.com/MagischeTraube/vexo-fabric/releases).
4. Place the `.jar` file in your `.minecraft/mods` folder.
5. Launch Minecraft with the Fabric profile.

---

## Dependencies

These mods are **required** and must be placed in your `mods` folder alongside Vexo:

| Dependency | Link |
|---|---|
| **Fabric API** | [Download from Modrinth](https://modrinth.com/mod/fabric-api) |
| **Fabric Language Kotlin** | [Download from Modrinth](https://modrinth.com/mod/fabric-language-kotlin) |

---

## Configuration

Open the config menu in-game with `/vexo` or via the [ModMenu](https://modrinth.com/mod/modmenu) button. Each feature can be individually toggled and configured - HUD elements can be repositioned by clicking **Move HUD** in their settings.


---

## Authors

- **Traube** - [MagischeTraube](https://github.com/MagischeTraube)
- **Lloyd** - [InfernoLloyd](https://github.com/InfernoLloyd)

---

## License

This project is licensed under the **BSD 3-Clause License** — see the [LICENSE](LICENSE) file for details.
