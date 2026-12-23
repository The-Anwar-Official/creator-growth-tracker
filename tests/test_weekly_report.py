"""Tests for analytics/weekly_report.py — run: python3 -m unittest discover tests"""

import sys
import unittest
from datetime import date
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "analytics"))

from weekly_report import best_day, build_report, goal_progress, metric_changes, streaks

TODAY = date(2026, 12, 22)

DATA = {
    "meta": {"note": "test snapshot"},
    "metrics": [
        {"platform": "YouTube", "metric": "subscribers", "value": 1, "date": "2026-12-15"},
        {"platform": "YouTube", "metric": "subscribers", "value": 5, "date": "2026-12-22"},
        {"platform": "LinkedIn", "metric": "posts", "value": 2, "date": "2026-12-22"},
    ],
    "tasks": [
        {"title": "Short", "platform": "YouTube", "done": True, "doneDate": "2026-12-20"},
        {"title": "Short", "platform": "YouTube", "done": True, "doneDate": "2026-12-21"},
        {"title": "Short", "platform": "YouTube", "done": True, "doneDate": "2026-12-22"},
        {"title": "Post", "platform": "LinkedIn", "done": True, "doneDate": "2026-12-22"},
        {"title": "Post", "platform": "LinkedIn", "done": False, "doneDate": ""},
    ],
    "goals": [
        {"title": "1,000 subscribers", "platform": "YouTube", "target": 1000, "current": 5},
        {"title": "Zero target", "platform": "X", "target": 0, "current": 3},
    ],
}


class MetricChangesTest(unittest.TestCase):
    def test_change_over_window(self):
        changes = {c["metric"]: c for c in metric_changes(DATA["metrics"], TODAY)}
        self.assertEqual(changes["subscribers"]["change"], 4)
        self.assertEqual(changes["subscribers"]["from_value"], 1)
        self.assertEqual(changes["subscribers"]["to_value"], 5)

    def test_single_entry_has_zero_change(self):
        changes = {c["metric"]: c for c in metric_changes(DATA["metrics"], TODAY)}
        self.assertEqual(changes["posts"]["change"], 0)


class StreaksTest(unittest.TestCase):
    def test_streak_counts_consecutive_days(self):
        result = streaks(DATA["tasks"], TODAY)
        self.assertEqual(result["YouTube"], 3)
        self.assertEqual(result["LinkedIn"], 1)

    def test_streak_survives_unfinished_today(self):
        result = streaks(DATA["tasks"], date(2026, 12, 23))
        self.assertEqual(result["YouTube"], 3)


class BestDayTest(unittest.TestCase):
    def test_best_day(self):
        self.assertEqual(best_day(DATA["tasks"]), {"date": "2026-12-22", "completed": 2})

    def test_best_day_none(self):
        self.assertIsNone(best_day([]))


class GoalProgressTest(unittest.TestCase):
    def test_progress_percent(self):
        goals = goal_progress(DATA["goals"])
        self.assertEqual(goals[0]["progressPercent"], 0.5)
        self.assertEqual(goals[1]["progressPercent"], 0.0)


class ReportTest(unittest.TestCase):
    def test_report_contains_sections(self):
        report = build_report(DATA, TODAY)
        for section in ("Growth", "Streaks", "Best day", "Goals", "test snapshot"):
            self.assertIn(section, report)


if __name__ == "__main__":
    unittest.main()
