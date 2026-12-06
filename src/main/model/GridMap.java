package main.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class GridMap {
    public static final int MIN_SIZE = 6;
    public static final int MAX_SIZE = 64;

    private final int width;
    private final int height;
    private final TileKind[][] tiles;
    private final Map<Coord, Unit> occupants = new LinkedHashMap<>();

    public GridMap(int width, int height, TileKind defaultTile) {
        if (width < MIN_SIZE || width > MAX_SIZE || height < MIN_SIZE || height > MAX_SIZE) {
            throw new IllegalArgumentException(
                    "Grid dimensions must be between " + MIN_SIZE + " and " + MAX_SIZE + ": got " + width + "x"
                            + height);
        }
        Objects.requireNonNull(defaultTile, "Default tile must not be null.");
        this.width = width;
        this.height = height;
        this.tiles = new TileKind[height][width];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                this.tiles[y][x] = defaultTile;
            }
        }
    }

    public GridMap copy() {
        GridMap clone = new GridMap(this.width, this.height, TileKind.FLOOR);
        for (int y = 0; y < height; y++) {
            System.arraycopy(this.tiles[y], 0, clone.tiles[y], 0, width);
        }
        for (Unit unit : occupants.values()) {
            if (unit.isAlive()) {
                clone.placeUnit(unit.copy());
            }
        }
        return clone;
    }

    public boolean inBounds(Coord c) {
        return c != null && c.x() >= 0 && c.x() < width && c.y() >= 0 && c.y() < height;
    }

    public void checkBounds(Coord c) {
        if (!inBounds(c)) {
            throw new IndexOutOfBoundsException("Coordinate out of bounds: " + c + " for map " + width + "x" + height);
        }
    }

    public TileKind getTile(Coord c) {
        checkBounds(c);
        return tiles[c.y()][c.x()];
    }

    public void setTile(Coord c, TileKind kind) {
        checkBounds(c);
        Objects.requireNonNull(kind, "TileKind cannot be null.");
        if (!kind.isPassable() && occupants.containsKey(c)) {
            throw new IllegalStateException("Cannot place impassable terrain under an occupied tile at " + c);
        }
        tiles[c.y()][c.x()] = kind;
    }

    public void placeUnit(Unit unit) {
        Objects.requireNonNull(unit, "Unit cannot be null.");
        Coord pos = unit.getPosition();
        checkBounds(pos);
        if (!getTile(pos).isPassable()) {
            throw new IllegalStateException("Cannot place unit on impassable tile " + getTile(pos) + " at " + pos);
        }
        if (occupants.containsKey(pos)) {
            throw new IllegalStateException("Tile " + pos + " is already occupied by " + occupants.get(pos).getId());
        }
        occupants.put(pos, unit);
    }

    public void moveUnit(Unit unit, Coord destination) {
        Objects.requireNonNull(unit, "Unit cannot be null.");
        checkBounds(destination);
        Coord origin = unit.getPosition();
        if (occupants.get(origin) != unit) {
            throw new IllegalStateException(
                    "Unit " + unit.getId() + " is not registered at its reported origin " + origin);
        }
        if (!getTile(destination).isPassable()) {
            throw new IllegalStateException("Destination " + destination + " is impassable.");
        }
        if (occupants.containsKey(destination)) {
            throw new IllegalStateException("Destination " + destination + " is already occupied.");
        }
        occupants.remove(origin);
        unit.setPosition(destination);
        occupants.put(destination, unit);
    }

    public void removeUnit(Unit unit) {
        if (unit != null) {
            occupants.remove(unit.getPosition(), unit);
        }
    }

    public Optional<Unit> getUnitAt(Coord c) {
        if (!inBounds(c)) {
            return Optional.empty();
        }
        return Optional.ofNullable(occupants.get(c));
    }

    public Optional<Unit> findUnitById(String unitId) {
        for (Unit unit : occupants.values()) {
            if (unit.getId().equals(unitId)) {
                return Optional.of(unit);
            }
        }
        return Optional.empty();
    }

    public boolean isOccupied(Coord c) {
        return inBounds(c) && occupants.containsKey(c);
    }

    public Collection<Unit> getAllUnits() {
        return Collections.unmodifiableCollection(occupants.values());
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }
}