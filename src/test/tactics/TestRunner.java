package test.tactics;

public final class TestRunner {
    public static void main(String[] args) {
        System.out.println("Running TacticsSim verification suite...");
        ModelTest.runAll();
        System.out.println("[PASS] ModelTest");
        CombatGeometryTest.runAll();
        System.out.println("[PASS] CombatGeometryTest");
        EngineReplayTest.runAll();
        System.out.println("[PASS] EngineReplayTest");
        CombatRulesAndReplayTest.runAll();
        System.out.println("[PASS] CombatRulesAndReplayTest");
        System.out.println("All tests passed.");
    }
}