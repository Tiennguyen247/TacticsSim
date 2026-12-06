package test.tactics;

import main.combat.BattleEngine;
import main.combat.TacticalAi;
import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;
import main.replay.BattleReplayCodec;
import main.replay.EncounterGenerator;

import java.util.List;

public final class EngineReplayTest {

    public static void runAll() {
        testTurnOrderAndInvalidActionRejection();
        testDefeatRemovalAndVictoryDetection();
        testDeterministicAiAndReplayRoundTrip();
        testMalformedReplayRejected();
    }

    private static void testTurnOrderAndInvalidActionRejection() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        Unit fast = new Unit("p1", "Fast", Faction.PLAYER, 10, 4, 1, 4, 2, 20, new Coord(1, 1));
        Unit slow = new Unit("e1", "Slow", Faction.ENEMY, 10, 3, 1, 3, 2, 5, new Coord(6, 1));
        map.placeUnit(fast);
        map.placeUnit(slow);

        BattleEngine engine = new BattleEngine(42L, map);
        assert engine.getActiveUnit().orElseThrow().getId().equals("p1");

        // Wrong unit acting out of turn
        BattleEngine.ActionResult wrongTurn = engine.submitAction(new CombatAction.EndTurn("e1"));
        assert !wrongTurn.accepted();

        // Out-of-range attack
        BattleEngine.ActionResult outOfRange = engine.submitAction(new CombatAction.Attack("p1", "e1"));
        assert !outOfRange.accepted();

        // Valid move within MP
        BattleEngine.ActionResult validMove = engine.submitAction(new CombatAction.Move("p1", new Coord(3, 1)));
        assert validMove.accepted();
        assert engine.getMap().findUnitById("p1").orElseThrow().getPosition().equals(new Coord(3, 1));

        // End turn rotates to e1
        BattleEngine.ActionResult endP1 = engine.submitAction(new CombatAction.EndTurn("p1"));
        assert endP1.accepted();
        assert engine.getActiveUnit().orElseThrow().getId().equals("e1");
    }

    private static void testDefeatRemovalAndVictoryDetection() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        Unit p1 = new Unit("p1", "Striker", Faction.PLAYER, 10, 4, 1, 10, 2, 15, new Coord(2, 2));
        Unit e1 = new Unit("e1", "Target", Faction.ENEMY, 8, 3, 1, 2, 1, 5, new Coord(3, 2));
        map.placeUnit(p1);
        map.placeUnit(e1);

        BattleEngine engine = new BattleEngine(99L, map);
        BattleEngine.ActionResult atk = engine.submitAction(new CombatAction.Attack("p1", "e1"));
        assert atk.accepted();
        assert engine.getMap().findUnitById("e1").isEmpty();
        assert engine.getOutcome() == BattleEngine.BattleOutcome.PLAYER_VICTORY;
    }

    private static void testDeterministicAiAndReplayRoundTrip() {
        long seed = 123456L;
        GridMap initial = EncounterGenerator.generate(seed, 10, 8);
        BattleEngine engine = new BattleEngine(seed, initial);

        int safetyCap = 200;
        while (engine.getOutcome() == BattleEngine.BattleOutcome.IN_PROGRESS && safetyCap-- > 0) {
            Unit active = engine.getActiveUnit().orElseThrow();
            CombatAction action = active.getFaction() == Faction.ENEMY
                    ? TacticalAi.chooseAction(engine.getMap(), active)
                    : defaultPlayerStep(engine, active);
            BattleEngine.ActionResult res = engine.submitAction(action);
            assert res.accepted() : "Unexpected rejection: " + res.message();
        }

        String json = BattleReplayCodec.serialize(seed, engine.getInitialMap(), engine.getRecordedActions());
        BattleReplayCodec.ReplayData decoded = BattleReplayCodec.deserialize(json);

        BattleEngine replayed = new BattleEngine(decoded.seed(), decoded.initialMap());
        for (CombatAction act : decoded.actions()) {
            BattleEngine.ActionResult res = replayed.submitAction(act);
            assert res.accepted() : "Replay step failed: " + res.message();
        }

        assert replayed.getOutcome() == engine.getOutcome();
        assert replayed.getCombatLog().equals(engine.getCombatLog());
    }

    private static CombatAction defaultPlayerStep(BattleEngine engine, Unit active) {
        GridMap map = engine.getMap();
        if (active.getActionPoints() > 0) {
            for (Unit u : map.getAllUnits()) {
                if (u.isAlive() && u.getFaction() == Faction.ENEMY) {
                    if (main.combat.CombatResolver.previewAttack(map, active, u).valid()) {
                        return new CombatAction.Attack(active.getId(), u.getId());
                    }
                }
            }
        }
        return new CombatAction.EndTurn(active.getId());
    }

    private static void testMalformedReplayRejected() {
        ModelTest.expectThrows(IllegalArgumentException.class, () -> BattleReplayCodec.deserialize("{ invalid json"));
        ModelTest.expectThrows(IllegalArgumentException.class,
                () -> BattleReplayCodec.deserialize("{\"seed\": \"not-a-number\"}"));
    }
}