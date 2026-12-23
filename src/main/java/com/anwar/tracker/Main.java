package com.anwar.tracker;

import com.anwar.tracker.http.ApiServer;
import com.anwar.tracker.repository.JsonStore;
import com.anwar.tracker.service.TrackerService;

import java.nio.file.Path;

/**
 * Creator Growth Tracker — entry point.
 * Usage: java -cp out com.anwar.tracker.Main [port]
 * Data file: data/tracker.json (seeded from data/seed.json on first run).
 */
public final class Main {

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        Path base = Path.of(System.getProperty("tracker.base", "."));
        JsonStore store = new JsonStore(
                base.resolve("data/tracker.json"),
                base.resolve("data/seed.json"));
        TrackerService service = new TrackerService(store);
        new ApiServer(service, base.resolve("web")).start(port);
        System.out.println("Creator Growth Tracker running at http://localhost:" + port);
        System.out.println("API summary: http://localhost:" + port + "/api/summary");
    }
}
