package com.anwar.tracker.repository;

import com.anwar.tracker.json.Json;
import com.anwar.tracker.model.Models.DailyTask;
import com.anwar.tracker.model.Models.Goal;
import com.anwar.tracker.model.Models.MetricEntry;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON-file persistence. On first run, if the data file does not exist but a
 * seed file does, the seed is copied so the dashboard starts with real data.
 */
public final class JsonStore {

    private final Path file;
    private final List<MetricEntry> metrics = new ArrayList<>();
    private final List<DailyTask> tasks = new ArrayList<>();
    private final List<Goal> goals = new ArrayList<>();
    private String metaNote = "";

    public JsonStore(Path file, Path seedFile) {
        this.file = file;
        try {
            if (!Files.exists(file) && seedFile != null && Files.exists(seedFile)) {
                Files.createDirectories(file.toAbsolutePath().getParent());
                Files.copy(seedFile, file);
            }
            if (Files.exists(file)) load();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private void load() throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.isBlank()) return;
        Map<String, Object> root = Json.parseObject(text);
        Object meta = root.get("meta");
        if (meta instanceof Map<?, ?> mm && mm.get("note") != null) {
            metaNote = String.valueOf(mm.get("note"));
        }
        for (Object o : list(root, "metrics")) metrics.add(MetricEntry.fromJson((Map<String, Object>) o));
        for (Object o : list(root, "tasks")) tasks.add(DailyTask.fromJson((Map<String, Object>) o));
        for (Object o : list(root, "goals")) goals.add(Goal.fromJson((Map<String, Object>) o));
    }

    private static List<Object> list(Map<String, Object> root, String key) {
        Object v = root.get(key);
        return v instanceof List<?> l ? new ArrayList<>(l) : List.of();
    }

    public synchronized void save() {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("note", metaNote);
        root.put("meta", meta);
        root.put("metrics", metrics.stream().map(MetricEntry::toJson).toList());
        root.put("tasks", tasks.stream().map(DailyTask::toJson).toList());
        root.put("goals", goals.stream().map(Goal::toJson).toList());
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.writeString(file, Json.stringify(root), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public List<MetricEntry> metrics() { return metrics; }
    public List<DailyTask> tasks() { return tasks; }
    public List<Goal> goals() { return goals; }
    public String metaNote() { return metaNote; }
}
