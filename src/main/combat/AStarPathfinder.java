package main.combat;

import main.model.Coord;
import main.model.GridMap;
import main.model.TileKind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;

public final class AStarPathfinder {

    private static final int[][] DIRS = {
            { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 }
    };

    private record Entry(Coord coord, int gScore, int fScore) {
    }

    private AStarPathfinder() {
    }

    /**
     * Returns an ordered list of steps from start (excluded) to goal (included),
     * or an empty list if no path exists.
     */
    public static List<Coord> findPath(GridMap map, Coord start, Coord goal) {
        Objects.requireNonNull(map, "GridMap must not be null.");
        Objects.requireNonNull(start, "Start coordinate must not be null.");
        Objects.requireNonNull(goal, "Goal coordinate must not be null.");

        if (!map.inBounds(start) || !map.inBounds(goal)) {
            return Collections.emptyList();
        }
        if (start.equals(goal)) {
            return Collections.emptyList();
        }
        if (!map.getTile(goal).isPassable() || map.isOccupied(goal)) {
            return Collections.emptyList();
        }

        Map<Coord, Integer> gScore = new HashMap<>();
        Map<Coord, Coord> cameFrom = new HashMap<>();
        Set<Coord> closed = new HashSet<>();

        gScore.put(start, 0);

        PriorityQueue<Entry> open = new PriorityQueue<>(
                Comparator.comparingInt(Entry::fScore)
                        .thenComparingInt(Entry::gScore)
                        .thenComparingInt(e -> e.coord().y())
                        .thenComparingInt(e -> e.coord().x()));
        open.add(new Entry(start, 0, start.manhattanDistance(goal)));

        while (!open.isEmpty()) {
            Entry current = open.poll();
            Coord cur = current.coord();

            if (cur.equals(goal)) {
                return reconstructPath(cameFrom, goal);
            }

            if (!closed.add(cur)) {
                continue;
            }

            int baseG = gScore.getOrDefault(cur, Integer.MAX_VALUE);
            for (int[] d : DIRS) {
                Coord next = new Coord(cur.x() + d[0], cur.y() + d[1]);
                if (!map.inBounds(next) || closed.contains(next)) {
                    continue;
                }

                TileKind kind = map.getTile(next);
                if (!kind.isPassable() || map.isOccupied(next)) {
                    continue;
                }

                int tentativeG = baseG + kind.getMoveCost();
                if (tentativeG < gScore.getOrDefault(next, Integer.MAX_VALUE)) {
                    cameFrom.put(next, cur);
                    gScore.put(next, tentativeG);
                    int f = tentativeG + next.manhattanDistance(goal);
                    open.add(new Entry(next, tentativeG, f));
                }
            }
        }

        return Collections.emptyList();
    }

    private static List<Coord> reconstructPath(Map<Coord, Coord> cameFrom, Coord goal) {
        List<Coord> path = new ArrayList<>();
        Coord step = goal;
        while (cameFrom.containsKey(step)) {
            path.add(step);
            step = cameFrom.get(step);
        }
        Collections.reverse(path);
        return Collections.unmodifiableList(path);
    }
}