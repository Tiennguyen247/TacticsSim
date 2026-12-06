package main.replay;

import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.TileKind;
import main.model.Unit;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class BattleReplayCodec {

    public record ReplayData(
            long seed,
            GridMap initialMap,
            List<CombatAction> actions) {
        public ReplayData {
            Objects.requireNonNull(initialMap, "initialMap must not be null.");
            Objects.requireNonNull(actions, "actions must not be null.");
            actions = List.copyOf(actions);
        }
    }

    private BattleReplayCodec() {
    }

    public static String serialize(long seed, GridMap initialMap, List<CombatAction> actions) {
        Objects.requireNonNull(initialMap, "initialMap must not be null.");
        Objects.requireNonNull(actions, "actions must not be null.");

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"version\": 1,\n");
        sb.append("  \"seed\": ").append(seed).append(",\n");
        sb.append("  \"width\": ").append(initialMap.getWidth()).append(",\n");
        sb.append("  \"height\": ").append(initialMap.getHeight()).append(",\n");

        sb.append("  \"tiles\": [\n");
        for (int y = 0; y < initialMap.getHeight(); y++) {
            sb.append("    [");
            for (int x = 0; x < initialMap.getWidth(); x++) {
                if (x > 0)
                    sb.append(", ");
                sb.append(quote(initialMap.getTile(new Coord(x, y)).name()));
            }
            sb.append("]");
            if (y < initialMap.getHeight() - 1)
                sb.append(",");
            sb.append("\n");
        }
        sb.append("  ],\n");

        sb.append("  \"units\": [\n");
        List<Unit> units = new ArrayList<>(initialMap.getAllUnits());
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            sb.append("    {")
                    .append("\"id\": ").append(quote(u.getId())).append(", ")
                    .append("\"name\": ").append(quote(u.getName())).append(", ")
                    .append("\"faction\": ").append(quote(u.getFaction().name())).append(", ")
                    .append("\"maxHp\": ").append(u.getMaxHp()).append(", ")
                    .append("\"maxMovePoints\": ").append(u.getMaxMovePoints()).append(", ")
                    .append("\"maxActionPoints\": ").append(u.getMaxActionPoints()).append(", ")
                    .append("\"attackDamage\": ").append(u.getAttackDamage()).append(", ")
                    .append("\"attackRange\": ").append(u.getAttackRange()).append(", ")
                    .append("\"initiative\": ").append(u.getInitiative()).append(", ")
                    .append("\"x\": ").append(u.getPosition().x()).append(", ")
                    .append("\"y\": ").append(u.getPosition().y())
                    .append("}");
            if (i < units.size() - 1)
                sb.append(",");
            sb.append("\n");
        }
        sb.append("  ],\n");

        sb.append("  \"actions\": [\n");
        for (int i = 0; i < actions.size(); i++) {
            CombatAction act = actions.get(i);
            sb.append("    ");
            switch (act) {
                case CombatAction.Move m -> sb.append("{\"type\": \"MOVE\", \"unitId\": ")
                        .append(quote(m.unitId()))
                        .append(", \"x\": ").append(m.destination().x())
                        .append(", \"y\": ").append(m.destination().y()).append("}");
                case CombatAction.Attack a -> sb.append("{\"type\": \"ATTACK\", \"unitId\": ")
                        .append(quote(a.unitId()))
                        .append(", \"targetUnitId\": ").append(quote(a.targetUnitId())).append("}");
                case CombatAction.EndTurn e -> sb.append("{\"type\": \"END_TURN\", \"unitId\": ")
                        .append(quote(e.unitId())).append("}");
            }
            if (i < actions.size() - 1)
                sb.append(",");
            sb.append("\n");
        }
        sb.append("  ]\n");
        sb.append("}\n");
        return sb.toString();
    }

    public static ReplayData deserialize(String json) {
        if (json == null || json.isBlank()) {
            throw new IllegalArgumentException("Replay JSON is empty.");
        }
        JsonParser parser = new JsonParser(json);
        Object rootObj = parser.parseValue();
        parser.expectEnd();

        if (!(rootObj instanceof Map<?, ?> root)) {
            throw new IllegalArgumentException("Replay JSON root must be an object.");
        }

        long seed = requireLong(root, "seed");
        int width = requireInt(root, "width");
        int height = requireInt(root, "height");
        GridMap grid = new GridMap(width, height, TileKind.FLOOR);

        Object tilesObj = root.get("tiles");
        if (!(tilesObj instanceof List<?> rows) || rows.size() != height) {
            throw new IllegalArgumentException("Replay 'tiles' must be a list of " + height + " rows.");
        }
        for (int y = 0; y < height; y++) {
            Object rowObj = rows.get(y);
            if (!(rowObj instanceof List<?> cols) || cols.size() != width) {
                throw new IllegalArgumentException("Replay tile row " + y + " must have " + width + " columns.");
            }
            for (int x = 0; x < width; x++) {
                Object cellObj = cols.get(x);
                if (!(cellObj instanceof String tileName)) {
                    throw new IllegalArgumentException("Invalid tile name at (" + x + "," + y + ").");
                }
                try {
                    grid.setTile(new Coord(x, y), TileKind.valueOf(tileName));
                } catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Unknown TileKind '" + tileName + "' at (" + x + "," + y + ").",
                            ex);
                }
            }
        }

        Object unitsObj = root.get("units");
        if (!(unitsObj instanceof List<?> unitList)) {
            throw new IllegalArgumentException("Replay 'units' must be an array.");
        }
        for (Object uObj : unitList) {
            if (!(uObj instanceof Map<?, ?> uMap)) {
                throw new IllegalArgumentException("Each unit entry must be an object.");
            }
            String id = requireString(uMap, "id");
            String name = requireString(uMap, "name");
            Faction faction = Faction.valueOf(requireString(uMap, "faction"));
            int maxHp = requireInt(uMap, "maxHp");
            int maxMp = requireInt(uMap, "maxMovePoints");
            int maxAp = requireInt(uMap, "maxActionPoints");
            int dmg = requireInt(uMap, "attackDamage");
            int range = requireInt(uMap, "attackRange");
            int init = requireInt(uMap, "initiative");
            int x = requireInt(uMap, "x");
            int y = requireInt(uMap, "y");

            Unit unit = new Unit(id, name, faction, maxHp, maxMp, maxAp, dmg, range, init, new Coord(x, y));
            grid.placeUnit(unit);
        }

        Object actionsObj = root.get("actions");
        if (!(actionsObj instanceof List<?> actionList)) {
            throw new IllegalArgumentException("Replay 'actions' must be an array.");
        }
        List<CombatAction> actions = new ArrayList<>(actionList.size());
        for (Object aObj : actionList) {
            if (!(aObj instanceof Map<?, ?> aMap)) {
                throw new IllegalArgumentException("Each action entry must be an object.");
            }
            String type = requireString(aMap, "type");
            String unitId = requireString(aMap, "unitId");
            switch (type) {
                case "MOVE" ->
                    actions.add(new CombatAction.Move(unitId, new Coord(requireInt(aMap, "x"), requireInt(aMap, "y"))));
                case "ATTACK" -> actions.add(new CombatAction.Attack(unitId, requireString(aMap, "targetUnitId")));
                case "END_TURN" -> actions.add(new CombatAction.EndTurn(unitId));
                default -> throw new IllegalArgumentException("Unsupported action type: " + type);
            }
        }

        return new ReplayData(seed, grid, Collections.unmodifiableList(actions));
    }

    private static String quote(String s) {
        StringBuilder out = new StringBuilder(s.length() + 2);
        out.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> out.append(c);
            }
        }
        out.append('"');
        return out.toString();
    }

    private static String requireString(Map<?, ?> map, String key) {
        Object val = map.get(key);
        if (!(val instanceof String s) || s.isBlank()) {
            throw new IllegalArgumentException("Missing or invalid string field '" + key + "'.");
        }
        return s;
    }

    private static int requireInt(Map<?, ?> map, String key) {
        long val = requireLong(map, key);
        if (val < Integer.MIN_VALUE || val > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Integer overflow for field '" + key + "'.");
        }
        return (int) val;
    }

    private static long requireLong(Map<?, ?> map, String key) {
        Object val = map.get(key);
        if (!(val instanceof Long l)) {
            throw new IllegalArgumentException("Missing or invalid integer field '" + key + "'.");
        }
        return l;
    }

    private static final class JsonParser {
        private final String src;
        private int pos = 0;

        JsonParser(String src) {
            this.src = src;
        }

        Object parseValue() {
            skipWhitespace();
            if (pos >= src.length()) {
                throw new IllegalArgumentException("Unexpected end of JSON input.");
            }
            char c = src.charAt(pos);
            return switch (c) {
                case '{' -> parseObject();
                case '[' -> parseArray();
                case '"' -> parseString();
                case 't' -> parseLiteral("true", Boolean.TRUE);
                case 'f' -> parseLiteral("false", Boolean.FALSE);
                case 'n' -> parseLiteral("null", null);
                default -> {
                    if (c == '-' || Character.isDigit(c)) {
                        yield parseNumber();
                    }
                    throw new IllegalArgumentException("Unexpected character '" + c + "' at position " + pos);
                }
            };
        }

        void expectEnd() {
            skipWhitespace();
            if (pos != src.length()) {
                throw new IllegalArgumentException("Trailing content after JSON root at position " + pos);
            }
        }

        private Map<String, Object> parseObject() {
            expect('{');
            skipWhitespace();
            Map<String, Object> map = new LinkedHashMap<>();
            if (peek('}')) {
                pos++;
                return map;
            }
            while (true) {
                skipWhitespace();
                String key = parseString();
                skipWhitespace();
                expect(':');
                Object value = parseValue();
                map.put(key, value);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek('}')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or '}' at position " + pos);
                }
            }
            return map;
        }

        private List<Object> parseArray() {
            expect('[');
            skipWhitespace();
            List<Object> list = new ArrayList<>();
            if (peek(']')) {
                pos++;
                return list;
            }
            while (true) {
                Object val = parseValue();
                list.add(val);
                skipWhitespace();
                if (peek(',')) {
                    pos++;
                } else if (peek(']')) {
                    pos++;
                    break;
                } else {
                    throw new IllegalArgumentException("Expected ',' or ']' at position " + pos);
                }
            }
            return list;
        }

        private String parseString() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < src.length()) {
                char c = src.charAt(pos++);
                if (c == '"') {
                    return sb.toString();
                }
                if (c == '\\') {
                    if (pos >= src.length()) {
                        throw new IllegalArgumentException("Unterminated escape sequence in JSON string.");
                    }
                    char esc = src.charAt(pos++);
                    switch (esc) {
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        case '/' -> sb.append('/');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        default -> throw new IllegalArgumentException("Invalid escape '\\" + esc + "'.");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw new IllegalArgumentException("Unterminated JSON string.");
        }

        private Long parseNumber() {
            int start = pos;
            if (src.charAt(pos) == '-') {
                pos++;
            }
            if (pos >= src.length() || !Character.isDigit(src.charAt(pos))) {
                throw new IllegalArgumentException("Invalid number at position " + start);
            }
            while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
                pos++;
            }
            try {
                return Long.parseLong(src.substring(start, pos));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid integer literal at position " + start, ex);
            }
        }

        private Object parseLiteral(String literal, Object value) {
            if (!src.startsWith(literal, pos)) {
                throw new IllegalArgumentException("Expected '" + literal + "' at position " + pos);
            }
            pos += literal.length();
            return value;
        }

        private void expect(char expected) {
            if (pos >= src.length() || src.charAt(pos) != expected) {
                throw new IllegalArgumentException("Expected '" + expected + "' at position " + pos);
            }
            pos++;
        }

        private boolean peek(char c) {
            return pos < src.length() && src.charAt(pos) == c;
        }

        private void skipWhitespace() {
            while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) {
                pos++;
            }
        }
    }
}