import unittest
from record_benchmark import parse


class RecordTest(unittest.TestCase):
    def setUp(self):
        traces = [
            f"additionalTestOutputFile_LauncherBenchmark_typeQuery_iter{i:03}_private"
            for i in range(5)
        ]
        metrics = [
            f"INSTRUMENTATION_STATUS: frame_{key}_millis_p{p}=-1.23456"
            for key in ("duration_cpu", "overrun")
            for p in (50, 90, 95, 99)
        ]
        self.log = "\n".join(traces + metrics + ["OK (1 test)"])

    def test_only_numeric_metrics_survive(self):
        result = parse(self.log)
        self.assertEqual(result["typeQuery"]["overrun_ms_p95"], -1.235)
        self.assertNotIn("private", str(result))

    def test_single_key_experiment(self):
        self.assertIn("singleKey", parse(self.log.replace("typeQuery", "singleKey")))

    def test_rejects_incomplete_or_duplicate_runs(self):
        for log in (
            self.log.replace("iter002", "iter001"),
            self.log.replace("p95", "p99"),
            self.log.replace("OK", "FAIL"),
            self.log + "\n" + self.log,
        ):
            with self.assertRaises(ValueError):
                parse(log)
