# TacticsSim

A zero-dependency Java 21 LTS Turn-Based Tactical Grid Combat Engine and Swing desktop application.

## Features

- **Tactical Grid & Terrain (`6x6` up to `64x64`)**: `VOID`, `WALL`, `FLOOR`, `COVER_HALF`, `COVER_FULL`, `HAZARD`, `SPAWN_A`, and `SPAWN_B`.
- **Movement & Pathfinding**: Reachability calculation respecting movement points, terrain costs, single-unit occupancy, and A\* path previews.
- **Line-of-Sight & Cover**: Raycast LOS occlusion through `WALL` / `COVER_FULL` and 30% damage mitigation (minimum 1 damage) from directional `COVER_HALF`.
- **Turn Engine & Deterministic AI**: Seeded initiative tie-breaking, round progression, hazard end-of-turn damage, defeat cleanup, victory/defeat states, and deterministic enemy AI.
- **Deterministic Replays**: Serialize and step through encounters via JSON (`seed`, initial grid/units, and ordered `CombatAction` log).
- **Swing Tactical Board**: Click-to-move, click-to-attack, hover path/tile/unit inspection, HP bars, initiative queue, and live combat log.

## Build, Test & Run (Windows PowerShell)

- **Run unit tests (`-ea`)**: `.\test.ps1`
- **Build executable JAR**: `.\build-jar.ps1` (`out/tactics-sim.jar`)
- **Silent one-click launch**: Double-click `Open Tactics Sim.vbs`
