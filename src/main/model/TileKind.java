package main.model;

public enum TileKind {
    VOID(false, Integer.MAX_VALUE, true, 0),
    WALL(false, Integer.MAX_VALUE, true, 0),
    FLOOR(true, 1, false, 0),
    COVER_HALF(true, 1, false, 0),
    COVER_FULL(false, Integer.MAX_VALUE, true, 0),
    HAZARD(true, 2, false, 3),
    SPAWN_A(true, 1, false, 0),
    SPAWN_B(true, 1, false, 0);

    private final boolean passable;
    private final int moveCost;
    private final boolean blocksSight;
    private final int hazardDamage;

    TileKind(boolean passable, int moveCost, boolean blocksSight, int hazardDamage) {
        this.passable = passable;
        this.moveCost = moveCost;
        this.blocksSight = blocksSight;
        this.hazardDamage = hazardDamage;
    }

    public boolean isPassable() {
        return passable;
    }

    public int getMoveCost() {
        return moveCost;
    }

    public boolean blocksSight() {
        return blocksSight;
    }

    public int getHazardDamage() {
        return hazardDamage;
    }
}