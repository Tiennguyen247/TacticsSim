package main.combat;

import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;
import java.util.Map;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;

public final class BattleEngine {

    public enum BattleOutcome {
        IN_PROGRESS,
        PLAYER_VICTORY,
        ENEMY_DEFEAT
    }

    public record ActionResult(
            boolean accepted,
            String message) {
    }

    private final long seed;
    private final GridMap initialMap;
    private final GridMap map;
    private final List<Unit> turnOrder = new ArrayList<>();
    private final List<CombatAction> recordedActions = new ArrayList<>();
    private final List<String> combatLog = new ArrayList<>();

    private int roundNumber = 1;
    private int activeIndex = 0;
    private BattleOutcome outcome = BattleOutcome.IN_PROGRESS;

    public BattleEngine(long seed, GridMap startingMap) {
        this.seed = seed;
        Objects.requireNonNull(startingMap, "startingMap must not be null.");
        this.initialMap = startingMap.copy();
        this.map = startingMap.copy();

        List<Unit> aliveUnits = new ArrayList<>();
        for (Unit unit : this.map.getAllUnits()) {
            if (unit.isAlive()) {
                aliveUnits.add(unit);
            }
        }

        Random tieBreaker = new Random(seed);
        aliveUnits.sort(
                Comparator.comparingInt(Unit::getInitiative).reversed()
                        .thenComparingInt(u -> tieBreaker.nextInt())
                        .thenComparing(Unit::getId));

        this.turnOrder.addAll(aliveUnits);
        if (!this.turnOrder.isEmpty()) {
            this.turnOrder.get(0).startTurn();
            log("Round " + roundNumber + " begins. Active unit: " + formatUnit(this.turnOrder.get(0)));
        }
        evaluateOutcome();
    }

    public long getSeed() {
        return seed;
    }

    public GridMap getInitialMap() {
        return initialMap.copy();
    }

    public GridMap getMap() {
        return map;
    }

    public int getRoundNumber() {
        return roundNumber;
    }

    public BattleOutcome getOutcome() {
        return outcome;
    }

    public List<CombatAction> getRecordedActions() {
        return Collections.unmodifiableList(recordedActions);
    }

    public List<String> getCombatLog() {
        return Collections.unmodifiableList(combatLog);
    }

    public List<Unit> getTurnOrder() {
        return Collections.unmodifiableList(turnOrder);
    }

    public Optional<Unit> getActiveUnit() {
        if (outcome != BattleOutcome.IN_PROGRESS || turnOrder.isEmpty()) {
            return Optional.empty();
        }
        if (activeIndex < 0 || activeIndex >= turnOrder.size()) {
            return Optional.empty();
        }
        Unit candidate = turnOrder.get(activeIndex);
        return candidate.isAlive() ? Optional.of(candidate) : Optional.empty();
    }

    public ActionResult submitAction(CombatAction action) {
        Objects.requireNonNull(action, "action must not be null.");

        if (outcome != BattleOutcome.IN_PROGRESS) {
            return new ActionResult(false, "Battle has already ended (" + outcome + ").");
        }

        Optional<Unit> activeOpt = getActiveUnit();
        if (activeOpt.isEmpty()) {
            return new ActionResult(false, "No active unit available.");
        }

        Unit active = activeOpt.get();
        if (!active.getId().equals(action.unitId())) {
            return new ActionResult(
                    false,
                    "Action rejected: unit '" + action.unitId() + "' is not active (current: '" + active.getId()
                            + "').");
        }

        return switch (action) {
            case CombatAction.Move move -> handleMove(active, move);
            case CombatAction.Attack attack -> handleAttack(active, attack);
            case CombatAction.EndTurn endTurn -> handleEndTurn(active, endTurn);
        };
    }

    private ActionResult handleMove(Unit unit, CombatAction.Move move) {
        Coord dest = move.destination();
        if (!map.inBounds(dest)) {
            return new ActionResult(false, "Move rejected: destination " + dest + " is out of bounds.");
        }
        if (dest.equals(unit.getPosition())) {
            return new ActionResult(false, "Move rejected: unit is already at " + dest + ".");
        }

        Map<Coord, Integer> reachable = ReachabilityFinder.findReachable(map, unit);
        Integer cost = reachable.get(dest);
        if (cost == null) {
            return new ActionResult(
                    false,
                    "Move rejected: " + dest + " is not reachable with " + unit.getMovePoints() + " MP.");
        }

        Coord origin = unit.getPosition();
        map.moveUnit(unit, dest);
        unit.spendMovePoints(cost);
        recordedActions.add(move);

        log(formatUnit(unit) + " moves " + origin + " -> " + dest + " (cost " + cost + " MP, " + unit.getMovePoints()
                + " MP left).");
        return new ActionResult(true, "Moved to " + dest + ".");
    }

