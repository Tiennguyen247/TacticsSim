package test.tactics;

import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

public final class ModelTest {

    public static void runAll() {
        testGridBoundsValidation();
        testSingleOccupancyAndMovement();
        testUnitActionEconomyAndDamage();
        testSealedCombatActions();
    }

    private static void testGridBoundsValidation() {
        expectThrows(IllegalArgumentException.class, () -> new GridMap(5, 8, TileKind.FLOOR));
        expectThrows(IllegalArgumentException.class, () -> new GridMap(10, 65, TileKind.FLOOR));

        GridMap map = new GridMap(6, 64, TileKind.FLOOR);
        assert map.inBounds(new Coord(0, 0));
        assert map.inBounds(new Coord(5, 63));
        assert !map.inBounds(new Coord(6, 0));
        assert !map.inBounds(new Coord(0, -1));
    }

    private static void testSingleOccupancyAndMovement() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(2, 2), TileKind.WALL);

        Unit u1 = new Unit("u1", "Vanguard", Faction.PLAYER, 12, 4, 1, 4, 1, 10, new Coord(1, 1));
        Unit u2 = new Unit("u2", "Sniper", Faction.ENEMY, 8, 3, 1, 5, 5, 8, new Coord(1, 1));
        Unit u3 = new Unit("u3", "Scout", Faction.PLAYER, 9, 5, 1, 3, 3, 12, new Coord(2, 2));

        map.placeUnit(u1);
        expectThrows(IllegalStateException.class, () -> map.placeUnit(u2));
        expectThrows(IllegalStateException.class, () -> map.placeUnit(u3));

        map.moveUnit(u1, new Coord(1, 2));
        assert map.getUnitAt(new Coord(1, 1)).isEmpty();
        assert map.getUnitAt(new Coord(1, 2)).orElseThrow() == u1;
        assert u1.getPosition().equals(new Coord(1, 2));
    }

    private static void testUnitActionEconomyAndDamage() {
        Unit u = new Unit("u1", "Vanguard", Faction.PLAYER, 10, 4, 1, 4, 1, 10, new Coord(0, 0));
        u.spendMovePoints(2);
        assert u.getMovePoints() == 2;

        u.spendActionPoint();
        assert u.getActionPoints() == 0;
        assert u.getMovePoints() == 0;

        u.startTurn();
        assert u.getMovePoints() == 4;
        assert u.getActionPoints() == 1;

        int dealt = u.applyDamage(15);
        assert dealt == 10;
        assert u.getHp() == 0;
        assert !u.isAlive();
    }

    private static void testSealedCombatActions() {
        CombatAction move = new CombatAction.Move("u1", new Coord(3, 4));
        CombatAction attack = new CombatAction.Attack("u1", "e1");
        CombatAction end = new CombatAction.EndTurn("u1");

        assert move.unitId().equals("u1");
        assert attack instanceof CombatAction.Attack a && a.targetUnitId().equals("e1");
        assert end instanceof CombatAction.EndTurn;
    }

    static void expectThrows(Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                return;
            }
            throw new AssertionError("Expected " + expected.getSimpleName() + " but caught " + t, t);
        }
        throw new AssertionError("Expected " + expected.getSimpleName() + " to be thrown, but nothing was thrown.");
    }
}