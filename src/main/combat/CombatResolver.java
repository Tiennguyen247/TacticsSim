package main.combat;

import main.model.Coord;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.Objects;

public final class CombatResolver {

    public static final double HALF_COVER_MITIGATION = 0.30;

    private static final int[][] ORTHO_DIRS = {
            { 0, -1 }, { 1, 0 }, { 0, 1 }, { -1, 0 }
    };

    public record AttackPreview(
            boolean valid,
            String reason,
            boolean hasHalfCover,
            int rawDamage,
            int finalDamage) {
    }

    public record AttackResult(
            boolean hit,
            String reason,
            boolean hasHalfCover,
            int damageDealt,
            boolean targetDefeated) {
    }

    private CombatResolver() {
    }

    public static boolean hasHalfCover(GridMap map, Coord attackerPos, Coord defenderPos) {
        Objects.requireNonNull(map, "GridMap must not be null.");
        Objects.requireNonNull(attackerPos, "attackerPos must not be null.");
        Objects.requireNonNull(defenderPos, "defenderPos must not be null.");

        double vx = attackerPos.x() - defenderPos.x();
        double vy = attackerPos.y() - defenderPos.y();
        double vLen = Math.hypot(vx, vy);
        if (vLen == 0.0) {
            return false;
        }

        for (int[] d : ORTHO_DIRS) {
            Coord adj = new Coord(defenderPos.x() + d[0], defenderPos.y() + d[1]);
            if (!map.inBounds(adj)) {
                continue;
            }
            if (map.getTile(adj) == TileKind.COVER_HALF) {
                double cx = adj.x() - defenderPos.x();
                double cy = adj.y() - defenderPos.y();
                double cLen = Math.hypot(cx, cy);
                double cosAngle = (vx * cx + vy * cy) / (vLen * cLen);
                if (cosAngle > 0.25) {
                    return true;
                }
            }
        }
        return false;
    }

    public static AttackPreview previewAttack(GridMap map, Unit attacker, Unit defender) {
        Objects.requireNonNull(map, "GridMap must not be null.");
        Objects.requireNonNull(attacker, "attacker must not be null.");
        Objects.requireNonNull(defender, "defender must not be null.");

        if (!attacker.isAlive()) {
            return new AttackPreview(false, "Attacker is defeated.", false, attacker.getAttackDamage(), 0);
        }
        if (!defender.isAlive()) {
            return new AttackPreview(false, "Target is already defeated.", false, attacker.getAttackDamage(), 0);
        }
        if (!attacker.getFaction().isHostileTo(defender.getFaction())) {
            return new AttackPreview(false, "Cannot attack friendly unit.", false, attacker.getAttackDamage(), 0);
        }

        int dist = attacker.getPosition().manhattanDistance(defender.getPosition());
        if (dist > attacker.getAttackRange()) {
            return new AttackPreview(
                    false,
                    "Target out of range (" + dist + " > " + attacker.getAttackRange() + ").",
                    false,
                    attacker.getAttackDamage(),
                    0);
        }

        if (!LineOfSight.hasLineOfSight(map, attacker.getPosition(), defender.getPosition())) {
            return new AttackPreview(false, "Line of sight blocked.", false, attacker.getAttackDamage(), 0);
        }

        boolean cover = hasHalfCover(map, attacker.getPosition(), defender.getPosition());
        int raw = attacker.getAttackDamage();
        int finalDmg = cover
                ? Math.max(1, (int) Math.floor(raw * (1.0 - HALF_COVER_MITIGATION)))
                : raw;

        return new AttackPreview(true, "Clear shot", cover, raw, finalDmg);
    }

    public static AttackResult resolveAttack(GridMap map, Unit attacker, Unit defender) {
        AttackPreview preview = previewAttack(map, attacker, defender);
        if (!preview.valid()) {
            return new AttackResult(false, preview.reason(), false, 0, false);
        }

        int dealt = defender.applyDamage(preview.finalDamage());
        boolean defeated = !defender.isAlive();
        return new AttackResult(true, preview.reason(), preview.hasHalfCover(), dealt, defeated);
    }
}