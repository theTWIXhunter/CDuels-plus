# CDuels+ by theTWIXhunter (Fork of [CDuels by CapyBara_Man69](https://modrinth.com/plugin/cduels))

## New Features:
### Arena management
- The ability to select a certain area as the arena using the 2 corner positions (`/dueladmin edit <arenaname> corner <1|2>`).
- Resetting the arena after each duel. (enable/disable for each arena in the UI)
- Allow players to place blocks in the arena and break these blocks again without allowing them to destroy the arena (originally meant for cobwebs), (configurable in config.yml).
- Keep players locked in position until the duel starts.
- Add the ability for players to select what arena they want just like choosing a kit (configuable in config.yml).
- Prevent players from leaving the selected arena during combat (configurable in config.yml).
- The ability to remove areas from the selection without having to remove them completely (`/dueladmin disable|enable`).

### Added extra leaderboard placeholders
X has to be replaced by an integer from 1 to 5, The options are by default based on total amount of wins, this is configurable for ELO (WIP), total amount of games and % won.
- `%cd_top_X_name%`: Gets replaced by the username of the top X player.
- `%cd_top_X_wins%`: Gets replaced by the amount of games won the top X player has.
- `%cd_top_X_lost%`: Gets replaced by the amount of games lost by the top X player.
- `%cd_top_X_rate%`: Gets replaced by the percentage of games the top X player has won.

## Build

Requires Java 17 or newer. Build with the included Gradle wrapper:

```sh
./gradlew build
```

The plugin JAR is written to `build/libs/cduels-1.2.0-beta.jar`.

Spigot API and PlaceholderAPI are compile-only dependencies; the server must
provide them at runtime where required.

