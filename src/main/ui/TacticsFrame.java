package main.ui;

import main.combat.BattleEngine;
import main.combat.TacticalAi;
import main.model.CombatAction;
import main.model.Coord;
import main.model.Faction;
import main.model.GridMap;
import main.model.Unit;
import main.replay.BattleReplayCodec;
import main.replay.EncounterGenerator;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.Random;

public final class TacticsFrame extends JFrame {

    private final JSpinner widthSpinner = new JSpinner(
            new SpinnerNumberModel(12, GridMap.MIN_SIZE, GridMap.MAX_SIZE, 1));
    private final JSpinner heightSpinner = new JSpinner(
            new SpinnerNumberModel(10, GridMap.MIN_SIZE, GridMap.MAX_SIZE, 1));
    private final JTextField seedField = new JTextField("20261206", 12);

    private final JButton newSeededBtn = new JButton("New Seeded");
    private final JButton randomEncBtn = new JButton("Random");
    private final JButton endTurnBtn = new JButton("End Turn");
    private final JButton saveReplayBtn = new JButton("Save Replay");
    private final JButton loadReplayBtn = new JButton("Load Replay");
    private final JButton stepReplayBtn = new JButton("Step Replay");

    private final JLabel turnStatusLabel = new JLabel("Initializing...");
    private final JLabel hoverLabel = new JLabel("Hover a tile or unit for details.");
    private final JLabel feedbackLabel = new JLabel("Ready.");
    private final JTextArea turnQueueArea = new JTextArea(6, 28);
    private final JTextArea combatLogArea = new JTextArea(18, 28);

    private final TacticsCanvas canvas;
    private final Timer aiTimer;
    private final Timer replayTimer;
    private final Random random = new Random();

    private BattleEngine engine;
    private BattleReplayCodec.ReplayData loadedReplay = null;
    private int replayStepIndex = 0;
    private boolean replayMode = false;

