package com.anwar.tracker.http;

import com.anwar.tracker.json.Json;
import com.anwar.tracker.model.Models.DailyTask;
import com.anwar.tracker.model.Models.Goal;
import com.anwar.tracker.model.Models.MetricEntry;
import com.anwar.tracker.service.TrackerService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.Executors;

/**
 * REST API + static dashboard serving using only the JDK's built-in
 * com.sun.net.httpserver — no framework, no downloads.
 *
 * Routes:
 *   GET    /api/summary            dashboard summary
 *   GET    /api/streaks            streak per platform
 *   GET    /api/metrics            list metric entries
 *   POST   /api/metrics            add metric entry
 *   DELETE /api/metrics/{id}
 *   GET    /api/tasks              list tasks (?today=1 for today's only)
 *   POST   /api/tasks              add task/reminder
 *   POST   /api/tasks/{id}/done    mark task done
 *   DELETE /api/tasks/{id}
 *   GET    /api/goals              list goals
 *   POST   /api/goals              add goal
 *   PATCH  /api/goals/{id}         update goal current value
 *   DELETE /api/goals/{id}
 *   GET    /                       dashboard (web/index.html)
 */
public final class ApiServer {

    private final TrackerService service;
    private final Path webDir;

    public ApiServer(TrackerService service, Path webDir) {
        this.service = service;
        this.webDir = webDir;
    }

    public HttpServer start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", this::handleApi);
        server.createContext("/", this::handleStatic);
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
        return server;
    }

    private void handleApi(HttpExchange ex) throws IOException {
        try {
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            String query = ex.getRequestURI().getRawQuery();
            String[] parts = path.split("/"); // ["", "api", resource, id?, action?]
            String resource = parts.length > 2 ? parts[2] : "";
            String id = parts.length > 3 ? parts[3] : null;
            String action = parts.length > 4 ? parts[4] : null;

            switch (resource) {
                case "summary" -> json(ex, 200, service.summary());
                case "streaks" -> json(ex, 200, new LinkedHashMap<>(service.streaks()));
                case "metrics" -> handleMetrics(ex, method, id);
                case "tasks" -> handleTasks(ex, method, id, action, query);
                case "goals" -> handleGoals(ex, method, id);
                default -> json(ex, 404, error("Unknown endpoint: " + path));
            }
        } catch (IllegalArgumentException e) {
            json(ex, 400, error(e.getMessage()));
        } catch (Exception e) {
            json(ex, 500, error("Server error: " + e.getMessage()));
        }
    }

    private void handleMetrics(HttpExchange ex, String method, String id) throws IOException {
        if (method.equals("GET")) {
            json(ex, 200, service.metrics().stream().map(MetricEntry::toJson).toList());
        } else if (method.equals("POST")) {
            Map<String, Object> body = readBody(ex);
            MetricEntry e = service.addMetric(str(body, "platform"), str(body, "metric"),
                    num(body, "value"), str(body, "date"));
            json(ex, 201, e.toJson());
        } else if (method.equals("DELETE") && id != null) {
            json(ex, service.deleteMetric(id) ? 200 : 404, ok());
        } else {
            json(ex, 405, error("Method not allowed"));
        }
    }

    private void handleTasks(HttpExchange ex, String method, String id, String action,
                             String query) throws IOException {
        if (method.equals("GET")) {
            var list = query != null && query.contains("today=1")
                    ? service.todaysTasks() : service.tasks();
            json(ex, 200, list.stream().map(DailyTask::toJson).toList());
        } else if (method.equals("POST") && id != null && "done".equals(action)) {
            DailyTask t = service.completeTask(id);
            if (t == null) json(ex, 404, error("Task not found"));
            else json(ex, 200, t.toJson());
        } else if (method.equals("POST")) {
            Map<String, Object> body = readBody(ex);
            DailyTask t = service.addTask(str(body, "title"), str(body, "platform"),
                    str(body, "dueTime"), str(body, "date"));
            json(ex, 201, t.toJson());
        } else if (method.equals("DELETE") && id != null) {
            json(ex, service.deleteTask(id) ? 200 : 404, ok());
        } else {
            json(ex, 405, error("Method not allowed"));
        }
    }

    private void handleGoals(HttpExchange ex, String method, String id) throws IOException {
        if (method.equals("GET")) {
            json(ex, 200, service.goals().stream().map(Goal::toJson).toList());
        } else if (method.equals("POST")) {
            Map<String, Object> body = readBody(ex);
            Goal g = service.addGoal(str(body, "title"), str(body, "platform"),
                    num(body, "target"), num(body, "current"));
            json(ex, 201, g.toJson());
        } else if (method.equals("PATCH") && id != null) {
            Goal g = service.updateGoalCurrent(id, num(readBody(ex), "current"));
            if (g == null) json(ex, 404, error("Goal not found"));
            else json(ex, 200, g.toJson());
        } else if (method.equals("DELETE") && id != null) {
            json(ex, service.deleteGoal(id) ? 200 : 404, ok());
        } else {
            json(ex, 405, error("Method not allowed"));
        }
    }

    private void handleStatic(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        Path file = webDir.resolve(path.substring(1)).normalize();
        if (!file.startsWith(webDir.normalize()) || !Files.isRegularFile(file)) {
            send(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        String type = path.endsWith(".html") ? "text/html"
                : path.endsWith(".css") ? "text/css"
                : path.endsWith(".js") ? "text/javascript" : "application/octet-stream";
        send(ex, 200, type, Files.readAllBytes(file));
    }

    // ---------- helpers ----------

    private Map<String, Object> readBody(HttpExchange ex) throws IOException {
        String text = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return text.isBlank() ? Map.of() : Json.parseObject(text);
    }

    private void json(HttpExchange ex, int status, Object body) throws IOException {
        send(ex, status, "application/json",
                Json.stringify(body).getBytes(StandardCharsets.UTF_8));
    }

    private void send(HttpExchange ex, int status, String type, byte[] bytes) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static Map<String, Object> error(String msg) {
        return Map.of("error", msg);
    }

    private static Map<String, Object> ok() {
        return Map.of("ok", true);
    }

    private static String str(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v == null ? "" : String.valueOf(v);
    }

    private static double num(Map<String, Object> m, String key) {
        Object v = m.get(key);
        if (v instanceof Number n) return n.doubleValue();
        if (v instanceof String s && !s.isBlank()) return Double.parseDouble(s);
        return 0;
    }
}
