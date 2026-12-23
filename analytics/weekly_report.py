#!/usr/bin/env python3
"""Weekly growth report for Creator Growth Tracker (Python stdlib only).

Reads the same JSON data file the Java backend writes and prints:
  - per platform+metric change over the last 7 days (or all data if shorter)
  - best day (most tasks completed)
  - current streaks per platform
  - goal progress

Usage:
    python3 analytics/weekly_report.py [data-file] [--today YYYY-MM-DD]
Default data file: data/tracker.json, falling back to data/seed.json.
"""

import json
import sys
from collections import Counter, defaultdict
from datetime import date, timedelta
from pathlib import Path


def load_data(path: Path) -> dict:
    with path.open(encoding="utf-8") as f:
        return json.load(f)


def parse_day(text: str) -> date:
    return date.fromisoformat(text)


def metric_changes(metrics: list, today: date, window_days: int = 7) -> list:
    """Latest value vs the value at/just before the window start, per series."""
    series = defaultdict(list)
    for m in metrics:
        series[(m["platform"], m["metric"])].append(m)
    window_start = today - timedelta(days=window_days)
    changes = []
    for (platform, metric), entries in sorted(series.items()):
        entries.sort(key=lambda e: e["date"])
        latest = entries[-1]
        earlier = [e for e in entries if parse_day(e["date"]) <= window_start]
        baseline = earlier[-1] if earlier else entries[0]
        changes.append({
            "platform": platform,
            "metric": metric,
            "from_value": baseline["value"],
            "from_date": baseline["date"],
            "to_value": latest["value"],
            "to_date": latest["date"],
            "change": latest["value"] - baseline["value"],
        })
    return changes


def best_day(tasks: list):
    """Day with the most completed tasks, or None."""
    counts = Counter(t["doneDate"] for t in tasks if t.get("done") and t.get("doneDate"))
    if not counts:
        return None
    day, count = max(counts.items(), key=lambda kv: (kv[1], kv[0]))
    return {"date": day, "completed": count}


def streaks(tasks: list, today: date) -> dict:
    """Consecutive done-days ending today (or yesterday) per platform."""
    done_days = defaultdict(set)
    for t in tasks:
        if t.get("done") and t.get("doneDate"):
            done_days[t["platform"]].add(parse_day(t["doneDate"]))
    result = {}
    for platform, days in sorted(done_days.items()):
        cursor = today if today in days else today - timedelta(days=1)
        streak = 0
        while cursor in days:
            streak += 1
            cursor -= timedelta(days=1)
        result[platform] = streak
    return result


def goal_progress(goals: list) -> list:
    out = []
    for g in goals:
        target = g.get("target", 0)
        percent = 0.0 if target <= 0 else max(0.0, min(100.0, g["current"] / target * 100))
        out.append({**g, "progressPercent": round(percent, 1)})
    return out


def build_report(data: dict, today: date) -> str:
    lines = [f"Creator Growth Tracker — weekly report ({today.isoformat()})", "=" * 58]

    note = (data.get("meta") or {}).get("note")
    if note:
        lines += ["", f"Data note: {note}"]

    lines += ["", "Growth (last 7 days, or since first entry):"]
    changes = metric_changes(data.get("metrics", []), today)
    if not changes:
        lines.append("  No metric entries yet.")
    for c in changes:
        sign = "+" if c["change"] > 0 else ""
        lines.append(
            f"  {c['platform']} — {c['metric']}: {c['from_value']:g} ({c['from_date']})"
            f" -> {c['to_value']:g} ({c['to_date']})  [{sign}{c['change']:g}]")

    lines += ["", "Streaks:"]
    streak_map = streaks(data.get("tasks", []), today)
    if not streak_map:
        lines.append("  No completed tasks yet.")
    for platform, n in streak_map.items():
        lines.append(f"  {platform}: {n} day(s)")

    best = best_day(data.get("tasks", []))
    lines += ["", "Best day:"]
    lines.append(f"  {best['date']} — {best['completed']} task(s) completed"
                 if best else "  No completed tasks yet.")

    lines += ["", "Goals:"]
    goals = goal_progress(data.get("goals", []))
    if not goals:
        lines.append("  No goals yet.")
    for g in goals:
        lines.append(f"  {g['title']} ({g['platform']}): "
                     f"{g['current']:g}/{g['target']:g} = {g['progressPercent']}%")

    return "\n".join(lines)


def main(argv: list) -> int:
    today = date.today()
    args = [a for a in argv if not a.startswith("--")]
    if "--today" in argv:
        today = parse_day(argv[argv.index("--today") + 1])
    if args:
        path = Path(args[0])
    else:
        path = Path("data/tracker.json")
        if not path.exists():
            path = Path("data/seed.json")
    if not path.exists():
        print(f"Data file not found: {path}", file=sys.stderr)
        return 1
    print(build_report(load_data(path), today))
    return 0


if __name__ == "__main__":
    raise SystemExit(main(sys.argv[1:]))