    private ActionResult handleAttack(Unit attacker, CombatAction.Attack attack) {
        if (attacker.getActionPoints() <= 0) {
            return new ActionResult(false, "Attack rejected: " + attacker.getName() + " has 0 action points left.");
        }

        Optional<Unit> defenderOpt = map.findUnitById(attack.targetUnitId());
        if (defenderOpt.isEmpty() || !defenderOpt.get().isAlive()) {
            return new ActionResult(false,
                    "Attack rejected: target '" + attack.targetUnitId() + "' is not an active unit on the map.");
        }

        Unit defender = defenderOpt.get();
        CombatResolver.AttackResult res = CombatResolver.resolveAttack(map, attacker, defender);
        if (!res.hit()) {
            return new ActionResult(false, "Attack rejected: " + res.reason());
        }

        attacker.spendActionPoint();
        recordedActions.add(attack);

        String coverNote = res.hasHalfCover() ? " [HALF COVER]" : "";
        log(formatUnit(attacker) + " attacks " + formatUnit(defender) + coverNote + " for " + res.damageDealt()
                + " DMG (HP: " + defender.getHp() + "/" + defender.getMaxHp() + ").");

        if (res.targetDefeated()) {
            map.removeUnit(defender);
            turnOrder.remove(defender);
            if (activeIndex > turnOrder.indexOf(attacker) && activeIndex > 0) {
                activeIndex--;
            }
            log(formatUnit(defender) + " is defeated and removed from the grid.");
        }

        evaluateOutcome();
        return new ActionResult(true, "Attacked " + defender.getName() + " for " + res.damageDealt() + " damage.");
    }

    private ActionResult handleEndTurn(Unit unit, CombatAction.EndTurn endTurn) {
        TileKind currentTile = map.getTile(unit.getPosition());
        if (currentTile == TileKind.HAZARD && currentTile.getHazardDamage() > 0) {
            int hazDmg = unit.applyDamage(currentTile.getHazardDamage());
            log(formatUnit(unit) + " takes " + hazDmg + " HAZARD damage at " + unit.getPosition() + " (HP: "
                    + unit.getHp() + "/" + unit.getMaxHp() + ").");
            if (!unit.isAlive()) {
                map.removeUnit(unit);
                int idx = turnOrder.indexOf(unit);
                turnOrder.remove(unit);
                log(formatUnit(unit) + " succumbs to hazard damage.");
                recordedActions.add(endTurn);
                evaluateOutcome();
                if (outcome == BattleOutcome.IN_PROGRESS && !turnOrder.isEmpty()) {
                    activeIndex = idx % turnOrder.size();
                    turnOrder.get(activeIndex).startTurn();
                    log("Active unit: " + formatUnit(turnOrder.get(activeIndex)));
                }
                return new ActionResult(true, "Turn ended; unit defeated by hazard.");
            }
        }

        recordedActions.add(endTurn);
        evaluateOutcome();
        if (outcome != BattleOutcome.IN_PROGRESS) {
            return new ActionResult(true, "Turn ended; battle concluded (" + outcome + ").");
        }

        advanceTurn();
        return new ActionResult(true, "Turn ended.");
    }

    private void advanceTurn() {
        if (turnOrder.isEmpty()) {
            evaluateOutcome();
            return;
        }
        activeIndex++;
        if (activeIndex >= turnOrder.size()) {
            activeIndex = 0;
            roundNumber++;
            log("--- Round " + roundNumber + " ---");
        }
        Unit next = turnOrder.get(activeIndex);
        next.startTurn();
        log("Active unit: " + formatUnit(next));
    }

    private void evaluateOutcome() {
        boolean anyPlayer = false;
        boolean anyEnemy = false;
        for (Unit u : map.getAllUnits()) {
            if (!u.isAlive())
                continue;
            if (u.getFaction() == Faction.PLAYER)
                anyPlayer = true;
            if (u.getFaction() == Faction.ENEMY)
                anyEnemy = true;
        }

        if (!anyEnemy && anyPlayer) {
            outcome = BattleOutcome.PLAYER_VICTORY;
            log("VICTORY: All enemy units eliminated.");
        } else if (!anyPlayer && anyEnemy) {
            outcome = BattleOutcome.ENEMY_DEFEAT;
            log("DEFEAT: All player units eliminated.");
        } else if (!anyPlayer && !anyEnemy) {
            outcome = BattleOutcome.ENEMY_DEFEAT;
            log("DEFEAT: No surviving units remain.");
        }
    }

    private void log(String entry) {
        combatLog.add(entry);
    }

    private static String formatUnit(Unit u) {
        return u.getName() + " [" + u.getId() + "]";
    }
}