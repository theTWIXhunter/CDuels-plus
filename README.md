# CDuels+ by theTWIXhunter (based on CDuels by CapyBara_Man69)

> [!NOTE]
> This Plugin is based on [the original CDuels plugin made by CapyBara_Man69]((https://modrinth.com/plugin/cduels)) which was listed as MIT at the time I made my own copy of their plugin (from now on reffered to as 'forked') their plugin and added a bunch of new features (this was on 9 december 2026). I have offered them to take over my features just like I would have created a PR in an open-source plugin and they were not interested. On the 10th of december 2026 he switched his projects to the ARR licence so no new features from his plugin will be added here (unless I add them myself) but I will still continue to maintain this plugin based on the original code from before the 10th of December. DO NOT ASK THEM FOR SUPPORT! CONTACT ME IN MY DISCORD (see modrinth)!

CDuels+ is a configurable PvP duel plugin for Spigot/Paper 1.21+ servers. Players can challenge others, select a kit and arena, fight through a countdown, and return to their previous state when the match ends. CDuels supports fights up to 16 players (you are able to increase that in the config but not all features are tested for duels with more than 16 players!)

## Features

### Duels and matchmaking
- Challenge one or more online players with `/duel <player> [player...]`.
- Accept or deny requests from clickable chat messages or commands.
- Group challenges are free-for-all matches. Select one kit and arena for the whole group.
- After choosing an arena, the host gets a lobby GUI showing each invitee's player head and `Pending`, `Accepted`, or `Denied` status. In a 1v1, the invited player's head is centered in the same GUI.
- A group match starts when all invitees have responded. The host can choose **Start Now** to begin with accepted players only; pending invitees are excluded. An invitee who disconnects is treated as denied.
- Reopen the host's active invitation lobby with `/duels lobby`.
- Arenas without enough configured spawns are not offered for a group of that size. The configured player limit includes the host.
- Requests expire after a configurable timeout.
- Choose a kit and, optionally, an arena before sending a challenge.
- Configurable countdown before matches begin.
- Random, round-robin, or first-ready arena selection.
- Block new duels while all arenas are busy.
- Optional post-duel cooldown.
- Toggle whether you accept duel requests.
- Ignore individual players' duel requests.
- Join and leave an automatic matchmaking queue.
- Offer a rematch after a match.
- Automatically or explicitly leave matches, with configurable end-on-quit behavior.

### Kits
- Create, preview, edit, and remove kits through the in-game GUI.
- Kit selections can include armor and inventory items.
- Dedicated kit-editor layout and preview menus.
- Kit icons are selected from the first non-air item or can be customized through menu configuration.
- View the kit attached to a pending challenge with `/duels viewkit`.
- Paginated kit and arena browsers.

### Arena management
- Create and remove arenas.
- Set sequentially numbered player spawns and two region corners for each arena. Spawns must be configured consecutively, in the same world, and each arena needs at least one spawn per participant.
- The default maximum is 16 duel participants (including the host). Higher values can be configured, but have not been tested.
- Disable arenas for maintenance without removing their configuration.
- Enable or disable region restoration per arena.
- Restore only the arena region after a duel instead of the whole world.
- Let players choose an arena from a GUI, or use configured automatic selection.
- Lock players in place during the countdown.
- Prevent combatants from leaving the arena; choose whether they are teleported to spawn, lose, or receive no special walk-out action.
- Protect active arenas with block, item, teleport, and command controls.
- Optional WorldGuard region requirement for spectators.

### In-match protection
- Block or allowlist duel participant commands.
- Optionally block teleportation, item drops, item pickup, hunger changes, and external damage.
- Choose `block-building: true`, `false`, or `protect-arena`.
- `protect-arena` allows duel participants to place and remove their own blocks while preserving arena blocks.
- Bypass in-match protection with `cduels.bypass.protection`.
- Bypass the duel-requests-disabled state with `cduels.bypass.requests-disabled`.
- Hide scoreboard spam during matches.
- Clear inventories before duels and restore pre-duel locations, inventories, equipment, health, hunger, XP, and game mode after duels.
- End matches on quit or lethal damage, with both behaviors configurable.

### Spectators
- Spectate a running duel by player name.
- Stop spectating with `/duels stopspectate`.
- Automatically kick spectators at match end, optionally.
- Restrict spectators to a configured WorldGuard region.
- Allow or disallow spectators to open kit previews.

### Stats, ELO, history, and leaderboards
- Track battles, wins, losses, damage dealt, damage taken, win rate, and ELO.
- ELO rating starts at 1000 and uses a configurable K-factor.
- Announce ELO changes after matches.
- View player stats and a paginated duel history.
- Text leaderboards support wins, win rate, damage, and ELO.
- PlaceholderAPI leaderboards support top-player names, wins, losses, and win rate.
- Store player and match data in `duel-data.yml`, or use MySQL.
- In free-for-all matches, the winner receives a win and each defeated participant receives a loss; match history records each winner/loser pairing.

### Customization and integrations
- Reload configuration, messages, menus, arenas, and kits without restarting.
- Customize kit, arena, settings, overview, and editor menus in `menu.yml`.
- Customize messages and legacy or MiniMessage formatting in `messages.yml`.
- Configure countdown title/subtitle text, sounds, fireworks, and player-state restoration.
- Run console command hooks at duel start and duel end.
- Automatic Modrinth update checks.
- Update checks use the [CDuels-plus Modrinth project](https://modrinth.com/plugin/cduels-plus).
- Plugin data is stored in `/plugins/CDuels-plus/`. On startup, files from the legacy `/plugins/CDuels/` folder are moved over when the new folder does not already contain them; conflicting legacy files are preserved. The old folder is removed only if it is empty and the new `config.yml` exists.
- PlaceholderAPI expansion with duel, arena, queue, kit, opponent, health, and stats placeholders.
- Optional WorldGuard integration.
- Bukkit events: `DuelStartEvent` and `DuelEndEvent` for external plugin integrations.

## Commands

| Command | Description | Permission |
| --- | --- | --- |
| `/duel <player> [player...]` | Open kit/arena selection and invite one or more players. Alias: `/cd <player> [player...]` | `cduels.command.duel` |
| `/duelaccept` | Accept an active duel request. | `cduels.command.duelaccept` |
| `/dueldeny` | Deny an active duel request. | `cduels.command.dueldeny` |
| `/duels` or `/duels help` | Show plugin help. | `cduels.command.duels` |
| `/duels list [page]` | List active duels. | `cduels.command.duels` |
| `/duels lobby` | Reopen your active duel invitation lobby. | `cduels.command.duels` |
| `/duels stats [player]` | Show duel stats for yourself or another player. | `cduels.command.duels` |
| `/duels history <player> [page]` | Show a player's match history. | `cduels.command.duels.history` |
| `/duels top <wins\|winrate\|damage\|elo> [page]` | Show a text leaderboard. | `cduels.command.duels` |
| `/duels leaderboard <wins\|winrate\|damage\|elo> [page]` | Alias for `/duels top`. | `cduels.command.duels` |
| `/duels cancel <player>` | Cancel an outgoing duel request. | `cduels.command.duels` |
| `/duels accept` | Accept a request; alias of `/duelaccept`. | `cduels.command.duelaccept` |
| `/duels deny` | Deny a request; alias of `/dueldeny`. | `cduels.command.dueldeny` |
| `/duels spectate <player>` | Spectate the player's active duel. | `cduels.command.duel.spectate` |
| `/duels stopspectate` | Stop spectating. | `cduels.command.duel.stopspectate` |
| `/duels leave` | Leave or forfeit the current duel. | `cduels.command.duel.leave` |
| `/duels viewkit` | Preview the kit in the active or pending duel. | `cduels.command.duel.viewkit` |
| `/duels queue` | Join the automatic duel queue. | `cduels.command.duels` |
| `/duels queue leave` | Leave the automatic duel queue. | `cduels.command.duels` |
| `/duels rematch` | Offer or accept a rematch after a match. | `cduels.command.duels` |
| `/duels toggle` | Enable or disable incoming duel requests. | `cduels.command.duels` |
| `/duels ignore <player>` | Toggle ignoring another player's duel requests. | `cduels.command.duels` |
| `/dueladmin create <arena>` | Create an arena at your current location. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin list [page]` | List arenas and their readiness/status. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin edit <arena> playerspawn <number>` | Set a sequential player spawn to your location. Set lower-numbered spawns first. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin edit <arena> corner <1\|2>` | Set a region corner to your location. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin disable <arena>` | Disable an arena for maintenance. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin enable <arena>` | Enable an arena again. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin remove <arena>` | Permanently remove an arena. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin kitcreate <kit>` | Open the GUI to create a kit. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin kitedit <kit>` | Open the GUI to edit a kit. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin kitremove <kit>` | Remove a kit. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin settings` | Open the in-game settings menu. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin reload` | Reload plugin configuration and data. | `cduels.admin.reload` |
| `/dueladmin forceend <player>` | Force-end the duel containing that player. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin testhooks [start\|end] [arena]` | Run command hooks in test mode. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/dueladmin testduel` | Start a test duel without an opponent. | `cduels.admin.dueladmin` or `cduels.command.dueladmin` |
| `/duelsadmin` | Open the in-game settings menu. | `cduels.admin.duelsadmin` or `cduels.command.duelsadmin` |

Leaderboard commands are available only when `duel.leaderboard-command-enabled` is `true`; this setting requires a restart.

The maximum number of duel participants is configurable with `duel.max-players` in `config.yml`, defaulting to 16. Values above 16 have not been tested. Arenas require enough sequentially configured spawns for the requested duel size.

### Multi-player duel setup

1. Configure each arena's participant spawns in order. For example, an arena supporting up to four players must have spawns 1 through 4 set; spawn 5 cannot be set until spawn 4 exists.
2. Run `/duel <player1> <player2> ...` to open kit selection. Names must refer to distinct online players other than yourself.
3. Choose a kit and an arena with enough spawns. After invitations are sent, use the lobby heads to track responses.
4. Wait for every invitee to accept, deny, or disconnect, or use **Start Now** to begin with the host and accepted invitees. At least one invited player must accept.

Set spawns at your current location with `/dueladmin edit <arena> playerspawn <number>`. Existing `spawn1` and `spawn2` arena entries remain supported; saves also write numbered `spawns` entries.

`/dueladmin testduel` opens the normal kit and arena selection menus, then starts a solo test match using `TESTING` as the opponent name in supported command hooks and `%cd_opponent%`. Test duels do not save statistics for `TESTING`.

## Placeholders

Install PlaceholderAPI to use the `%cd_...%` placeholders. The canonical player placeholders are:

| Placeholder | Result |
| --- | --- |
| `%cd_wins%` | Player wins |
| `%cd_losses%` | Player losses |
| `%cd_battles%` | Player battles played |
| `%cd_damage_dealt%` | Total damage dealt |
| `%cd_damage_taken%` | Total damage taken |
| `%cd_winrate%` | Win percentage text |
| `%cd_elo%` | Player ELO rating |
| `%cd_in_duel%` | `true` or `false` |
| `%cd_current_kit%` | Current duel kit, or kit from a pending 1v1/group invitation |
| `%cd_pending_kit%` | Kit from the player's pending 1v1/group invitation |
| `%cd_opponent%` | Opponent name; one other active participant in a group duel, or `TESTING` in a test duel |
| `%cd_opponent_health%` | Opponent health; `0` when no online opponent is available |
| `%cd_health%` | Player health |
| `%cd_queue_size%` | Players in the matchmaking queue |

Global/server placeholders:

| Placeholder | Result |
| --- | --- |
| `%cd_arenas_available%` | Free/ready arenas |
| `%cd_busy_arenas%` | Busy/unavailable arenas |
| `%cd_total_arenas%` | Total configured arenas |
| `%cd_total_duels%` | Active duels |
| `%cd_dueling_users%` | Players currently in duels |
| `%cd_total_kits%` | Total kits |
| `%cd_pending_requests%` | Pending duel requests |
| `%cd_spectators%` | Active spectators |

Top-player placeholders accept a rank in place of `X`:

| Placeholder | Result |
| --- | --- |
| `%cd_top_X_name%` | Name of rank X |
| `%cd_top_X_wins%` | Wins of rank X |
| `%cd_top_X_lost%` | Losses of rank X |
| `%cd_top_X_rate%` | Win percentage of rank X |

The expansion also accepts several aliases, including:
- Arena: `arenas_avalible`, `arenas_unavalible`, `free_arenas`, `busy_arenas`, `total_arenas`
- Active matches: `total_duels`, `current_duels`, `active_fights`, `dueling_users`, `players_dueling`, `users_dueling`
- Stats: `player_wins`, `stats_wins`, `player_losses`, `stats_losses`, `battles_played`, `matches_played`, `stats_damage_dealt`, `stats_damage_taken`, `win_rate`, `stats_winrate`, `rating`, `mmr`, `stats_elo`
- Duel state: `kit_use`, `kit_used`, `oponent`, `oponent_name`, `opponent_name`, `oponent_health`, `your_health`, `self_health`, `is_dueling`, `free_arena`, `available_arena`, `busy_arena`, `unavailable_arena`
- Leaderboard aliases: `won`, `losses`, and `rate`

For top placeholders, an out-of-range rank returns `unknown` for names and `0` for values.

### Command-hook placeholders

Console commands in `duel-start-command` and `duel-end-command` support these placeholders:

| Placeholder | Replaced with |
| --- | --- |
| `%winner%` | Winner name on duel end |
| `%loser%` | Loser name on duel end |
| `%player%` | Fighter name; on start each fighter is substituted in a separate resolved command |
| `%opponent%` | Opponent name; `TESTING` in `/dueladmin testduel` |
| `%kit%` | Kit name |
| `%arena%` | Arena name |
| `%reason%` | Match end reason |

Other configurable placeholders:

- `%seconds%` in `duel.countdown-title`
- `%kit%` in kit menu/view/editor titles
- `%arena%`, `%value%`, `%mode%`, `%world%`, `%status%`, `%spawn1%`, `%spawn2%`, and `%count%` in configurable menu entries

## Build

Requires Java 17 or newer. Build with the included Gradle wrapper:

```sh
./gradlew build
```

The plugin JAR is written to `build/libs/cduels-1.4.0.jar`.

Spigot API and PlaceholderAPI are compile-only dependencies; the server must
provide them at runtime where required.

