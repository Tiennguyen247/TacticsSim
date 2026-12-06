package main.model;

import java.util.Objects;

public sealed interface CombatAction permits CombatAction.Move, CombatAction.Attack, CombatAction.EndTurn {

    String unitId();

    record Move(String unitId, Coord destination) implements CombatAction {
        public Move {
            if (unitId == null || unitId.isBlank())
                throw new IllegalArgumentException("unitId required.");
            Objects.requireNonNull(destination, "destination required.");
        }
    }

    record Attack(String unitId, String targetUnitId) implements CombatAction {
        public Attack {
            if (unitId == null || unitId.isBlank())
                throw new IllegalArgumentException("unitId required.");
            if (targetUnitId == null || targetUnitId.isBlank())
                throw new IllegalArgumentException("targetUnitId required.");
        }
    }

    record EndTurn(String unitId) implements CombatAction {
        public EndTurn {
            if (unitId == null || unitId.isBlank())
                throw new IllegalArgumentException("unitId required.");
        }
    }
}