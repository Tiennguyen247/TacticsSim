package main.combat;

import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class TacticalAi {

    private record ScoredAttack(Unit target, int expectedDamage, boolean lethal) {
    }

    private record ScoredMove(Coord destination, int score, int moveCost) {
    }

    private TacticalAi() {
    }

    public static CombatAction chooseAction(GridMap map, Unit actor) {
        Objects.requireNonNull(map, "map must not be null.");
        Objects.requireNonNull(actor, "actor must not be null.");

        if (!actor.isAlive() || actor.getFaction() != Faction.ENEMY) {
            return new CombatAction.EndTurn(actor.getId());
        }

        if (actor.getActionPoints() > 0) {
            ScoredAttack bestImmediate = findBestAttackFromCurrentTile(map, actor);
            if (bestImmediate != null) {
                return new CombatAction.Attack(actor.getId(), bestImmediate.target().getId());
            }
        }

        if (actor.getMovePoints() > 0) {
            ScoredMove bestMove = findBestMove(map, actor);
            if (bestMove != null) {
                return new CombatAction.Move(actor.getId(), bestMove.destination());
            }
        }

        return new CombatAction.EndTurn(actor.getId());
    }

    private static ScoredAttack findBestAttackFromCurrentTile(GridMap map, Unit actor) {
        List<ScoredAttack> candidates = new ArrayList<>();
        for (Unit other : map.getAllUnits()) {
            if (!other.isAlive() || !actor.getFaction().isHostileTo(other.getFaction())) {
                continue;
            }
            CombatResolver.AttackPreview preview = CombatResolver.previewAttack(map, actor, other);
            if (preview.valid()) {
                boolean lethal = preview.finalDamage() >= other.getHp();
                int score = (lethal ? 10_000 : 0) + preview.finalDamage() * 100 - other.getHp();
                candidates.add(new ScoredAttack(other, score, lethal));
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        candidates.sort(
                Comparator.comparingInt(ScoredAttack::expectedDamage).reversed()
                        .thenComparing(a -> a.target().getId()));
        return candidates.get(0);
    }

    private static ScoredMove findBestMove(GridMap map, Unit actor) {
        Map<Coord, Integer> reachable = ReachabilityFinder.findReachable(map, actor);
        if (reachable.isEmpty()) {
            return null;
        }

        List<Unit> hostiles = new ArrayList<>();
        for (Unit u : map.getAllUnits()) {
            if (u.isAlive() && actor.getFaction().isHostileTo(u.getFaction())) {
                hostiles.add(u);
            }
        }
        if (hostiles.isEmpty()) {
            return null;
        }

        Coord currentPos = actor.getPosition();
        int currentMinDist = minDistanceToHostiles(currentPos, hostiles);

        List<ScoredMove> scoredMoves = new ArrayList<>();
        for (Map.Entry<Coord, Integer> entry : reachable.entrySet()) {
            Coord cand = entry.getKey();
            int cost = entry.getValue();
            TileKind tile = map.getTile(cand);

            int score = 0;
            if (tile == TileKind.HAZARD) {
                score -= 250;
            }

            int bestShotScore = 0;
            for (Unit target : hostiles) {
                int dist = cand.manhattanDistance(target.getPosition());
                if (dist <= actor.getAttackRange() && LineOfSight.hasLineOfSight(map, cand, target.getPosition())) {
                    boolean hasCover = CombatResolver.hasHalfCover(map, cand, target.getPosition());
                    int estDmg = hasCover
                            ? Math.max(1,
                                    (int) Math.floor(
                                            actor.getAttackDamage() * (1.0 - CombatResolver.HALF_COVER_MITIGATION)))
                            : actor.getAttackDamage();
                    int shotVal = 500 + estDmg * 50 + (estDmg >= target.getHp() ? 2_000 : 0);
                    if (shotVal > bestShotScore) {
                        bestShotScore = shotVal;
                    }
                }
            }

            int newMinDist = minDistanceToHostiles(cand, hostiles);
            int approachBonus = (currentMinDist - newMinDist) * 40;

            score += bestShotScore + approachBonus - cost * 3;
            if (score > 0) {
                scoredMoves.add(new ScoredMove(cand, score, cost));
            }
        }

        if (scoredMoves.isEmpty()) {
            return null;
        }

        scoredMoves.sort(
                Comparator.comparingInt(ScoredMove::score).reversed()
                        .thenComparingInt(ScoredMove::moveCost)
                        .thenComparingInt(m -> m.destination().y())
                        .thenComparingInt(m -> m.destination().x()));

        ScoredMove best = scoredMoves.get(0);
        if (best.score() <= 0) {
            return null;
        }
        return best;
    }

    private static int minDistanceToHostiles(Coord pos, List<Unit> hostiles) {
        int best = Integer.MAX_VALUE;
        for (Unit h : hostiles) {
            best = Math.min(best, pos.manhattanDistance(h.getPosition()));
        }
        return best;
    }
}