package main.model;

public record Coord(int x, int y) {

    public int manhattanDistance(Coord other) {
        if (other == null) {
            throw new IllegalArgumentException("Target coordinate cannot be null.");
        }
        return Math.abs(this.x - other.x) + Math.abs(this.y - other.y);
    }

    public boolean isOrthogonallyAdjacent(Coord other) {
        return manhattanDistance(other) == 1;
    }

    @Override
    public String toString() {
        return "(" + x + "," + y + ")";
    }
}