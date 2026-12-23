package com.anwar.tracker.service;

import com.anwar.tracker.model.Models.DailyTask;
import com.anwar.tracker.model.Models.Goal;
import com.anwar.tracker.model.Models.MetricEntry;
import com.anwar.tracker.repository.JsonStore;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Business logic: CRUD, streaks, and summary aggregation. */
public final class TrackerService {

    private final JsonStore store;

    public TrackerService(JsonStore store) {
        this.store = store;
    }

    private static String newId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    // ---------- metrics ----------

    public synchronized MetricEntry addMetric(String platform, String metric, double value, String date) {
        require(platform, "platform");
        require(metric, "metric");
        checkLength(platform, "platform", 80);
        checkLength(metric, "metric", 80);
        checkFinite(value, "value");
        checkDate(date);
        MetricEntry e = new MetricEntry(newId(), platform.trim(), metric.trim(), value,
                date == null || date.isBlank() ? LocalDate.now().toString() : date);
        store.metrics().add(e);
        store.save();
        return e;
    }

    public synchronized boolean deleteMetric(String id) {
        boolean removed = store.metrics().removeIf(m -> m.id().equals(id));
        if (removed) store.save();
        return removed;
    }

    public List<MetricEntry> metrics() {
        return store.metrics().stream()
                .sorted(Comparator.comparing(MetricEntry::date))
                .toList();
    }

    // ---------- tasks / reminders ----------

    public synchronized DailyTask addTask(String title, String platform, String dueTime, String date) {
        require(title, "title");
        checkLength(title, "title", 120);
        checkLength(platform, "platform", 80);
        checkTime(dueTime);
        checkDate(date);
        DailyTask t = new DailyTask(newId(), title.trim(),
                platform == null ? "" : platform.trim(),
                dueTime == null || dueTime.isBlank() ? "18:00" : dueTime,
                false,
                date == null || date.isBlank() ? LocalDate.now().toString() : date,
                "");
        store.tasks().add(t);
        store.save();
        return t;
    }

    public synchronized DailyTask completeTask(String id) {
        for (int i = 0; i < store.tasks().size(); i++) {
            DailyTask t = store.tasks().get(i);
            if (t.id().equals(id)) {
                DailyTask done = t.markDone(LocalDate.now().toString());
                store.tasks().set(i, done);
                store.save();
                return done;
            }
        }
        return null;
    }

    public synchronized boolean deleteTask(String id) {
        boolean removed = store.tasks().removeIf(t -> t.id().equals(id));
        if (removed) store.save();
        return removed;
    }

    public List<DailyTask> tasks() {
        return store.tasks().stream()
                .sorted(Comparator.comparing(DailyTask::date).thenComparing(DailyTask::dueTime))
                .toList();
    }

    public List<DailyTask> todaysTasks() {
        String today = LocalDate.now().toString();
        return tasks().stream().filter(t -> t.date().equals(today)).toList();
    }

    /**
     * Current streak per platform: consecutive days ending today (or yesterday,
     * so an unfinished today does not break the streak) with at least one
     * completed task on that platform.
     */
    public Map<String, Integer> streaks() {
        Map<String, Set<LocalDate>> doneDays = new HashMap<>();
        for (DailyTask t : store.tasks()) {
            if (t.done() && t.doneDate() != null && !t.doneDate().isBlank()) {
                doneDays.computeIfAbsent(t.platform(), k -> new HashSet<>())
                        .add(LocalDate.parse(t.doneDate()));
            }
        }
        Map<String, Integer> result = new LinkedHashMap<>();
        LocalDate today = LocalDate.now();
        for (Map.Entry<String, Set<LocalDate>> e : doneDays.entrySet()) {
            result.put(e.getKey(), streakLength(e.getValue(), today));
        }
        return result;
    }

    /** Pure streak calculation, unit-tested directly. */
    public static int streakLength(Set<LocalDate> doneDays, LocalDate today) {
        LocalDate cursor = doneDays.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (doneDays.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    // ---------- goals ----------

    public synchronized Goal addGoal(String title, String platform, double target, double current) {
        require(title, "title");
        checkLength(title, "title", 120);
        checkLength(platform, "platform", 80);
        checkFinite(target, "target");
        checkFinite(current, "current");
        Goal g = new Goal(newId(), title.trim(), platform == null ? "" : platform.trim(), target, current);
        store.goals().add(g);
        store.save();
        return g;
    }

    public synchronized Goal updateGoalCurrent(String id, double current) {
        checkFinite(current, "current");
        for (int i = 0; i < store.goals().size(); i++) {
            Goal g = store.goals().get(i);
            if (g.id().equals(id)) {
                Goal updated = new Goal(g.id(), g.title(), g.platform(), g.target(), current);
                store.goals().set(i, updated);
                store.save();
                return updated;
            }
        }
        return null;
    }

    public synchronized boolean deleteGoal(String id) {
        boolean removed = store.goals().removeIf(g -> g.id().equals(id));
        if (removed) store.save();
        return removed;
    }

    public List<Goal> goals() {
        return List.copyOf(store.goals());
    }

    // ---------- summary ----------

    /**
     * Latest value per platform+metric, total tasks done today/pending,
     * streaks, and goal progress — everything the dashboard header needs.
     */
    public Map<String, Object> summary() {
        Map<String, MetricEntry> latest = new LinkedHashMap<>();
        for (MetricEntry m : metrics()) {
            latest.put(m.platform() + "|" + m.metric(), m); // sorted by date, last wins
        }
        List<Object> latestList = new ArrayList<>();
        for (MetricEntry m : latest.values()) latestList.add(m.toJson());

        String today = LocalDate.now().toString();
        long doneToday = store.tasks().stream()
                .filter(t -> t.done() && today.equals(t.doneDate())).count();
        long pendingToday = todaysTasks().stream().filter(t -> !t.done()).count();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("date", today);
        out.put("note", store.metaNote());
        out.put("latestMetrics", latestList);
        out.put("tasksDoneToday", doneToday);
        out.put("tasksPendingToday", pendingToday);
        out.put("streaks", new LinkedHashMap<>(streaks()));
        out.put("goals", goals().stream().map(Goal::toJson).toList());
        return out;
    }

    private static void checkLength(String value, String field, int max) {
        if (value != null && value.trim().length() > max) {
            throw new IllegalArgumentException(field + " is too long (max " + max + " characters)");
        }
    }

    private static void checkFinite(double value, String field) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException(field + " must be a finite number");
        }
    }

    private static void checkDate(String date) {
        if (date == null || date.isBlank()) return;
        try {
            LocalDate.parse(date.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("date must look like 2026-12-23");
        }
    }

    private static void checkTime(String time) {
        if (time == null || time.isBlank()) return;
        try {
            LocalTime.parse(time.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("dueTime must look like 18:07");
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
    }
}
