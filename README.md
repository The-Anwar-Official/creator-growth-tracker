# Creator Growth Tracker

![Java](https://img.shields.io/badge/Java-17%2B-orange) ![Python](https://img.shields.io/badge/Python-3.10%2B-blue) ![Dependencies](https://img.shields.io/badge/dependencies-zero-brightgreen) ![License](https://img.shields.io/badge/license-MIT-lightgrey)

A personal growth dashboard for a creator who publishes **every day**: YouTube Shorts (TwistWala), LinkedIn posts, GitHub projects, and an HTML5 game (ZORUSH). It tracks platform numbers over time, daily reminders with streaks, and long-term goals — in one mobile-friendly page.

Built with **pure Java 17+ (zero external dependencies)** for the backend and **Python (stdlib only)** for analytics. Data is entered manually and stored in a JSON file — no fake numbers, no paid services.

## Features

- **Metric tracking** — record any number per platform (subscribers, views, posts, impressions…) with dates; dashboard shows the latest value and a canvas line chart of history.
- **Daily reminders** — today's tasks with due times; mark done in one tap.
- **Streaks** — consecutive-day streak per platform (an unfinished today doesn't break yesterday's streak).
- **Goals** — target vs current with progress bars (e.g. 1,000 YouTube subscribers).
- **Python weekly report** — growth over the last 7 days, best day, streaks, and goal progress, printed from the same JSON data.
- **Real seed data** — ships with a clearly-labelled real snapshot (as of 2026-12-22): TwistWala's first 5 Shorts and their view counts, LinkedIn certificates/skills, ZORUSH itch.io stats.

## Screenshots

<!-- TODO: add dashboard screenshots after first deploy (desktop + mobile). -->

_Screenshots will be added after deployment._

## Architecture

```mermaid
flowchart LR
    subgraph Browser
        UI[Dashboard<br/>HTML/CSS/JS + canvas charts]
    end
    subgraph Java backend
        API[ApiServer<br/>com.sun.net.httpserver]
        SVC[TrackerService<br/>streaks · goals · summary]
        STORE[JsonStore<br/>JSON file persistence]
    end
    subgraph Python analytics
        REPORT[weekly_report.py<br/>stdlib only]
    end
    DATA[(data/tracker.json)]
    UI -->|REST /api/*| API
    API --> SVC --> STORE --> DATA
    REPORT --> DATA
```

Layered design: `model` (records) → `repository` (JSON persistence) → `service` (business logic) → `http` (REST handlers + static file serving). A small hand-written JSON parser (`json/Json.java`) keeps the dependency count at zero, so the project compiles and runs anywhere a JDK exists — no Maven downloads, no framework.

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 17+, `com.sun.net.httpserver`, layered architecture |
| Persistence | JSON file (`data/tracker.json`, seeded from `data/seed.json`) |
| Frontend | HTML/CSS/vanilla JS, canvas charts, no CDN |
| Analytics | Python 3.10+ standard library only |
| Tests | Dependency-free Java test runner + Python `unittest` |

## Run it

**Requirements:** JDK 17+ and Python 3.10+ (Python only for the report).

```bash
# 1. Compile (backend + tests)
javac -d out $(find src -name "*.java")

# 2. Run the server (dashboard + API on http://localhost:8080)
java -cp out com.anwar.tracker.Main 8080

# 3. Run the tests
java -cp out com.anwar.tracker.TestRunner
python3 -m unittest discover tests -v

# 4. Print the weekly growth report
python3 analytics/weekly_report.py
```

On first run the server copies `data/seed.json` to `data/tracker.json`; after that, your entries are saved to `data/tracker.json` (git-ignored, so personal data never gets committed).

## API

| Method | Endpoint | Description |
|---|---|---|
| GET | `/api/summary` | Latest metrics, today's task counts, streaks, goals |
| GET | `/api/streaks` | Current streak per platform |
| GET | `/api/metrics` | All metric entries (sorted by date) |
| POST | `/api/metrics` | Add entry `{platform, metric, value, date}` |
| DELETE | `/api/metrics/{id}` | Delete an entry |
| GET | `/api/tasks` | All tasks (`?today=1` for today's reminders) |
| POST | `/api/tasks` | Add task `{title, platform, dueTime, date}` |
| POST | `/api/tasks/{id}/done` | Mark a task done (feeds streaks) |
| DELETE | `/api/tasks/{id}` | Delete a task |
| GET | `/api/goals` | All goals with progress % |
| POST | `/api/goals` | Add goal `{title, platform, target, current}` |
| PATCH | `/api/goals/{id}` | Update goal progress `{current}` |
| DELETE | `/api/goals/{id}` | Delete a goal |

## Project structure

```
creator-growth-tracker/
├── src/main/java/com/anwar/tracker/
│   ├── Main.java                  # entry point
│   ├── model/Models.java          # MetricEntry, DailyTask, Goal records
│   ├── json/Json.java             # zero-dependency JSON parser/serializer
│   ├── repository/JsonStore.java  # JSON file persistence + seeding
│   ├── service/TrackerService.java# CRUD, streak logic, summary
│   └── http/ApiServer.java        # REST API + static dashboard
├── src/test/java/com/anwar/tracker/TestRunner.java
├── analytics/weekly_report.py     # Python weekly growth report
├── tests/test_weekly_report.py
├── web/index.html                 # dashboard (graphite/amber, mobile responsive)
└── data/seed.json                 # real snapshot as of 2026-12-22
```

## Design and security notes

The dashboard follows a restrained "console" material: a graphite ground in three
lightness steps, hairline-divided panels instead of floating cards, amber for the
person (streaks, reminders, goals) and cool blue for measured numbers, tabular
figures, and no gradients or decorative emoji. It is one HTML file with no CDN,
so it works offline on a local network.

Security basics are handled in the server: static file serving refuses paths that
escape the web root, request bodies are size-capped, inputs are validated (length,
finite numbers, ISO dates/times), error responses never leak server internals,
responses carry `nosniff`, frame-deny and a content-security-policy, and the
frontend escapes every user-entered string before rendering. There is no login
yet, so run it on your own machine or a trusted network, not the open internet.

## Roadmap

- [ ] YouTube Data API + GitHub API auto-import (manual entry today, by design)
- [ ] Login / multi-user support
- [ ] Reminder notifications (browser notifications / email digest)
- [ ] Deploy live demo + screenshots in this README
- [ ] Spring Boot + PostgreSQL variant as a second backend

## Author

**Anwar Ali** — MCA student, Java/Python & agentic AI developer.
GitHub: [The-Anwar-Official](https://github.com/The-Anwar-Official) · LinkedIn: [anwar-ali-dev](https://www.linkedin.com/in/anwar-ali-dev/)

## License

MIT — see [LICENSE](LICENSE).
