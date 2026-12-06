package main.model;

public enum Faction {
    PLAYER,
    ENEMY;

    public boolean isHostileTo(Faction other) {
        return other != null && this != other;
    }
}