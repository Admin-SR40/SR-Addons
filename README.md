<h1 align="center">SR-Addons</h1>

<p align="center">Unified client-side Fabric mod for Hypixel SkyBlock — combines PartyCommands, StarredMobHighlighter, CarryModule, visual tweaks, and in-game alerts into a single addon.</p>

<p align="center">
  <a href="https://minecraft.net"><img src="https://img.shields.io/badge/Minecraft-26.3-green" alt="Minecraft"></a>
  <a href="#"><img src="https://img.shields.io/badge/Java-25-red" alt="Java"></a>
  <a href="https://kotlinlang.org"><img src="https://img.shields.io/badge/Kotlin-2.5.0-purple" alt="Kotlin"></a>
  <a href="https://gradle.org"><img src="https://img.shields.io/badge/Gradle-9.9.4-02303A" alt="Gradle"></a>
  <a href="https://fabricmc.net"><img src="https://img.shields.io/badge/Loom-1.20.2-ECD2A0" alt="Fabric Loom"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-blue" alt="License"></a>
  <a href="https://github.com/Admin-SR40/SR-Addons/releases/latest"><img src="https://img.shields.io/badge/Version-1.8.2-orange" alt="Version"></a>
</p>

---

## Installation

1. Install **Java 25** (LTS).
2. Install [Fabric Loader](https://fabricmc.net/) >= 0.20.1 for Minecraft 26.3
3. Install [Fabric API](https://modrinth.com/mod/fabric-api) >= 0.170.0 for 26.3
4. Install [Fabric Language Kotlin](https://modrinth.com/mod/fabric-language-kotlin) >= 1.14.4
5. Install [YACL](https://modrinth.com/mod/yacl) >= 3.9.12
6. (Optional) Install [ModMenu](https://modrinth.com/mod/modmenu) 20.0.5 to open config directly from the Mods screen
7. Download `SR-Addons-1.8.2.jar` and place it in `.minecraft/mods/`

---

## Features

<details>
<summary>Modules</summary>

### Keybind profiles
- Open **Options → Controls → Key Binds**. Use the arrows to switch immediately or select the profile name to preview changes. **Manage** lets you name, copy, rename and delete profiles.
- For example, bind Toggle Perspective to R and rename the current profile to Dungeon. Use **Save as** to create Mining, then bind Toggle Perspective to F5 there. Switch back to Dungeon to use R again.
- Changes in vanilla controls are saved when switching or leaving the screen. The first snapshot is kept in `config/sraddons-keybinds.json`. **Restore original** applies it to the current profile. Vanilla **Reset Keys** restores the current profile to Minecraft defaults. Both preserve shared keys.
- **Shared keys** lets you search for actions and keep selected bindings across profiles. The three profile shortcuts are always shared and initially unbound. Profiles cover standard Minecraft key mappings, including keyboard and mouse buttons registered by mods. Mod-specific shortcut systems may manage their own settings.

### SkyBlocker recipe book
- Hover an item in your inventory and press **U** to open its recipes and uses. Items with no recipe appear as a single result. Rebind Quick Search in **Options → Controls → Key Binds**. It stays inactive while typing or choosing a sack amount.
- Click **←** or press **Mouse 4** over the book to go back one page at a time. Reopening the book in the same world restores the last page and back history if the search, filter and repository still match.
- Middle-click a result or ingredient to add or remove it from your favorites. Click the star on a recipe to save its output. On a search page the star opens your favorites. Click it again to return.
- Right-click a sack item in the search results to choose an amount, starting at 1. Right-click an ingredient to see how much you need for the selected number of crafts. Matching slots are added together before subtracting inventory and hotbar items. The craft count carries over to other ingredients on that page. Choose **Missing**, **Full amount** or **64**, or edit the amount directly. Right-clicking the output still opens SkyBlocker's recipe lookup.
- Both number fields accept expressions such as `64*8`, `1.5k` and `(32+8)*4`. The result must be a positive whole number. **Tab** moves between fields. **Enter** in the craft count field moves to the amount. **Take** or **Enter** in the amount field sends one `/gfs` command. **Esc** or a click outside cancels.
- The item tooltip shows available actions and the current SkyBlocker market lookup binding. Configure these features independently under **General → SkyBlocker Recipe Book**. Missing dependencies leave your preferences intact. SkyOcean is optional.

### Quick Swap
- Open your inventory and click **Swap: OFF** in the bottom-right corner of the screen to enable Quick Swap. It starts disabled. Click **Edit** to manage profiles and group items. Click the profile name to cycle through saved profiles.
- In **Edit**, click **Find group** or the group number. Search by group name, number (such as `#2`), item name or SkyBlock ID. Selecting a result opens the matching page. Use **Rename** to name the current group or clear its name.
- The default group contains Gyrokinetic Wand, Ragnarock and Ice Spray Wand. Keep Gyro on your hotbar, hover over Ragnarock or Ice Spray in your inventory and press **Space** once. Hover over the displaced Gyro and press **Space** again to swap back.
- Hover over a hotbar item to see every eligible inventory item in its group. Move the pointer to the one you want before pressing **Space**. Hovering over the hotbar only previews the choices.
- Keep one item per group on the hotbar. If there are several, the tooltip explains the conflict and Quick Swap leaves everything in place. With **Cooldown Tracker** enabled, orange outlines mark items still cooling down. They can still be swapped.
- In **Edit**, enter a new name and click **Copy** to switch to an independent copy of all the current groups. **Create** starts a blank profile.
- Swap profiles are independent of keybind profiles and saved in `config/sraddons/quick-swap.json`. Review [Hypixel’s mod rules](https://support.hypixel.net/hc/en-us/articles/6472550754962-Hypixel-Allowed-Modifications) before using this feature online.

### StarredMobHighlighter
- Highlight mobs marked with `✯` and Shadow Assassins even when their star is missing
- Configurable color (RGBA), render mode, line width, max distance

### PartyCommands
- Type commands directly in chat. Commands and Tab completion accept mixed case (`!F7`, `!PiNg`), preserving player names and message text.
- Open **PartyCommands → Party command switches → Manage** to search 45 switches by command, alias or description. Filter by group or enabled status. Batch actions cover every page of the filtered results. Click **Save** to apply the changes.
- Ping, TPS, FPS, time, location, coords, holding, status info
- Full party management (warp, allinvite, transfer, promote, demote, kick, kickoffline, kickall, disband, invite, leave)
- Dungeon & Kuudra queue (`!f1`–`!f7`, `!m1`–`!m7`, `!t1`–`!t5`) with optional countdown
- Fun commands (coinflip, 8ball, dice, boop, random)
- Countdown timer with sound, note message, auto `!mod` reply
- Configurable response routing (party chat / local), separator line removal
- Configurable **Send Interval** — commands and their party-chat replies are queued so they never
  reach Hypixel in the same tick (which used to make one of them silently fail)
- Party-chat replies are sent as clean text: `§`/`&` color codes and hex codes are stripped
- Auto party list updater with member online/offline tracking

### CarryModule
- Full carry order management via `/cm` commands
- Carry types with configurable unit & bulk pricing
- Client tracking with completed / remaining counts
- **Client Highlight** — green bounding box around client players
- **Boss Highlight** — track bosses spawned by registered clients, including Wolf T5 (Packmaster Soul). Recognizes both `Spawned by: Alex` and `Alex's SLAYER BOSS`. Skips summons and hides the box when the wolf is invisible or the target is ambiguous.
- **Miniboss Highlight** — orange bounding box for configurable Slayer miniboss names near clients (21 defaults including Follower Soul and Primal Soul, add/remove via commands)
- **Boss Spawn Notification** — subtitle alert when a client's boss spawns (toggleable, custom text)
- Earnings history, refund calculator, undo support
- Auto price calculation (no player name needed when only 1 client)

### Visual Tweaks
- **Hide Armor Bar** — hide vanilla armor bar above the hotbar
- **Hide Hunger Bar** — hide vanilla food/hunger bar above the hotbar
- **Hide Entity Fire** — hide fire animation on burning entities
- **Fullbright** — maximum global brightness, ignoring ambient light
- **Better FOV** — disable Speed/Aiming/Submerged FOV changes, keeping sprint FOV untouched
- **Pin Tooltip** — pin item tooltips on screen for comparison (left-drag to move, right-click to close, scroll to navigate, Ctrl+scroll to resize)

### Text & Tools
- **Replace Texts** — replace text patterns in all rendered text, with Developer's Name highlight
- **Calculator** — `/calc <expression>` or `/sra calc <expression>` with K/M/B suffix support and TAB completion

### Cooldown tracker
Enable **General → Cooldown Tracker** to show estimated seconds remaining and an optional fading overlay on your item icons. It tracks Ragnarock Axe, Ice Spray Wand, Gyrokinetic Wand (left click at the top left, right click at the bottom right), Weirder Tuba, SOS Flare, Bonzo’s Mask and Spirit Mask. A mask keeps counting down when moved between your helmet slot, hotbar and inventory. An equipped mask can also appear beside the hotbar while cooling down.

**Show Buff Duration** is on by default under **Cooldown Tracker**. After a successful Ragnarock Axe or Weirder Tuba cast, the icon shows remaining buff time in green at the top left and cooldown in white at the bottom right. The Ragnarock buff timer shows tenths of a second below 3 seconds. Howl’s 30-second buff timer stays visible after the cooldown ends and restarts on each successful cast. SOS Flare only shows its cooldown.

Enable **Show revive cooldowns by the hotbar** to keep Bonzo, Spirit and Phoenix timers visible after removing a mask or switching pets. A timer disappears when it expires. If the client has not seen the icon yet, a short label takes its place. This setting is off by default. When it is off, the equipped mask option still works independently.

Phoenix's Rekindle starts a 60-second timer on a confirmed revive. The SkyBlock Menu Pets shortcut and the Stats & Equipment pet slot keep showing it after you switch pets. In the Pets list, only Phoenix entries show this timer. Local estimates use ability signals, item lore and recognized Mage bonuses. Changing worlds clears the timers.

### Text replacements
Open **General → Text → Text replacements** or run `/sra replaceTexts edit`. Enter the original and replacement text, then choose a plain color or one of five gradients. Preview the result before applying. A blank replacement hides the matched text. Original text is case-sensitive and longer matches take priority. The list saves separately from the main switch.

### Chat alert rules
Open **Alerts → Chat Keywords Alert → Manage rules** or run `/sra alert`. Search by keyword or subtitle, then edit, duplicate, toggle or reorder individual rules.

- Choose **Contains**, **Starts with**, **Ends with** or **Exact**. Matching ignores case. Use `&` color codes in the subtitle and **Test alert** to preview it.
- **Cooldown (ticks)** controls how soon the rule can trigger again. **Duration (ticks)** sets how long the subtitle stays on screen. Both use client ticks. The defaults are 100 ticks for cooldown and 20 ticks for duration. **Test alert** uses the selected duration. Legacy cooldowns in saved rules and clipboard exports convert from seconds at 20 ticks per second.
- Move more specific rules above broader ones. Each message triggers the first enabled rule that matches and is off cooldown. Rules with the same keyword have independent cooldowns and sounds.
- **Apply** updates the draft. **Save** on the list activates the rules. Save any changes to the master alert and sound switches separately in YACL.
- Export copies only the rule list and its custom sounds to the clipboard. Import appends rules to the draft after confirmation.

### Alert sounds
Use **Alert Sounds** to configure Ragnarock casts and cancellations, Ping and TPS. Choose chat sounds in each rule’s editor. Enable **Custom alert sounds** for both built-in alerts and chat rules. Turning it off restores the default chime and subtitles while keeping your choices. Each alert’s own sound switch still applies.

### Alerts & Notifications
- **Ragnarock Notifier** — show Strength gained on a successful cast, with optional cast and cancellation subtitles. Supports the new wolf howls, the legacy sound and the action bar countdown.
- **Ping Alert** — subtitle warning when ping stays above threshold, even with the F3 network chart closed
- **TPS Alert** — subtitle warning when TPS drops below threshold
- **Chat Keywords Alert** — show a subtitle or play a sound when a chat message matches a rule

All modules support **i18n** (English / 简体中文).

</details>

---

## Commands

<details>
<summary>/sra — ModManagement</summary>

| Command | Description |
|---------|-------------|
| `/sra` | Show help |
| `/sra reload` | Reload configuration |
| `/sra config` / `/sra gui` | Open config GUI |
| `/sra keybind` | Manage keybind profiles |
| `/sra keybind save <name>` | Copy current bindings into a new profile and activate it |
| `/sra keybind switch <name>` | Switch to a saved profile (Tab to complete) |
| `/sra keybind list` | Show profiles and the active selection |
| `/sra keybind next` / `previous` | Cycle through profiles |
| `/sra version` | Show version info |
| `/sra update` | Check for updates |
| `/sra calc <expr>` | Evaluate a math expression (alias: `/calc`) |
| `/sra replaceTexts edit` | Open the text replacement editor |
| `/sra replaceTexts add "<word>" "<replacement>"` | Add a text replacement |
| `/sra replaceTexts remove "<word>"` | Remove a text replacement |
| `/sra replaceTexts list` | List custom replacements |
| `/sra alert` | Open the chat alert rule editor |
| `/sra alert add "<keyword>" "<subtitle>" [cooldownTicks] [durationTicks]` | Add a Contains rule. Both arguments use ticks. Use 0 for no cooldown and at least 1 for duration. |
| `/sra alert remove "<keyword>"` | Remove every rule with that keyword, ignoring case |
| `/sra alert list` | List chat alert rules in priority order |
| `/sra alert clear` | Remove all chat keyword alerts |

</details>

<details>
<summary>/cm — CarryModule</summary>

**Setup**

| Command | Description |
|---------|-------------|
| `/cm add-type <type>` | Add a carry type |
| `/cm add-client <player> <type> <n>` | Add a client with carry count |
| `/cm set-price <type> <price>` | Set unit price (e.g. `1.8M`, `500K`) |
| `/cm set-bulk-price <type> <price> <n>` | Set bulk price for `n+` carries |

**Management**

| Command | Description |
|---------|-------------|
| `/cm add-amount <player> <n>` | Increase carry count |
| `/cm set-amount <player> <n> [true\|false]` | Set carry count & bulk toggle |
| `/cm remove-amount <player> <n>` | Decrease carry count |
| `/cm remove-client <player>` | Remove a client |
| `/cm remove-type <type>` | Remove a carry type |

**Info**

| Command | Description |
|---------|-------------|
| `/cm calc-price [player]` | Calculate total price (auto if 1 client) |
| `/cm list-client` | Show all clients |
| `/cm list-type` | Show all carry types |
| `/cm status` | Show total earnings |

**Complete**

| Command | Description |
|---------|-------------|
| `/cm done [player] [n]` | Record completed carries (defaults to 1) |
| `/cm refund <player>` | Calculate refund |
| `/cm undo` | Undo last change |

**Utility**

| Command | Description |
|---------|-------------|
| `/cm clear-client` | Remove all clients |
| `/cm clear-history` | Reset earnings history |
| `/cm add-miniboss "<name>"` | Add a miniboss name for highlighting |
| `/cm remove-miniboss "<name>"` | Remove a miniboss name (TAB autocomplete) |

</details>

<details>
<summary>!command — PartyCommands</summary>

**Info**

| Command | Description |
|---------|-------------|
| `!help` | Show available commands |
| `!ping` | Show latency |
| `!tps` | Show server TPS |
| `!fps` | Show FPS |
| `!time` | Show current time |
| `!location` / `!loc` | Show location |
| `!coords` / `!co` | Show coordinates |
| `!holding` / `!hold` | Show held item |
| `!status` | Show party member list |
**Party Management** *(leader only)*

| Command | Description |
|---------|-------------|
| `!warp` / `!w` | Warp members to your hub |
| `!allinvite` / `!allinv` | Enable all invite |
| `!transfer <player>` / `!pt` | Transfer party leader |
| `!promote <player>` | Promote member |
| `!demote <player>` | Demote member |
| `!kick <player> [reason]` / `!k` | Kick a member |
| `!kickoffline` | Kick all offline members |
| `!kickall [players...]` | Kick all except specified |
| `!disband` | Disband the party |
| `!invite <player>` / `!inv` | Invite player to party |
| `!leave` | Leave the party |

**Dungeon Queue**

| Command | Description |
|---------|-------------|
| `!f1`–`!f7` | Queue Catacombs floor |
| `!m1`–`!m7` | Queue Master Mode floor |
| `!t1`–`!t5` | Queue Kuudra tier |

Add a countdown: `!f7 30` — enters in 30 seconds.

**Fun**

| Command | Description |
|---------|-------------|
| `!fun cf` | Coin flip (heads/tails) |
| `!fun 8ball` | Magic 8-ball |
| `!fun dice` | Roll a dice |
| `!fun boop <player>` | Boop a player |
| `!fun random [min] [max]` | Random number |

**Utility**

| Command | Description |
|---------|-------------|
| `!forward` | Toggle party chat forwarding |
| `!reload` | Reload configuration |
| `!cd <time>` | Start countdown (`60`, `5m`, `1h`, `5m30s`, max 12h) |
| `!clear` | Clear current countdown |
| `!note [message]` | Save/send note to party |
</details>

<details>
<summary>Key Bindings</summary>

| Key | Action |
|-----|--------|
| `` ` `` (Grave) | Open chat with `!` prefix |
| Unbound | Open config GUI |
| Unbound | Toggle PartyCommands on/off |
| Unbound | Pin Tooltip |
| Unbound | Manage keybind profiles |
| Unbound | Previous / next keybind profile (two separate shortcuts) |

</details>

---

## Configuration

<details>
<summary>Configurations</summary>

Open YACL with `/sra gui` or ModMenu. Settings are grouped into six tabs.

| Tab | Settings |
|-----|----------|
| **General** | Keybind profiles, Cooldown Tracker, Display (own nametag, separator, update check), Visual Tweaks (armor, hunger, entity fire, fullbright, better FOV), Text (replace texts, dev name highlight), SkyBlocker Recipe Book, Quick Tools (`/calc` command, pin tooltip) |
| **PartyCommands** | Prefix, 45 searchable command switches, response routing, send interval, auto !mod reply, note, countdown sound |
| **StarredMob** | Enabled, highlight color (RGBA), render mode, line width, max distance |
| **Carry** | Master toggle, highlight profiles (client/boss/miniboss colors), boss notification, render settings |
| **Alert Sounds** | Global custom sound switch, built-in alert sounds, preview, volume, pitch, repeat count and interval |
| **Alerts** | Ragnarock Notifier, Ping Alert, TPS Alert, Chat Keywords Alert and its rule editor |

Config file: `.minecraft/config/sraddons.json`

SR-Addons automatically converts legacy pipe-separated chat alerts and their keyword sounds into individual rules. Before writing the new format, it saves a backup named `sraddons.json.before-alert-rules-<UUID>.bak` in the same folder. You can recover malformed entries from this backup.

Old configs from EntityFire, PartyCommands, and StarredMobHighlighter are auto-migrated on first launch.

</details>

---

## Building from Source

```bash
./gradlew clean build
```

The build also runs ktlint and the unit tests, and the Kotlin compiler is configured with
`allWarningsAsErrors`, so a warning fails the build. Use `./gradlew ktlintFormat` to fix style issues.

**Requirements:** JDK 25  
**Output:** `build/libs/SR-Addons-1.8.2.jar`

---

## License

This project is licensed under **MIT License**.
