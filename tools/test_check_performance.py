import json
import unittest
from copy import deepcopy

from check_performance import compare
from record_benchmark import ROOT


class PerformanceTest(unittest.TestCase):
    def setUp(self):
        self.base = json.loads((ROOT / "baseline.json").read_text())
        self.run = deepcopy(self.base)

    def test_tolerates_small_variation(self):
        self.run["results"]["typeQuery"]["cpu_ms_p95"] += 4
        self.assertEqual([], list(compare(self.base, self.run)))

    def test_detects_deadline_regression(self):
        self.run["results"]["openSearch"]["overrun_ms_p95"] += 50
        self.assertIn("openSearch", next(compare(self.base, self.run)))

    def test_optional_single_key_when_both_builds_measure_it(self):
        self.run["results"]["singleKey"] = deepcopy(self.run["results"]["typeQuery"])
        self.assertEqual([], list(compare(self.base, self.run)))
        self.base["results"]["singleKey"] = self.base["results"]["typeQuery"]
        self.run["results"]["singleKey"]["cpu_ms_p95"] += 50
        self.assertIn("singleKey", next(compare(self.base, self.run)))

    def test_incomplete_or_different_device(self):
        self.run["device"] = "another phone"
        with self.assertRaises(ValueError):
            list(compare(self.base, self.run))
        self.run = deepcopy(self.base)
        self.run["results"].pop("typeQuery")
        with self.assertRaises(ValueError):
            list(compare(self.base, self.run))
