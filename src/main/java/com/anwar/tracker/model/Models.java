package com.anwar.tracker.model;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Domain models. Dates are ISO strings (yyyy-MM-dd) for simple JSON storage. */
public final class Models {

    private Models() {}

    /** One measured number on one platform on one day, e.g. YouTube views. */
    public record MetricEntry(String id, String platform, String metric, double value, String date) {
        public Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("platform", platform);
            m.put("metric", metric);
            m.put("value", value);
            m.put("date", date);
            return m;
        }

        public static MetricEntry fromJson(Map<String, Object> m) {
            return new MetricEntry(str(m, "id"), str(m, "platform"), str(m, "metric"),
                    num(m, "value"), str(m, "date"));
        }
    }

    /** A daily reminder/task, e.g. "Upload today's Short". doneDate set when completed. */
    public record DailyTask(String id, String title, String platform, String dueTime,
                            boolean done, String date, String doneDate) {
        public DailyTask markDone(String today) {
            return new DailyTask(id, title, platform, dueTime, true, date, today);
        }

        public Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("title", title);
            m.put("platform", platform);
            m.put("dueTime", dueTime);
            m.put("done", done);
            m.put("date", date);
            m.put("doneDate", doneDate);
            return m;
        }

        public static DailyTask fromJson(Map<String, Object> m) {
            Object done = m.get("done");
            return new DailyTask(str(m, "id"), str(m, "title"), str(m, "platform"),
                    str(m, "dueTime"), Boolean.TRUE.equals(done), str(m, "date"), str(m, "doneDate"));
        }
    }

    /** A growth goal, e.g. 1,000 YouTube subscribers. */
    public record Goal(String id, String title, String platform, double target, double current) {
        /** Progress in percent, clamped to 0..100. Target <= 0 means 0%. */
        public double progressPercent() {
            if (target <= 0) return 0;
            return Math.max(0, Math.min(100, current / target * 100.0));
        }

        public Map<String, Object> toJson() {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id);
            m.put("title", title);
            m.put("platform", platform);
            m.put("target", target);
            m.put("current", current);
            m.put("progressPercent", Math.round(progressPercent() * 10.0) / 10.0);
            return m;
        }

        public static Goal fromJson(Map<String, Object> m) {
            return new Goal(str(m, "id"), str(m, "title"), str(m, "platform"),
                    num(m, "target"), num(m, "current"));
        }
    }

    public static String today() {
        return LocalDate.now().toString();
    }

    static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    static double num(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof Number n ? n.doubleValue() : 0;
    }
}
