package main.ui;

import main.combat.AStarPathfinder;
import main.combat.BattleEngine;
import main.combat.CombatResolver;
import main.combat.ReachabilityFinder;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import javax.swing.JPanel;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

public final class TacticsCanvas extends JPanel {

    private static final int MIN_TILE_PX = 24;
    private static final int PREFERRED_TILE_PX = 48;

    private BattleEngine engine;
    private boolean inputLocked = false;
    private Coord hoveredCoord = null;
    private Map<Coord, Integer> reachableTiles = Collections.emptyMap();
    private Set<String> attackableTargetIds = Collections.emptySet();
    private List<Coord> hoveredPath = Collections.emptyList();

    private final Consumer<Coord> onTileClicked;
    private final Consumer<String> onHoverChanged;

    public TacticsCanvas(Consumer<Coord> onTileClicked, Consumer<String> onHoverChanged) {
        this.onTileClicked = onTileClicked;
        this.onHoverChanged = onHoverChanged;

        setBackground(new Color(22, 26, 33));
        setOpaque(true);

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateHover(pixelToCoord(e.getX(), e.getY()));
            }
        });

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getButton() != MouseEvent.BUTTON1 || inputLocked || engine == null) {
                    return;
                }
                Coord clicked = pixelToCoord(e.getX(), e.getY());
                if (clicked != null && onTileClicked != null) {
                    onTileClicked.accept(clicked);
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                updateHover(null);
            }
        });
    }

    public void bindEngine(BattleEngine engine, boolean inputLocked) {
        this.engine = engine;
        this.inputLocked = inputLocked;
        recomputeHighlights();
        if (engine != null) {
            int w = Math.max(360, engine.getMap().getWidth() * PREFERRED_TILE_PX);
            int h = Math.max(360, engine.getMap().getHeight() * PREFERRED_TILE_PX);
            setPreferredSize(new Dimension(w, h));
        }
        revalidate();
        repaint();
    }

    public void setInputLocked(boolean inputLocked) {
        this.inputLocked = inputLocked;
        recomputeHighlights();
        repaint();
    }

    public Map<Coord, Integer> getReachableTiles() {
        return reachableTiles;
    }

    public Set<String> getAttackableTargetIds() {
        return attackableTargetIds;
    }

    public void recomputeHighlights() {
        reachableTiles = Collections.emptyMap();
        attackableTargetIds = Collections.emptySet();
        hoveredPath = Collections.emptyList();

        if (engine == null || inputLocked || engine.getOutcome() != BattleEngine.BattleOutcome.IN_PROGRESS) {
            return;
        }

        Optional<Unit> activeOpt = engine.getActiveUnit();
        if (activeOpt.isEmpty()) {
            return;
        }

        Unit active = activeOpt.get();
        if (active.getFaction() != Faction.PLAYER) {
            return;
        }

        GridMap map = engine.getMap();
        if (active.getMovePoints() > 0) {
            reachableTiles = ReachabilityFinder.findReachable(map, active);
        }

        if (active.getActionPoints() > 0) {
            Set<String> targets = new HashSet<>();
            for (Unit u : map.getAllUnits()) {
                if (u.isAlive() && active.getFaction().isHostileTo(u.getFaction())) {
                    if (CombatResolver.previewAttack(map, active, u).valid()) {
                        targets.add(u.getId());
                    }
                }
            }
            attackableTargetIds = targets;
        }

        updateHoveredPath(active);
    }

    private void updateHover(Coord coord) {
        if (coord == null ? hoveredCoord == null : coord.equals(hoveredCoord)) {
            return;
        }
        hoveredCoord = coord;
        if (engine != null) {
            engine.getActiveUnit().ifPresent(this::updateHoveredPath);
        }
        publishHoverSummary();
        repaint();
    }

    private void updateHoveredPath(Unit active) {
        hoveredPath = Collections.emptyList();
        if (engine == null || hoveredCoord == null || inputLocked) {
            return;
        }
        if (reachableTiles.containsKey(hoveredCoord)) {
            hoveredPath = AStarPathfinder.findPath(engine.getMap(), active.getPosition(), hoveredCoord);
        }
    }

    private void publishHoverSummary() {
        if (onHoverChanged == null) {
            return;
        }
        if (engine == null || hoveredCoord == null || !engine.getMap().inBounds(hoveredCoord)) {
            onHoverChanged.accept("Hover a tile or unit for details.");
            return;
        }

        GridMap map = engine.getMap();
        TileKind tile = map.getTile(hoveredCoord);
        StringBuilder sb = new StringBuilder();
        sb.append("Tile ").append(hoveredCoord).append(" [").append(tile.name()).append("]");
        if (tile == TileKind.HAZARD) {
            sb.append(" (Cost ").append(tile.getMoveCost()).append(" MP, ").append(tile.getHazardDamage())
                    .append(" EOT DMG)");
        } else if (tile.isPassable()) {
            sb.append(" (Cost ").append(tile.getMoveCost()).append(" MP)");
        } else {
            sb.append(" (Impassable").append(tile.blocksSight() ? ", Blocks LOS" : "").append(")");
        }

        if (reachableTiles.containsKey(hoveredCoord)) {
            sb.append(" • Reachable: ").append(reachableTiles.get(hoveredCoord)).append(" MP");
        }

        map.getUnitAt(hoveredCoord).ifPresent(u -> {
            sb.append(" | ").append(u.getFaction()).append(" ").append(u.getName())
                    .append(" HP ").append(u.getHp()).append("/").append(u.getMaxHp())
                    .append(" | ATK ").append(u.getAttackDamage())
                    .append(" RNG ").append(u.getAttackRange())
                    .append(" | MP ").append(u.getMovePoints()).append("/").append(u.getMaxMovePoints())
                    .append(" AP ").append(u.getActionPoints());

            engine.getActiveUnit().ifPresent(active -> {
                if (active != u && active.getFaction().isHostileTo(u.getFaction())) {
                    CombatResolver.AttackPreview preview = CombatResolver.previewAttack(map, active, u);
                    if (preview.valid()) {
                        sb.append(" | Est. DMG: ").append(preview.finalDamage())
                                .append(preview.hasHalfCover() ? " (Half Cover)" : "");
                    }
                }
            });
        });

        onHoverChanged.accept(sb.toString());
    }

    private int computeTileSize() {
        if (engine == null) {
            return PREFERRED_TILE_PX;
        }
        int cols = engine.getMap().getWidth();
        int rows = engine.getMap().getHeight();
        int availW = Math.max(120, getWidth() - 16);
        int availH = Math.max(120, getHeight() - 16);
        return Math.max(MIN_TILE_PX, Math.min(availW / cols, availH / rows));
    }

    private int boardOriginX(int tileSize) {
        if (engine == null)
            return 8;
        int totalW = engine.getMap().getWidth() * tileSize;
        return Math.max(8, (getWidth() - totalW) / 2);
    }

    private int boardOriginY(int tileSize) {
        if (engine == null)
            return 8;
        int totalH = engine.getMap().getHeight() * tileSize;
        return Math.max(8, (getHeight() - totalH) / 2);
    }

    private Coord pixelToCoord(int px, int py) {
        if (engine == null)
            return null;
        int tileSize = computeTileSize();
        int ox = boardOriginX(tileSize);
        int oy = boardOriginY(tileSize);
        if (px < ox || py < oy)
            return null;
        int gx = (px - ox) / tileSize;
        int gy = (py - oy) / tileSize;
        Coord c = new Coord(gx, gy);
        return engine.getMap().inBounds(c) ? c : null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        if (engine == null) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        GridMap map = engine.getMap();
        int tileSize = computeTileSize();
        int ox = boardOriginX(tileSize);
        int oy = boardOriginY(tileSize);

        Unit activeUnit = engine.getActiveUnit().orElse(null);

        // 1. Draw tiles & tactical highlights
        for (int y = 0; y < map.getHeight(); y++) {
            for (int x = 0; x < map.getWidth(); x++) {
                Coord c = new Coord(x, y);
                int tx = ox + x * tileSize;
                int ty = oy + y * tileSize;
                TileKind kind = map.getTile(c);

                g2.setColor(tileBaseColor(kind));
                g2.fillRect(tx, ty, tileSize, tileSize);

                if (kind == TileKind.COVER_HALF) {
                    g2.setColor(new Color(217, 167, 74, 150));
                    int barH = Math.max(4, tileSize / 6);
                    g2.fillRect(tx + 2, ty + tileSize - barH - 2, tileSize - 4, barH);
                } else if (kind == TileKind.HAZARD) {
                    g2.setColor(new Color(239, 68, 68, 120));
                    g2.drawLine(tx + 4, ty + 4, tx + tileSize - 4, ty + tileSize - 4);
                    g2.drawLine(tx + tileSize - 4, ty + 4, tx + 4, ty + tileSize - 4);
                }

                if (reachableTiles.containsKey(c)) {
                    g2.setColor(new Color(56, 189, 248, 95));
                    g2.fillRect(tx + 1, ty + 1, tileSize - 2, tileSize - 2);
                }

                Optional<Unit> occupant = map.getUnitAt(c);
                if (occupant.isPresent() && attackableTargetIds.contains(occupant.get().getId())) {
                    g2.setColor(new Color(248, 113, 113, 125));
                    g2.fillRect(tx + 1, ty + 1, tileSize - 2, tileSize - 2);
                }

                if (activeUnit != null && c.equals(activeUnit.getPosition())) {
                    g2.setColor(new Color(250, 204, 21, 110));
                    g2.fillRect(tx + 1, ty + 1, tileSize - 2, tileSize - 2);
                }

                g2.setColor(new Color(15, 23, 42));
                g2.drawRect(tx, ty, tileSize, tileSize);

                if (c.equals(hoveredCoord)) {
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2f));
                    g2.drawRect(tx + 1, ty + 1, tileSize - 2, tileSize - 2);
                    g2.setStroke(new BasicStroke(1f));
                }
            }
        }

        // 2. Draw hovered A* path preview
        if (!hoveredPath.isEmpty() && activeUnit != null) {
            g2.setColor(new Color(125, 211, 252, 210));
            g2.setStroke(new BasicStroke(2.5f));
            Coord prev = activeUnit.getPosition();
            for (Coord step : hoveredPath) {
                int x1 = ox + prev.x() * tileSize + tileSize / 2;
                int y1 = oy + prev.y() * tileSize + tileSize / 2;
                int x2 = ox + step.x() * tileSize + tileSize / 2;
                int y2 = oy + step.y() * tileSize + tileSize / 2;
                g2.drawLine(x1, y1, x2, y2);
                prev = step;
            }
            g2.setStroke(new BasicStroke(1f));
        }

        // 3. Draw units & HP bars
        Font labelFont = new Font("SansSerif", Font.BOLD, Math.max(10, tileSize / 4));
        g2.setFont(labelFont);
        FontMetrics fm = g2.getFontMetrics();

        for (Unit u : map.getAllUnits()) {
            if (!u.isAlive())
                continue;
            Coord pos = u.getPosition();
            int tx = ox + pos.x() * tileSize;
            int ty = oy + pos.y() * tileSize;

            int pad = Math.max(4, tileSize / 6);
            int ovalSize = Math.max(12, tileSize - pad * 2);
            int ux = tx + (tileSize - ovalSize) / 2;
            int uy = ty + (tileSize - ovalSize) / 2 + 2;

            boolean isActive = activeUnit != null && activeUnit.getId().equals(u.getId());
            boolean isTarget = attackableTargetIds.contains(u.getId());

            if (isActive) {
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
                g2.setColor(new Color(250, 204, 21));
                g2.fillOval(ux - 3, uy - 3, ovalSize + 6, ovalSize + 6);
                g2.setComposite(AlphaComposite.SrcOver);
            }

            g2.setColor(u.getFaction() == Faction.PLAYER ? new Color(37, 99, 235) : new Color(220, 38, 38));
            g2.fillOval(ux, uy, ovalSize, ovalSize);

            g2.setColor(isTarget ? new Color(254, 202, 202) : Color.WHITE);
            g2.setStroke(new BasicStroke(isTarget || isActive ? 2.2f : 1.2f));
            g2.drawOval(ux, uy, ovalSize, ovalSize);
            g2.setStroke(new BasicStroke(1f));

            String code = u.getId().toUpperCase();
            int textW = fm.stringWidth(code);
            g2.setColor(Color.WHITE);
            g2.drawString(code, tx + (tileSize - textW) / 2, uy + ovalSize / 2 + fm.getAscent() / 2 - 1);

            // HP bar along top edge of tile
            int barW = tileSize - 6;
            int barH = Math.max(3, tileSize / 10);
            int bx = tx + 3;
            int by = ty + 2;
            g2.setColor(new Color(15, 23, 42));
            g2.fillRect(bx, by, barW, barH);

            double hpRatio = Math.max(0.0, Math.min(1.0, (double) u.getHp() / u.getMaxHp()));
            g2.setColor(hpRatio > 0.4 ? new Color(34, 197, 94) : new Color(245, 158, 11));
            g2.fillRect(bx, by, (int) Math.round(barW * hpRatio), barH);
        }

        g2.dispose();
    }

    private static Color tileBaseColor(TileKind kind) {
        return switch (kind) {
            case VOID -> new Color(10, 12, 16);
            case WALL -> new Color(71, 85, 105);
            case FLOOR -> new Color(41, 48, 61);
            case COVER_HALF -> new Color(66, 63, 52);
            case COVER_FULL -> new Color(100, 116, 139);
            case HAZARD -> new Color(92, 33, 33);
            case SPAWN_A -> new Color(30, 58, 95);
            case SPAWN_B -> new Color(95, 36, 36);
        };
    }
}