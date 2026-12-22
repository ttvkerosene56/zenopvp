# ZenoPvP

<p align="center">
  <img src="logo.jpg" alt="ZenoPvP logo" width="320" />
</p>

PvP practice plugin for **Paper 1.21.11** (Java 21). Produces `ZenoPvP.jar`.

## Features

### Arenas
- Operator-built templates that auto-duplicate into fresh instances per match (no reuse of a dirty map)
- Full delete/restore cycle every match — the arena interior is griefable (crystals, TNT, water, lava all allowed), the shell is not
- Per-type shells: **Normal** maps get short spruce/cobble walls with two random ground varieties (sand/sandstone or grass/dirt), **Terrain** maps get a 50x50 grass box with a warped dirt/coarse-dirt rim, solid walls only ~15 blocks tall (so they don't block your view) and an invisible barrier shell rising to a roof 50 blocks up — full mace height without escape routes
- Unbreakable 2-block-thick walls, 3-block barrier roof, bedrock floor — no pearl glitches
- Kits are bound to arena types; a kit with no matching template shows as *Temporarily disabled*
- Schematic arenas (`plugins/ZenoPvP/schematics/*.schem`) are pasted exactly as built — every block is breakable and the map resets after each match
- **Normal** maps (generated and schematic) spawn teams exactly **7 blocks either side of the map center** (along the longer horizontal axis) on the ground surface, instead of the template's placed spawn points; Terrain maps keep their placed spawns

### Kits
- Queue menu with all gamemode icons; click a gamemode to join/leave its queue (multi-queue supported), music disc toggles Normal / Subtiers pages
- Built-in kits: Spear Mace, Sword, Axe, Mace, UHC, NethPot, Pot, SMP, Vanilla, plus subtiers (Speed, Cart LT/HT, DiaSMP, Bow, Creeper, BedPvp, Diamond Crystal, OGV)
- Operators create kits in-game (`/zpvp createkit`) and edit loadouts with an in-game kit editor
- Per-player loadout layouts with Reset-to-Default; every kit has its own first-to round count

### Duels & Queue
- `/duel <ign>` opens the gamemode picker — right-click a kit to type a custom first-to count (up to 100) in an anvil
- Duel requests arrive in chat with clickable green **Accept** / red **Deny** buttons
- Ranked queue (golden sword lobby item) with per-kit ELO (default 1000, K=32, floor 100)
- Ranked match range starts at ±150 ELO and widens the longer you wait (+25 every 30s, max ±600; both players' ranges must cover the gap)
- Action bar shows queue wait time and your current match range; /leave requires a second confirmation within 15s while in ranked
- New players play **5 placement matches** per gamemode (double K-factor) before their ELO is official; progress shows in the queue menu
- After every 1v1 match, a clickable **[Rematch]** button re-queues you for the same gamemode (ranked stays ranked)
- Kill feed in chat plus Double/Triple/Multi-kill titles during matches

### Parties
- Goat horn creates a party, transforms into a lectern manager
- Split (blue/red teams with draggable heads) or FFA (toggleable heads) modes, then a kit picker starts the match

### VIP
- Granted via `/zenopvp vip <player>` (console-friendly for store integration)
- Custom armor trims (Amethyst Silence, Iron Flow) and shield designs (Kerosene's Golden Dusk) inside the kit editor
- Force-equipped unbreakable elytra and a self-renewing wind charge in the lobby
- Light-blue chat name (ops get purple + bold)

### Misc
- `/stats` and `/stats <ign>` GUI with kills, deaths, wins, losses, per-kit ELO, head-to-head record vs that player and recent match history
- `/friend <add|remove|list>` — persistent friends list with online/queueing status and one-click party invites; friends get pinged when you queue
- `/tournament bracket` — visual tournament bracket GUI with live match status and winners (winners auto-advance each round)
- `/elo` for your ratings, `/elo <player>`, `/elo top <gamemode>` for the leaderboard
- Protected lobby region (`/zenopvp lobbypos1/2`) with snapshot & chunked restore (`/zenopvp lobbybackup`, `/zenopvp lobbyrestore`)
- Automatic server tuning: daylight/weather frozen, mob spawning off, attribute swapping re-enabled, admin command broadcasts hidden
- TNT and creeper eggs ignite instantly inside active arenas

## Building from source

### Requirements
- **Java 21+** (JDK, not just the runtime) — check with `java -version`
- **Maven 3.9+** — check with `mvn -version`
- **Git**

### Pull and build

```bash
git clone https://github.com/ttvkerosene56/zenopvp.git
cd zenopvp
mvn package
```

The finished plugin appears at `target/ZenoPvP.jar`. No extra configuration is needed — Maven pulls the Paper API and dependencies automatically on the first build.

### Install

1. Drop `ZenoPvP.jar` into your server's `plugins/` folder (Paper 1.21.11)
2. Restart the server — the plugin auto-applies recommended gamerules and creates its data files

### First-time setup (in game, as operator)

1. **Set the lobby spawn:** stand where players should arrive and run `/zenopvp setlobby`
2. **Protect the spawn region:** stand at two opposite corners of the lobby and run `/zenopvp lobbypos1` then `/zenopvp lobbypos2`
3. **Back up the lobby** so you can undo grief later: `/zenopvp lobbybackup`
4. **Nothing to do for arenas:** built-in schematic maps (`pvparena` — **Normal**, `crystalarena` — **Terrain**) load automatically at every server start, complete with their shells and auto-placed spawns on opposite sides. Matches duplicate a fresh copy per game. To add your own, drop any Sponge `.schem` into `plugins/ZenoPvP/schematics/`, list its type in `schematics.yml`, and restart. You can also build a template by hand: mark corners with `/zenopvp pos1` / `/zenopvp pos2`, spawns with `/zenopvp spawn a` / `/zenopvp spawn b`, and run `/zenopvp createtemplate <name> <normal|terrain>`
5. **Create kits:** `/zenopvp createkit <name> <normal|subtiers|customs> [icon material]` — the category decides which queue page the kit shows on (**Normal**, **SubTiers**, or **Kero's Customs**). Change the map it uses with `/zenopvp kitarena <kit> <normal|terrain>` and re-set its icon by holding an item and running `/zenopvp kiticon <kit>`. Then use the in-game kit editor item in the lobby to fill its loadout
6. **Optional — VIPs:** `/zenopvp vip <player>` to grant cosmetics

Players get the queue, kit editor and party items automatically when they join the lobby.

## Commands

| Command | Description |
|---|---|
| `/stats [ign]` | View your or another player's stats |
| `/elo [me\|top <gamemode>\|<player>]` | ELO ratings and the ranked leaderboard |
| `/leave`, `/resign` | Leave a queue / forfeit a match |
| `/party` | Party management |
| `/duel <ign>` | Challenge a player |
| `/duelaccept`, `/dueldeny` | Respond to a duel request |
| `/zenopvp` (alias `/zpvp`) | Admin: `setlobby`, `lobbypos1/2`, `lobbybackup`, `lobbyrestore`, `pos1/pos2`, `spawn`, `createtemplate`, `createkit`, `kitarena`, `kiticon`, `kits`, `templates`, `instances`, `vip`, `unvip` |

## Configuration

`plugins/ZenoPvP/config.yml` is created on first run and lets you tune duel request expiry, the max first-to count, match time limit, ELO values (default rating, K-factor, floor) and how many recent matches `/stats` keeps.
