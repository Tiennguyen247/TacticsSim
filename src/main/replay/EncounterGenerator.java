package main.replay;

import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.Random;

public final class EncounterGenerator {

    private EncounterGenerator() {
    }

    public static GridMap generate(long seed, int width, int height) {
        GridMap map = new GridMap(width, height, TileKind.FLOOR);
        Random rng = new Random(seed);

        int playerCount = Math.max(2, Math.min(4, width / 4));
        int enemyCount = Math.max(2, Math.min(4, width / 4));

        for (int i = 0; i < playerCount; i++) {
            int y = Math.min(height - 2, 1 + (i * Math.max(1, (height - 2) / playerCount)));
            Coord spawn = new Coord(1, y);
            map.setTile(spawn, TileKind.SPAWN_A);
            String id = "p" + (i + 1);
            String name = switch (i) {
                case 0 -> "Vanguard";
                case 1 -> "Marksman";
                case 2 -> "Breacher";
                default -> "Operative " + (i + 1);
            };
            int hp = (i == 1) ? 9 : 13;
            int mp = (i == 2) ? 5 : 4;
            int dmg = (i == 1) ? 5 : 4;
            int rngVal = (i == 1) ? 5 : (i == 2 ? 2 : 3);
            int init = 12 - i * 2;
            map.placeUnit(new Unit(id, name, Faction.PLAYER, hp, mp, 1, dmg, rngVal, init, spawn));
        }

        for (int i = 0; i < enemyCount; i++) {
            int y = Math.min(height - 2, 1 + (i * Math.max(1, (height - 2) / enemyCount)));
            Coord spawn = new Coord(width - 2, y);
            map.setTile(spawn, TileKind.SPAWN_B);
            String id = "e" + (i + 1);
            String name = switch (i) {
                case 0 -> "Sentinel";
                case 1 -> "Sharpshooter";
                case 2 -> "Bruiser";
                default -> "Hostile " + (i + 1);
            };
            int hp = (i == 1) ? 8 : 12;
            int mp = (i == 2) ? 4 : 3;
            int dmg = (i == 1) ? 5 : 4;
            int rngVal = (i == 1) ? 5 : 2;
            int init = 11 - i * 2;
            map.placeUnit(new Unit(id, name, Faction.ENEMY, hp, mp, 1, dmg, rngVal, init, spawn));
        }

        int totalInterior = (width - 4) * Math.max(1, height - 2);
        int featureAttempts = Math.min(totalInterior / 3, 45);

        for (int attempt = 0; attempt < featureAttempts; attempt++) {
            int x = 2 + rng.nextInt(Math.max(1, width - 4));
            int y = rng.nextInt(height);
            Coord c = new Coord(x, y);
            if (map.isOccupied(c) || map.getTile(c) != TileKind.FLOOR) {
                continue;
            }

            // Keep center horizontal lane mostly open so encounters remain engaging
            if (y == height / 2 && rng.nextDouble() < 0.70) {
                continue;
            }

            double roll = rng.nextDouble();
            TileKind chosen;
            if (roll < 0.25) {
                chosen = TileKind.WALL;
            } else if (roll < 0.40) {
                chosen = TileKind.COVER_FULL;
            } else if (roll < 0.75) {
                chosen = TileKind.COVER_HALF;
            } else {
                chosen = TileKind.HAZARD;
            }
            map.setTile(c, chosen);
        }

        return map;
    }
}