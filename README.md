# CDuels for by theTWIXhunter (original by CapyBara_Man69)


This Gradle project contains Java sources reconstructed from the CDuels
1.2.0-beta plugin JAR. Decompiled output is not the original source and may
differ in names, comments, or behavior.

## Build

Requires Java 17 or newer. Build with the included Gradle wrapper:

```sh
./gradlew build
```

The plugin JAR is written to `build/libs/cduels-1.2.0-beta.jar`.

Spigot API and PlaceholderAPI are compile-only dependencies; the server must
provide them at runtime where required.

## Arena regions and building protection

Set each arena's cuboid corners in-game with
`/dueladmin edit <arena> corner 1` and `/dueladmin edit <arena> corner 2`.
In `/duelsadmin`, open **Arenas and Kits** and click an arena to toggle
restoration for that arena. Arenas without both corners keep restoration off.

During a duel, with `protection.block-building: true`, players can place or
break blocks only inside the arena region, and cannot change blocks that were
already there when the match began. Either duelist can break blocks placed
during that match. If corners are not configured, building and breaking remain
blocked during the duel because the original arena cannot be identified.

When region restoration is enabled, the original region is snapshotted before
the duel and its block data and container inventories are restored after the
match, on plugin shutdown, or during startup recovery if the server stopped
unexpectedly. With restoration disabled, newly placed blocks remain after the
match. Setting `protection.block-building: false` disables these restrictions.

## PlaceholderAPI leaderboards

The top-by-wins leaderboard supports both `%cd_top_<rank>_<field>%` and
`%cduels_top_<rank>_<field>%`. Fields are `name`, `wins`, `won`, `lost`,
`losses`, and `rate`; for example:

```text
1. %cduels_top_1_name% - %cd_top_1_wins% won, %cd_top_1_lost% lost (%cd_top_1_rate%%)
```

The `rate` field is rounded to a whole-number percentage. Ranks without a
player return an empty name and zero for numeric fields.
