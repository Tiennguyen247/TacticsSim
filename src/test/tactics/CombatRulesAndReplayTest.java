package test.tactics;

import main.combat.BattleEngine;
import main.combat.CombatResolver;
import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;
import main.replay.BattleReplayCodec;

public final class CombatRulesAndReplayTest {

    public static void runAll() {
        testHazardEndOfTurnDamageAndDefeat();
        testMultiUnitInitiativeRotationAndDefeatOrdering();
        testHalfCoverMinimumDamageAndReplayDeterminism();
    }

    private static void testHazardEndOfTurnDamageAndDefeat() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        Coord hazardCoord = new Coord(2, 2);
        map.setTile(hazardCoord, TileKind.HAZARD);

        Unit fragile = new Unit("u1", "Fragile", Faction.PLAYER, 3, 4, 1, 3, 2, 15, new Coord(1, 2));
        Unit enemy = new Unit("e1", "Overseer", Faction.ENEMY, 10, 3, 1, 3, 2, 10, new Coord(6, 6));
        map.placeUnit(fragile);
        map.placeUnit(enemy);

        BattleEngine engine = new BattleEngine(77L, map);
        assert engine.submitAction(new CombatAction.Move("u1", hazardCoord)).accepted();
        assert engine.getMap().findUnitById("u1").orElseThrow().getHp() == 3;

        BattleEngine.ActionResult endRes = engine.submitAction(new CombatAction.EndTurn("u1"));
        assert endRes.accepted();
        assert engine.getMap().findUnitById("u1").isEmpty();
        assert engine.getOutcome() == BattleEngine.BattleOutcome.ENEMY_DEFEAT;
    }

    private static void testMultiUnitInitiativeRotationAndDefeatOrdering() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        Unit pFast = new Unit("p1", "Vanguard", Faction.PLAYER, 10, 4, 1, 4, 2, 20, new Coord(1, 1));
        Unit pSlow = new Unit("p2", "Support", Faction.PLAYER, 10, 4, 1, 3, 3, 5, new Coord(1, 2));
        Unit eMid = new Unit("e1", "Raider", Faction.ENEMY, 6, 3, 1, 3, 2, 12, new Coord(2, 1));
        map.placeUnit(pFast);
        map.placeUnit(pSlow);
        map.placeUnit(eMid);

        BattleEngine engine = new BattleEngine(303L, map);
        assert engine.getActiveUnit().orElseThrow().getId().equals("p1");

        assert engine.submitAction(new CombatAction.EndTurn("p1")).accepted();
        assert engine.getActiveUnit().orElseThrow().getId().equals("e1");

        // p2 is next in queue after e1; defeating e1 should not skip p2
        assert engine.submitAction(new CombatAction.EndTurn("e1")).accepted();
        assert engine.getActiveUnit().orElseThrow().getId().equals("p2");

        assert engine.submitAction(new CombatAction.Move("p2", new Coord(2, 2))).accepted();
        assert engine.submitAction(new CombatAction.Attack("p2", "e1")).accepted();
        assert engine.getMap().findUnitById("e1").isPresent();

        assert engine.submitAction(new CombatAction.EndTurn("p2")).accepted();
        assert engine.getRoundNumber() == 2;
        assert engine.getActiveUnit().orElseThrow().getId().equals("p1");
    }

    private static void testHalfCoverMinimumDamageAndReplayDeterminism() {
        GridMap map = new GridMap(8, 8, TileKind.FLOOR);
        map.setTile(new Coord(3, 1), TileKind.COVER_HALF);

        Unit lowDmg = new Unit("p1", "Spotter", Faction.PLAYER, 10, 4, 1, 1, 5, 15, new Coord(1, 1));
        Unit tank = new Unit("e1", "Bulwark", Faction.ENEMY, 10, 3, 1, 4, 2, 10, new Coord(4, 1));
        map.placeUnit(lowDmg);
        map.placeUnit(tank);

        // 1 damage with 30% mitigation still deals at least 1 damage
        CombatResolver.AttackPreview preview = CombatResolver.previewAttack(map, lowDmg, tank);
        assert preview.valid();
        assert preview.hasHalfCover();
        assert preview.finalDamage() == 1;

        BattleEngine engine = new BattleEngine(555L, map);
        assert engine.submitAction(new CombatAction.Attack("p1", "e1")).accepted();
        assert engine.submitAction(new CombatAction.EndTurn("p1")).accepted();
        assert engine.submitAction(new CombatAction.Move("e1", new Coord(2, 1))).accepted();
        assert engine.submitAction(new CombatAction.Attack("e1", "p1")).accepted();
        assert engine.submitAction(new CombatAction.EndTurn("e1")).accepted();

        String json = BattleReplayCodec.serialize(engine.getSeed(), engine.getInitialMap(),
                engine.getRecordedActions());
        BattleReplayCodec.ReplayData replay = BattleReplayCodec.deserialize(json);

        BattleEngine replayed = new BattleEngine(replay.seed(), replay.initialMap());
        for (CombatAction act : replay.actions()) {
            assert replayed.submitAction(act).accepted();
        }

        assert replayed.getRoundNumber() == engine.getRoundNumber();
        assert replayed.getOutcome() == engine.getOutcome();
        assert replayed.getCombatLog().equals(engine.getCombatLog());
    }
}