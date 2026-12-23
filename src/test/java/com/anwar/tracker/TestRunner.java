package com.anwar.tracker;

import com.anwar.tracker.json.Json;
import com.anwar.tracker.model.Models.Goal;
import com.anwar.tracker.repository.JsonStore;
import com.anwar.tracker.service.TrackerService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Dependency-free test runner (no JUnit download needed).
 * Run: java -cp out com.anwar.tracker.TestRunner
 * Exits non-zero if any test fails.
 */
public final class TestRunner {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        testStreakConsecutiveDays();
        testStreakUnfinishedTodayKeepsStreak();
        testStreakBroken();
        testGoalProgress();
        testGoalProgressClamped();
        testSummaryAggregation();
        testJsonRoundTrip();

        System.out.println();
        System.out.println("Java tests: " + passed + " passed, " + failed + " failed");
        if (failed > 0) System.exit(1);
    }

    private static void testStreakConsecutiveDays() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        Set<LocalDate> days = Set.of(today, today.minusDays(1), today.minusDays(2), today.minusDays(4));
        check("streak counts consecutive days ending today",
                TrackerService.streakLength(days, today) == 3);
    }

    private static void testStreakUnfinishedTodayKeepsStreak() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        Set<LocalDate> days = Set.of(today.minusDays(1), today.minusDays(2));
        check("streak survives an unfinished today",
                TrackerService.streakLength(days, today) == 2);
    }

    private static void testStreakBroken() {
        LocalDate today = LocalDate.of(2026, 12, 22);
        check("streak is 0 after a missed day",
                TrackerService.streakLength(Set.of(today.minusDays(3)), today) == 0);
        check("streak is 0 with no completions",
                TrackerService.streakLength(Set.of(), today) == 0);
    }

    private static void testGoalProgress() {
        Goal g = new Goal("g1", "Subscribers", "YouTube", 1000, 250);
        check("goal progress 250/1000 = 25%", g.progressPercent() == 25.0);
    }

    private static void testGoalProgressClamped() {
        check("goal progress clamps at 100%",
                new Goal("g2", "x", "y", 10, 50).progressPercent() == 100.0);
        check("goal progress with zero target is 0%",
                new Goal("g3", "x", "y", 0, 5).progressPercent() == 0.0);
    }

    @SuppressWarnings("unchecked")
    private static void testSummaryAggregation() throws Exception {
        Path dir = Files.createTempDirectory("tracker-test");
        JsonStore store = new JsonStore(dir.resolve("tracker.json"), null);
        TrackerService service = new TrackerService(store);

        service.addMetric("YouTube", "subscribers", 1, "2026-12-20");
        service.addMetric("YouTube", "subscribers", 5, "2026-12-22");
        service.addMetric("LinkedIn", "posts", 2, "2026-12-22");
        service.addGoal("1,000 subscribers", "YouTube", 1000, 5);
        var task = service.addTask("Upload Short", "YouTube", "18:00", LocalDate.now().toString());
        service.completeTask(task.id());

        Map<String, Object> summary = service.summary();
        List<Object> latest = (List<Object>) summary.get("latestMetrics");
        check("summary keeps one latest entry per platform+metric", latest.size() == 2);

        double subs = latest.stream()
                .map(o -> (Map<String, Object>) o)
                .filter(m -> "subscribers".equals(m.get("metric")))
                .mapToDouble(m -> ((Number) m.get("value")).doubleValue())
                .findFirst().orElse(-1);
        check("summary latest subscribers value wins (5, not 1)", subs == 5.0);
        check("summary counts task done today",
                ((Number) summary.get("tasksDoneToday")).longValue() == 1);
        Map<String, Object> streaks = (Map<String, Object>) summary.get("streaks");
        check("summary streak for YouTube is 1",
                ((Number) streaks.get("YouTube")).intValue() == 1);

        // Persistence: a fresh store over the same file sees the same data.
        TrackerService reloaded = new TrackerService(new JsonStore(dir.resolve("tracker.json"), null));
        check("data persists to JSON file and reloads",
                reloaded.metrics().size() == 3 && reloaded.goals().size() == 1);
    }

    private static void testJsonRoundTrip() {
        Map<String, Object> original = Map.of(
                "name", "Twist\"Wala\nDaily",
                "views", 1379.0,
                "ratio", 0.5,
                "done", true,
                "tags", List.of("java", "python"));
        Map<String, Object> parsed = Json.parseObject(Json.stringify(original));
        check("JSON round-trip preserves strings/numbers/booleans/arrays",
                parsed.get("name").equals("Twist\"Wala\nDaily")
                        && ((Number) parsed.get("views")).doubleValue() == 1379.0
                        && Boolean.TRUE.equals(parsed.get("done"))
                        && ((List<?>) parsed.get("tags")).size() == 2);
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("PASS  " + name);
        } else {
            failed++;
            System.out.println("FAIL  " + name);
        }
    }
}
