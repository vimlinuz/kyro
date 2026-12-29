import unittest

from version import changed


def config(name, code):
    return f'    versionCode = {code}\n    versionName = "{name}"\n'


class VersionTest(unittest.TestCase):
    def test_initial_migration_is_not_a_release(self):
        self.assertEqual(changed(config("0.1", 1), config("0.1.0", 1)), "")
        with self.assertRaises(ValueError):
            changed(config("0.1.0", 1), config("0.1", 2))

    def test_unrelated_push(self):
        self.assertEqual(
            changed(config("0.1.0", 1), config("0.1.0", 1) + "// edit"), ""
        )

    def test_release_and_prerelease(self):
        for name in ("0.2.0", "0.2.0-rc.1"):
            with self.subTest(name=name):
                self.assertEqual(
                    changed(config("0.1.0", 1), config(name, 3)),
                    f"version={name}\ncode=3",
                )

    def test_invalid_bump(self):
        for name, code in (("0.1.0", 2), ("0.2.0", 1), ("0.2.0", 0), ("bad/name", 2)):
            with self.subTest(name=name, code=code), self.assertRaises(ValueError):
                changed(config("0.1.0", 1), config(name, code))


if __name__ == "__main__":
    unittest.main()
