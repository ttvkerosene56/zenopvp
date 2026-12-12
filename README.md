# ZenoPvP

PvP practice plugin for **Paper 1.21.11** (Java 21). Build with `mvn package` — produces `ZenoPvP.jar`.

## Features

### Arenas
- Operator-built templates that auto-duplicate into fresh instances per match (no reuse of a dirty map)
- Full delete/restore cycle every match — the arena interior is griefable (crystals, TNT, water, lava all allowed), the shell is not
- Per-type shells: **Normal** maps get short spruce/cobble walls with two random ground varieties (sand/sandstone or grass/dirt), **Terrain** maps get a ~25-block grass box with a warped dirt/coarse-dirt rim
- Unbreakable 2-block-thick walls, 3-block barrier roof, bedrock floor — no pearl glitches
- Kits are bound to arena types; a kit with no matching template shows as *Temporarily disabled*

### Kits
- Queue menu with all gamemode icons; click a gamemode to join/leave its queue (multi-queue supported), music disc toggles Normal / Subtiers pages
- Built-in kits: Spear Mace, Sword, Axe, Mace, UHC, NethPot, Pot, SMP, Vanilla, plus subtiers (Speed, Cart LT/HT, DiaSMP, Bow, Creeper, BedPvp, Diamond Crystal, OGV)
- Operators create kits in-game (`/zpvp createkit`) and edit loadouts with an in-game kit editor
- Per-player loadout layouts with Reset-to-Default; every kit has its own first-to round count

### Duels & Queue
- `/duel <ign>` opens the gamemode picker — right-click a kit to type a custom first-to count (up to 100) in an anvil
- Duel requests arrive in chat with clickable green **Accept** / red **Deny** buttons
- Ranked queue (golden sword lobby item) with per-kit ELO (default 1000, K=32, floor 100)

### Parties
- Goat horn creates a party, transforms into a lectern manager
- Split (blue/red teams with draggable heads) or FFA (toggleable heads) modes, then a kit picker starts the match

### VIP
- Granted via `/zpvp vip <player>` (console-friendly for store integration)
- Custom armor trims (Amethyst Silence, Iron Flow) and shield designs (Kerosene's Golden Dusk) inside the kit editor
- Force-equipped unbreakable elytra and a self-renewing wind charge in the lobby
- Light-blue chat name (ops get purple + bold)

### Misc
- `/stats` and `/stats <ign>` GUI with kills, deaths, wins, losses and per-kit ELO
- Protected lobby region (`/zpvp lobbypos1/2`) with snapshot & chunked restore (`/zpvp lobbybackup`, `/zpvp lobbyrestore`)
- Automatic server tuning: daylight/weather frozen, mob spawning off, attribute swapping re-enabled, admin command broadcasts hidden

## Commands

| Command | Description |
|---|---|
| `/stats [ign]` | View your or another player's stats |
| `/leave`, `/resign` | Leave a queue / forfeit a match |
| `/party` | Party management |
| `/duel <ign>` | Challenge a player |
| `/zpvp` | Admin: `setlobby`, `lobbypos1/2`, `lobbybackup`, `lobbyrestore`, `pos1/pos2`, `spawn`, `createtemplate`, `createkit`, `kits`, `templates`, `instances`, `vip`, `unvip` |
