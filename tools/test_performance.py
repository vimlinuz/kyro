import contextlib
import io
import json
import unittest
from unittest.mock import patch

import performance as bench


class PerformanceTest(unittest.TestCase):
    @patch("performance.shell")
    def test_focus_guard(self, shell):
        shell.return_value = "mCurrentFocus=Window{abc u0 NotificationShade}"
        with self.assertRaises(RuntimeError):
            bench.gesture("text", "calc")
        shell.assert_called_once_with("dumpsys", "window")

    @patch("performance.shell")
    def test_frame_metrics(self, shell):
        shell.side_effect = [
            "",
            "Total frames rendered: 341\nJanky frames: 23 (6.74%)\n95th percentile: 17ms",
        ]
        with contextlib.redirect_stdout(io.StringIO()) as output:
            bench.measure("widgets", [], 1)
        self.assertEqual(
            json.loads(output.getvalue()),
            dict(scenario="widgets", frames=341, missed=23, p95_ms=17),
        )

    @patch("performance.shell")
    def test_reads_only_launcher_uid(self, shell):
        shell.side_effect = [
            "package:io.github.vimlinuz.kyro uid:10345",
            "Uid u0a12: 19.1\nUID u0a345: 2.37 (cpu=1.1)",
            "USB powered: true",
        ]
        self.assertEqual(
            bench.battery(), dict(uid="10345", estimated_mAh=2.37, charging=True)
        )
        shell.assert_any_call(
            "pm", "list", "packages", "--user", "current", "-U", bench.PKG
        )

    @patch("performance.time.sleep")
    @patch("performance.shell")
    def test_does_not_replace_profile_with_obfuscated_data(self, shell, sleep):
        shell.return_value = "HSPLio/github/vimlinuz/kyro/MainActivity;->a()V"
        with patch("performance.Path.write_text") as write:
            with self.assertRaises(RuntimeError):
                bench.profile()
            write.assert_not_called()


if __name__ == "__main__":
    unittest.main()
