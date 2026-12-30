import unittest
from unittest.mock import patch

import performance
from startup import elapsed, launch


class StartupTest(unittest.TestCase):
    def test_requires_requested_state(self):
        output = "Status: ok\nLaunchState: WARM\nTotalTime: 207\nWaitTime: 215"
        self.assertEqual(elapsed(output, "WARM"), 207)
        with self.assertRaises(RuntimeError):
            elapsed(output, "COLD")

    @patch("performance.time.sleep")
    @patch("performance.shell")
    def test_rejects_navigation_in_startup(self, shell, sleep):
        shell.return_value = "\n".join(
            "HSPLio/github/vimlinuz/kyro/" + method
            for method in (
                "MainActivity;->onCreate()V",
                "HomeKt;->Clock()V",
                "SearchKt;->Search()V",
            )
        )
        with patch("performance.Path.write_text") as write:
            with self.assertRaisesRegex(RuntimeError, "navigation"):
                performance.profile(startup=True)
            write.assert_not_called()

    @patch("startup.time.sleep")
    @patch("startup.shell")
    @patch("startup.sys.stderr")
    def test_retry_unknown_without_counting_it(self, stderr, shell, sleep):
        shell.side_effect = [
            "",
            "Status: ok\nLaunchState: UNKNOWN (0)\nWaitTime: 394",
            "",
            "Status: ok\nLaunchState: HOT\nTotalTime: 82",
        ]
        self.assertEqual(launch("HOT"), 82)
