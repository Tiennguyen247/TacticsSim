package test.tactics;

import main.combat.AStarPathfinder;
import main.combat.CombatResolver;
import main.combat.LineOfSight;
import main.combat.ReachabilityFinder;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.List;
import java.util.Map;

public final class CombatGeometryTest {

    public static void runAll() {
        testReachabilityAndHazardCost();
        testAStarPathAroundWall();
        testLineOfSightOcclusion();
        testHalfCoverMitigation();
    }

    private static void testReachabilityAndHazardCost() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(2, 1), TileKind.WALL);
        map.setTile(new Coord(1, 2), TileKind.HAZARD); // costs 2 MP

        Unit scout = new Unit("s1", "Scout", Faction.PLAYER, 10, 3, 1, 3, 2, 10, new Coord(1, 1));
        map.placeUnit(scout);

        Map<Coord, Integer> reachable = ReachabilityFinder.findReachable(map, scout);
        assert !reachable.containsKey(new Coord(2, 1));
        assert reachable.get(new Coord(1, 2)) == 2;
        assert reachable.get(new Coord(1, 3)) == 3;
        assert !reachable.containsKey(new Coord(1, 4));
    }

    private static void testAStarPathAroundWall() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(2, 0), TileKind.WALL);
        map.setTile(new Coord(2, 1), TileKind.WALL);
        map.setTile(new Coord(2, 2), TileKind.WALL);

        List<Coord> path = AStarPathfinder.findPath(map, new Coord(1, 1), new Coord(3, 1));
        assert !path.isEmpty();
        assert path.get(path.size() - 1).equals(new Coord(3, 1));
        assert !path.contains(new Coord(2, 1));
    }

    private static void testLineOfSightOcclusion() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(2, 1), TileKind.COVER_FULL);

        assert !LineOfSight.hasLineOfSight(map, new Coord(1, 1), new Coord(3, 1));

        map.setTile(new Coord(2, 1), TileKind.COVER_HALF);
        assert LineOfSight.hasLineOfSight(map, new Coord(1, 1), new Coord(3, 1));
    }

    private static void testHalfCoverMitigation() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(3, 1), TileKind.COVER_HALF);

        Unit attacker = new Unit("a1", "Rifle", Faction.PLAYER, 10, 3, 1, 10, 5, 10, new Coord(1, 1));
        Unit defender = new Unit("d1", "Guard", Faction.ENEMY, 20, 3, 1, 4, 2, 5, new Coord(4, 1));
        map.placeUnit(attacker);
        map.placeUnit(defender);

        CombatResolver.AttackPreview preview = CombatResolver.previewAttack(map, attacker, defender);
        assert preview.valid();
        assert preview.hasHalfCover();
        assert preview.finalDamage() == 7;
    }
}