"""Exercise selection without launching ADB or touching a real installation."""

import os
from pathlib import Path
import runpy
import tempfile
import unittest


@unittest.skipUnless(os.name == "nt", "Windows launcher")
class SlotTest(unittest.TestCase):
    def setUp(self):
        module = runpy.run_path(str(Path(__file__).resolve().parents[1] / "tools/install_android.py"))
        self.select = module["select_slot"]
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.app = Path(directory.name).resolve()
        self.a, self.b, self.c = (self.app / f"Slot-{x}" for x in "ABC")
        for slot in (self.a, self.b):
            slot.mkdir()
            for name in module["FILES"]:
                (slot / name).touch()

    def test_free_before_inactive_and_never_active(self):
        self.assertEqual(self.select(self.app, self.a), [self.c, self.b])

    def test_oldest_first(self):
        self.c.mkdir()
        (self.c / "check.py").touch()
        os.utime(self.b / "debug.apk", (1000000000, 1000000000))
        self.assertEqual(self.select(self.app, self.c), [self.b, self.a])

    def test_unknown_files_preserved(self):
        (self.b / "notes.txt").touch()
        self.assertEqual(self.select(self.app, self.a), [self.c])

    def test_invalid_pointer(self):
        with self.assertRaises(ValueError):
            self.select(self.app, self.app / "Slot-D")


if __name__ == "__main__":
    unittest.main()
