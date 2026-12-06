package main.combat;

import main.model.Coord;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;

public final class ReachabilityFinder {

    private static final int[][] DIRS = {
            { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 }
    };

    private record Node(Coord coord, int cost) {
    }

    private ReachabilityFinder() {
    }

    /**
     * Returns a map of reachable coordinates (excluding the unit's current tile)
     * to the minimum movement points required to reach each coordinate.
     */
    public static Map<Coord, Integer> findReachable(GridMap map, Unit unit) {
        Objects.requireNonNull(map, "GridMap must not be null.");
        Objects.requireNonNull(unit, "Unit must not be null.");

        if (!unit.isAlive() || unit.getMovePoints() <= 0) {
            return Collections.emptyMap();
        }

        Coord start = unit.getPosition();
        map.checkBounds(start);

        int maxCost = unit.getMovePoints();
        Map<Coord, Integer> bestCost = new LinkedHashMap<>();
        bestCost.put(start, 0);

        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparingInt(Node::cost));
        queue.add(new Node(start, 0));

        while (!queue.isEmpty()) {
            Node current = queue.poll();
            int currentCost = bestCost.getOrDefault(current.coord(), Integer.MAX_VALUE);
            if (current.cost() > currentCost) {
                continue;
            }

            for (int[] d : DIRS) {
                Coord next = new Coord(current.coord().x() + d[0], current.coord().y() + d[1]);
                if (!map.inBounds(next)) {
                    continue;
                }

                TileKind kind = map.getTile(next);
                if (!kind.isPassable() || map.isOccupied(next)) {
                    continue;
                }

                int stepCost = kind.getMoveCost();
                if (stepCost < 0 || stepCost == Integer.MAX_VALUE) {
                    continue;
                }

                int nextCost = current.cost() + stepCost;
                if (nextCost <= maxCost && nextCost < bestCost.getOrDefault(next, Integer.MAX_VALUE)) {
                    bestCost.put(next, nextCost);
                    queue.add(new Node(next, nextCost));
                }
            }
        }

        bestCost.remove(start);
        return Collections.unmodifiableMap(bestCost);
    }
}