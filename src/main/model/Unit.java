package main.model;

import java.util.Objects;

public final class Unit {
    private final String id;
    private final String name;
    private final Faction faction;
    private final int maxHp;
    private final int maxMovePoints;
    private final int maxActionPoints;
    private final int attackDamage;
    private final int attackRange;
    private final int initiative;

    private int hp;
    private int movePoints;
    private int actionPoints;
    private Coord position;

    public Unit(
            String id,
            String name,
            Faction faction,
            int maxHp,
            int maxMovePoints,
            int maxActionPoints,
            int attackDamage,
            int attackRange,
            int initiative,
            Coord position) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Unit id must not be blank.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Unit name must not be blank.");
        }
        this.faction = Objects.requireNonNull(faction, "Faction must not be null.");
        this.position = Objects.requireNonNull(position, "Initial position must not be null.");

        if (maxHp <= 0)
            throw new IllegalArgumentException("maxHp must be > 0.");
        if (maxMovePoints < 0)
            throw new IllegalArgumentException("maxMovePoints must be >= 0.");
        if (maxActionPoints <= 0)
            throw new IllegalArgumentException("maxActionPoints must be > 0.");
        if (attackDamage <= 0)
            throw new IllegalArgumentException("attackDamage must be > 0.");
        if (attackRange <= 0)
            throw new IllegalArgumentException("attackRange must be > 0.");

        this.id = id.trim();
        this.name = name.trim();
        this.maxHp = maxHp;
        this.maxMovePoints = maxMovePoints;
        this.maxActionPoints = maxActionPoints;
        this.attackDamage = attackDamage;
        this.attackRange = attackRange;
        this.initiative = initiative;

        this.hp = maxHp;
        this.movePoints = maxMovePoints;
        this.actionPoints = maxActionPoints;
    }

    private Unit(Unit source) {
        this.id = source.id;
        this.name = source.name;
        this.faction = source.faction;
        this.maxHp = source.maxHp;
        this.maxMovePoints = source.maxMovePoints;
        this.maxActionPoints = source.maxActionPoints;
        this.attackDamage = source.attackDamage;
        this.attackRange = source.attackRange;
        this.initiative = source.initiative;
        this.hp = source.hp;
        this.movePoints = source.movePoints;
        this.actionPoints = source.actionPoints;
        this.position = source.position;
    }

    public Unit copy() {
        return new Unit(this);
    }

    public void startTurn() {
        this.movePoints = this.maxMovePoints;
        this.actionPoints = this.maxActionPoints;
    }

    public void spendMovePoints(int cost) {
        if (cost < 0 || cost > this.movePoints) {
            throw new IllegalStateException("Insufficient move points: need " + cost + ", have " + movePoints);
        }
        this.movePoints -= cost;
    }

    public void spendActionPoint() {
        if (this.actionPoints <= 0) {
            throw new IllegalStateException("No action points remaining for unit " + id);
        }
        this.actionPoints -= 1;
        this.movePoints = 0; // Attacking concludes movement for the turn
    }

    public int applyDamage(int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Damage cannot be negative.");
        }
        int actualDamage = Math.min(this.hp, amount);
        this.hp -= actualDamage;
        return actualDamage;
    }

    public boolean isAlive() {
        return hp > 0;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Faction getFaction() {
        return faction;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public int getMovePoints() {
        return movePoints;
    }

    public int getMaxMovePoints() {
        return maxMovePoints;
    }

    public int getActionPoints() {
        return actionPoints;
    }

    public int getMaxActionPoints() {
        return maxActionPoints;
    }

    public int getAttackDamage() {
        return attackDamage;
    }

    public int getAttackRange() {
        return attackRange;
    }

    public int getInitiative() {
        return initiative;
    }

    public Coord getPosition() {
        return position;
    }

    public void setPosition(Coord position) {
        this.position = Objects.requireNonNull(position, "Position cannot be null.");
    }
}