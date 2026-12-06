package main.combat;

import main.model.Coord;
import main.model.GridMap;

import java.util.Objects;

public final class LineOfSight {

    private LineOfSight() {
    }

    /**
     * Returns true if a clear line of sight exists between attackerPos and
     * targetPos.
     * Intermediate tiles that block sight (WALL, COVER_FULL) obstruct the shot.
     */
    public static boolean hasLineOfSight(GridMap map, Coord attackerPos, Coord targetPos) {
        Objects.requireNonNull(map, "GridMap must not be null.");
        Objects.requireNonNull(attackerPos, "attackerPos must not be null.");
        Objects.requireNonNull(targetPos, "targetPos must not be null.");

        map.checkBounds(attackerPos);
        map.checkBounds(targetPos);

        if (attackerPos.equals(targetPos)) {
            return true;
        }

        double x0 = attackerPos.x() + 0.5;
        double y0 = attackerPos.y() + 0.5;
        double x1 = targetPos.x() + 0.5;
        double y1 = targetPos.y() + 0.5;

        double dx = x1 - x0;
        double dy = y1 - y0;
        double distance = Math.hypot(dx, dy);

        int steps = Math.max(1, (int) Math.ceil(distance * 8.0));
        Coord prevTile = attackerPos;

        for (int i = 1; i < steps; i++) {
            double t = (double) i / steps;
            int tx = (int) Math.floor(x0 + dx * t);
            int ty = (int) Math.floor(y0 + dy * t);
            Coord sample = new Coord(tx, ty);

            if (sample.equals(prevTile)) {
                continue;
            }
            prevTile = sample;

            if (sample.equals(attackerPos) || sample.equals(targetPos)) {
                continue;
            }

            if (map.inBounds(sample) && map.getTile(sample).blocksSight()) {
                return false;
            }
        }

        return true;
    }
}