# Changelog

## 2.6.5
### Fixed
- **Money rule**: when a `$:XXX` entry was in the whitelist, a block matching another whitelist entry (rarity, name, variant...) could lose its ping if it also reached the money threshold
  (it followed the *Money whitelist ($:XXX)* setting, e.g. No ping / No message). Now any whitelist entry other than money takes priority: the block is sent as a normal message with ping,
  whatever the money settings are. The Discord "Reason" field also shows that entry instead of the `$:` one. (Rainbow Storm mode still applies on top, as before.)

## 2.6.4
### Changed
- **Gate notification** moved from the Blocks menu to the Notifs menu, right above *Gold plate alert*.
- **Gold plate alert** is now a single **On / No ping / Off** option (default Off). The separate *Ping on plate alert* option is removed:
  On = Discord message with ping, No ping = without ping. If you had enabled the alert before, set it again once (the old on/off value is not kept).

## 2.6.3
### Added
- **Gate notification** (Blocks menu): new **On / No ping / Off** option (default Off) that sends a Discord message when "Your gate has opened" is announced in the chat.
  Like the Rainbow Storm / Godly / Secret notifications, it has nothing to do with the whitelist.
### Fixed
- **Fake announcements**: on this server, player chat also arrives as a server message ("VIP PULSE DEATH | Secret Block Spawned!"), so players typing "Secret Block Spawned!",
  "Godly Block Spawned!", "Your gate has opened" or the Lightning Storm text triggered a notification (and the storm mode). An announcement is now only accepted when nothing
  comes before it (no name, rank or separator such as `|`, `:`, `>`, `»`).
### Removed
- BlockScan no longer writes any message in the Minecraft chat (player goal toggles, "no goal hologram found", gold plate alert...). Those messages now go to the log only;
  the gold plate alert is Discord only.

## 2.6.2
### Added
- **Rainbow Storm / Godly / Secret notifications** (Blocks menu): three separate options, each **On / No ping / Off** (default Off). They send a Discord message when a
  Rainbow Storm starts, or when "Godly Block Spawned!" / "Secret Block Spawned!" is announced in the chat. They have nothing to do with the whitelist, and only server messages
  count (never player messages).
### Changed
- The 2.6.0 chat announcement options (*Chat announcements*, *Chat rarities*, *Chat pattern*, *Chat: include player messages*) are removed and replaced by the three notifications above.
- **Stats: edit numbers** now edits the **totals** (one field per rarity / variant / probability) instead of day by day. Raising a total adds the difference to today;
  lowering it removes the difference starting from the most recent day. 0 or an empty field removes it. Only digits are applied (no input filter in this Minecraft version).

## 2.6.1
### Changed
- Chat announcements: the default "Chat rarities" list is now `Godly` and `Secret` (the server announces "<Rarity> Block Spawned!"). Existing configs keep their list: add `Secret` in the Blocks menu or delete the `chatRarities` line from `blockscan-client.toml`.
- Stats editor: no input filter anymore (not available in this Minecraft version); only digits are applied, an empty field counts as 0.

## 2.6.0
### Added
- **Chat announcements** (Godly and other rarities): new options in the Blocks menu (*Chat announcements*, *Chat rarities*, *Chat pattern*,
  *Chat: include player messages*). When ON, a chat message that contains one of the listed rarities is sent to Discord **only if an
  enabled whitelist entry matches it** (`rarity:Godly`, a block name, `Golden:*`...). Only server messages are read by default, so a player cannot fake an
  announcement. Optional regex with named groups (`name`, `variant`, `rarity`, `income`, `price`) to read the block name. Chat announcements are not counted in the stats.
- **Stats: edit numbers** (main menu): change the numbers by hand, day by day (blocks by rarity, by variant, probabilities) instead of resetting everything.
  0 or an empty field removes the entry. RESET is still there for a full wipe.
- **Gold pressure plate alert** (Notifs menu, default OFF): a Discord message (optional ping) and a chat message when you are no longer standing on the plate
  (after you have stood on it once, ~2 seconds away from it, one alert per departure). The plate block id is configurable.
### Fixed
- **Stats**: blocks refused because of their support block (support list / support blacklist) were counted in the rarity probabilities. They are not counted anymore:
  stats only contain the blocks you want. (Blacklisted blocks still count in the probabilities, as before.) Old data can be corrected with *Stats: edit numbers*.
- **Webhook language**: every Discord message is now fully in English (embed fields, reasons, recaps, diagnostics).
- **Spawner icon**: the Spawner now uses the wiki's "Monster Spawner" icon. Still overridable with *Image name overrides*.
### Changed
- The French translation was removed: the mod is fully in English (menus, chat messages, Discord, config file comments, logs).

## 2.5.1
### Added
- Rainbow storm support: the "Lightning Storm" event is detected from the chat (start and end messages). New option in the Blocks menu, "Rainbow storm" (Basic / No ping / No message, default Basic), to quiet or silence block messages while the storm lasts. Block embeds show a storm mark, and the recap shows when a storm is active.

## 2.5.0
### Added
- **Money rule** for block messages, active when the whitelist has a `$:XXX` entry. Two three-state buttons in the Discord menu:
  *Blocks without money* (default: **No ping**, yellow embed) and *Money whitelist ($:XXX)* (default: **Basic**).
  Choices: Basic (normal message) / No ping / No message. The recap counts blocks sent without a message.
### Changed
- **Code clean-up**: the sending rules (blacklist / whitelist, support blocks, money rule) moved from `Scanner` into a new
  `Filters` class with no Minecraft dependency (and tested on its own); dead code and unused helpers removed;
  outdated comments and documentation updated.