    public TacticsFrame() {
        super("TacticsSim — Turn-Based Tactical Grid Combat Engine");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));

        canvas = new TacticsCanvas(this::handleTileClick, hoverLabel::setText);
        JScrollPane boardScroll = new JScrollPane(canvas);
        boardScroll.setBorder(BorderFactory.createLineBorder(new Color(51, 65, 85)));
        add(boardScroll, BorderLayout.CENTER);

        add(buildTopToolbar(), BorderLayout.NORTH);
        add(buildRightSidebar(), BorderLayout.EAST);
        add(buildBottomStatusBar(), BorderLayout.SOUTH);

        aiTimer = new Timer(260, e -> stepEnemyAi());
        replayTimer = new Timer(450, e -> stepReplayOnce());

        wireEvents();
        startNewEncounter(parseSeedOrDefault(seedField.getText(), 20261206L));

        setMinimumSize(new Dimension(1024, 680));
        setSize(1220, 760);
        setLocationRelativeTo(null);
    }

    private JPanel buildTopToolbar() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        panel.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(51, 65, 85)));

        panel.add(new JLabel("W:"));
        panel.add(widthSpinner);
        panel.add(new JLabel("H:"));
        panel.add(heightSpinner);
        panel.add(new JLabel("Seed:"));
        panel.add(seedField);

        panel.add(newSeededBtn);
        panel.add(randomEncBtn);
        panel.add(endTurnBtn);
        panel.add(saveReplayBtn);
        panel.add(loadReplayBtn);
        panel.add(stepReplayBtn);

        stepReplayBtn.setEnabled(false);
        return panel;
    }

    private JPanel buildRightSidebar() {
        JPanel side = new JPanel();
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        side.setPreferredSize(new Dimension(340, 0));
        side.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8));

        turnQueueArea.setEditable(false);
        turnQueueArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        turnQueueArea.setBackground(new Color(15, 23, 42));
        turnQueueArea.setForeground(new Color(226, 232, 240));
        JScrollPane queueScroll = new JScrollPane(turnQueueArea);
        queueScroll.setBorder(BorderFactory.createTitledBorder("Initiative & Units"));
        queueScroll.setPreferredSize(new Dimension(330, 160));

        combatLogArea.setEditable(false);
        combatLogArea.setLineWrap(true);
        combatLogArea.setWrapStyleWord(true);
        combatLogArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        combatLogArea.setBackground(new Color(15, 23, 42));
        combatLogArea.setForeground(new Color(203, 213, 225));
        JScrollPane logScroll = new JScrollPane(combatLogArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Combat Log"));

        side.add(queueScroll);
        side.add(logScroll);
        return side;
    }

    private JPanel buildBottomStatusBar() {
        JPanel bottom = new JPanel(new BorderLayout(8, 4));
        bottom.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(51, 65, 85)),
                BorderFactory.createEmptyBorder(6, 10, 6, 10)));

        turnStatusLabel.setFont(new Font("SansSerif", Font.BOLD, 13));
        hoverLabel.setFont(new Font("SansSerif", Font.PLAIN, 12));
        feedbackLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.add(turnStatusLabel, BorderLayout.WEST);
        topRow.add(feedbackLabel, BorderLayout.EAST);

        bottom.add(topRow, BorderLayout.NORTH);
        bottom.add(hoverLabel, BorderLayout.SOUTH);
        return bottom;
    }

    private void wireEvents() {
        newSeededBtn.addActionListener(e -> {
            long seed = parseSeedOrDefault(seedField.getText(), 20261206L);
            seedField.setText(Long.toString(seed));
            startNewEncounter(seed);
        });

        randomEncBtn.addActionListener(e -> {
            long seed = Math.abs(random.nextLong() % 1_000_000_000L) + 1L;
            seedField.setText(Long.toString(seed));
            startNewEncounter(seed);
        });

        endTurnBtn.addActionListener(e -> {
            if (replayMode || engine == null)
                return;
            engine.getActiveUnit().ifPresent(active -> {
                if (active.getFaction() == Faction.PLAYER) {
                    applyEngineAction(new CombatAction.EndTurn(active.getId()));
                }
            });
        });

        saveReplayBtn.addActionListener(e -> saveReplay());
        loadReplayBtn.addActionListener(e -> loadReplay());
        stepReplayBtn.addActionListener(e -> stepReplayOnce());
    }

    private void startNewEncounter(long seed) {
        aiTimer.stop();
        replayTimer.stop();
        replayMode = false;
        loadedReplay = null;
        replayStepIndex = 0;
        stepReplayBtn.setEnabled(false);

        int w = (Integer) widthSpinner.getValue();
        int h = (Integer) heightSpinner.getValue();
        if (w < GridMap.MIN_SIZE || w > GridMap.MAX_SIZE || h < GridMap.MIN_SIZE || h > GridMap.MAX_SIZE) {
            showError("Grid width and height must be between " + GridMap.MIN_SIZE + " and " + GridMap.MAX_SIZE + ".");
            return;
        }

        GridMap generated = EncounterGenerator.generate(seed, w, h);
        this.engine = new BattleEngine(seed, generated);
        canvas.bindEngine(this.engine, false);
        feedbackLabel.setText("Encounter #" + seed + " (" + w + "x" + h + ") started.");
        refreshUi();
        maybeScheduleAiTurn();
    }

    private void handleTileClick(Coord clicked) {
        if (replayMode || engine == null || engine.getOutcome() != BattleEngine.BattleOutcome.IN_PROGRESS) {
            return;
        }
        Optional<Unit> activeOpt = engine.getActiveUnit();
        if (activeOpt.isEmpty() || activeOpt.get().getFaction() != Faction.PLAYER) {
            return;
        }

        Unit active = activeOpt.get();
        Optional<Unit> clickedUnit = engine.getMap().getUnitAt(clicked);

        if (clickedUnit.isPresent() && canvas.getAttackableTargetIds().contains(clickedUnit.get().getId())) {
            applyEngineAction(new CombatAction.Attack(active.getId(), clickedUnit.get().getId()));
            return;
        }

        if (canvas.getReachableTiles().containsKey(clicked)) {
            applyEngineAction(new CombatAction.Move(active.getId(), clicked));
            return;
        }

        feedbackLabel.setText("Select a highlighted blue tile to move or red target to attack.");
    }

    private void applyEngineAction(CombatAction action) {
        BattleEngine.ActionResult res = engine.submitAction(action);
        feedbackLabel.setText(res.message());
        refreshUi();
        maybeScheduleAiTurn();
    }

    private void maybeScheduleAiTurn() {
        if (replayMode || engine == null || engine.getOutcome() != BattleEngine.BattleOutcome.IN_PROGRESS) {
            aiTimer.stop();
            canvas.setInputLocked(true);
            endTurnBtn.setEnabled(false);
            return;
        }

        Optional<Unit> activeOpt = engine.getActiveUnit();
        if (activeOpt.isPresent() && activeOpt.get().getFaction() == Faction.ENEMY) {
            canvas.setInputLocked(true);
            endTurnBtn.setEnabled(false);
            if (!aiTimer.isRunning()) {
                aiTimer.start();
            }
        } else {
            aiTimer.stop();
            canvas.setInputLocked(false);
            endTurnBtn.setEnabled(activeOpt.isPresent());
        }
    }

    private void stepEnemyAi() {
        if (engine == null || engine.getOutcome() != BattleEngine.BattleOutcome.IN_PROGRESS) {
            aiTimer.stop();
            refreshUi();
            return;
        }
        Optional<Unit> activeOpt = engine.getActiveUnit();
        if (activeOpt.isEmpty() || activeOpt.get().getFaction() != Faction.ENEMY) {
            aiTimer.stop();
            maybeScheduleAiTurn();
            refreshUi();
            return;
        }

        Unit enemy = activeOpt.get();
        CombatAction aiChoice = TacticalAi.chooseAction(engine.getMap(), enemy);
        BattleEngine.ActionResult res = engine.submitAction(aiChoice);
        feedbackLabel.setText("[AI] " + res.message());
        refreshUi();

        if (engine.getOutcome() != BattleEngine.BattleOutcome.IN_PROGRESS) {
            aiTimer.stop();
            canvas.setInputLocked(true);
            endTurnBtn.setEnabled(false);
        } else {
            Optional<Unit> nextActive = engine.getActiveUnit();
            if (nextActive.isEmpty() || nextActive.get().getFaction() != Faction.ENEMY) {
                aiTimer.stop();
                canvas.setInputLocked(false);
                endTurnBtn.setEnabled(true);
            }
        }
    }

    private void saveReplay() {
        if (engine == null)
            return;
        File defaultDir = new File("replays");
        if (!defaultDir.exists()) {
            defaultDir.mkdirs();
        }
        JFileChooser chooser = new JFileChooser(defaultDir);
        chooser.setFileFilter(new FileNameExtensionFilter("JSON Replay (*.json)", "json"));
        chooser.setSelectedFile(new File(defaultDir, "replay-seed-" + engine.getSeed() + ".json"));

        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File target = chooser.getSelectedFile();
            if (!target.getName().toLowerCase().endsWith(".json")) {
                target = new File(target.getParentFile(), target.getName() + ".json");
            }
            try {
                String json = BattleReplayCodec.serialize(engine.getSeed(), engine.getInitialMap(),
                        engine.getRecordedActions());
                Files.writeString(target.toPath(), json, StandardCharsets.UTF_8);
                feedbackLabel.setText("Saved replay to " + target.getName());
            } catch (Exception ex) {
                showError("Failed to save replay: " + ex.getMessage());
            }
        }
    }

    private void loadReplay() {
        aiTimer.stop();
        replayTimer.stop();

        File defaultDir = new File("replays");
        JFileChooser chooser = new JFileChooser(defaultDir.exists() ? defaultDir : new File("."));
        chooser.setFileFilter(new FileNameExtensionFilter("JSON Replay (*.json)", "json"));

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            try {
                String json = Files.readString(file.toPath(), StandardCharsets.UTF_8);
                loadedReplay = BattleReplayCodec.deserialize(json);
                replayMode = true;
                replayStepIndex = 0;

                engine = new BattleEngine(loadedReplay.seed(), loadedReplay.initialMap());
                canvas.bindEngine(engine, true);
                endTurnBtn.setEnabled(false);
                stepReplayBtn.setEnabled(!loadedReplay.actions().isEmpty());
                feedbackLabel
                        .setText("Loaded replay (" + loadedReplay.actions().size() + " actions). Use 'Step Replay'.");
                refreshUi();
            } catch (Exception ex) {
                replayMode = false;
                loadedReplay = null;
                stepReplayBtn.setEnabled(false);
                showError("Invalid replay file: " + ex.getMessage());
            }
        }
    }

    private void stepReplayOnce() {
        if (!replayMode || loadedReplay == null || engine == null) {
            stepReplayBtn.setEnabled(false);
            return;
        }
        List<CombatAction> actions = loadedReplay.actions();
        if (replayStepIndex >= actions.size()) {
            stepReplayBtn.setEnabled(false);
            feedbackLabel.setText("Replay complete (" + actions.size() + "/" + actions.size() + " actions).");
            refreshUi();
            return;
        }

        CombatAction nextAction = actions.get(replayStepIndex++);
        BattleEngine.ActionResult res = engine.submitAction(nextAction);
        feedbackLabel.setText("Replay step " + replayStepIndex + "/" + actions.size() + ": " + res.message());
        stepReplayBtn.setEnabled(replayStepIndex < actions.size());
        refreshUi();
    }

    private void refreshUi() {
        if (engine == null)
            return;
        canvas.recomputeHighlights();
        canvas.repaint();

        BattleEngine.BattleOutcome outcome = engine.getOutcome();
        if (outcome != BattleEngine.BattleOutcome.IN_PROGRESS) {
            turnStatusLabel.setText("Round " + engine.getRoundNumber() + " — " + outcome);
        } else {
            String activeText = engine.getActiveUnit()
                    .map(u -> u.getName() + " [" + u.getFaction() + "] | HP " + u.getHp() + "/" + u.getMaxHp()
                            + " | MP " + u.getMovePoints() + " | AP " + u.getActionPoints())
                    .orElse("None");
            turnStatusLabel.setText("Round " + engine.getRoundNumber() + " | Active: " + activeText);
        }

        StringBuilder queueSb = new StringBuilder();
        Unit activeUnit = engine.getActiveUnit().orElse(null);
        for (Unit u : engine.getTurnOrder()) {
            if (!u.isAlive())
                continue;
            String marker = (activeUnit != null && activeUnit.getId().equals(u.getId())) ? ">> " : "   ";
            queueSb.append(marker)
                    .append(u.getId().toUpperCase())
                    .append(" ")
                    .append(u.getName())
                    .append(" [").append(u.getFaction().name().charAt(0)).append("]")
                    .append(" HP:").append(u.getHp()).append("/").append(u.getMaxHp())
                    .append(" INIT:").append(u.getInitiative())
                    .append("\n");
        }
        turnQueueArea.setText(queueSb.toString());

        StringBuilder logSb = new StringBuilder();
        for (String line : engine.getCombatLog()) {
            logSb.append(line).append("\n");
        }
        combatLogArea.setText(logSb.toString());
        combatLogArea.setCaretPosition(combatLogArea.getDocument().getLength());
    }

    private void showError(String message) {
        feedbackLabel.setText(message);
        JOptionPane.showMessageDialog(this, message, "TacticsSim Notice", JOptionPane.WARNING_MESSAGE);
    }

    private static long parseSeedOrDefault(String raw, long fallback) {
        if (raw == null || raw.isBlank())
            return fallback;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            TacticsFrame frame = new TacticsFrame();
            frame.setVisible(true);
        });
    }
}