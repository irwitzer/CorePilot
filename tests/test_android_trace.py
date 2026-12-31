import re
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from android_trace import EVENTS, events


class TraceTest(unittest.TestCase):
    def test_strict_filter(self):
        lines = [
            "id=4 event=REQUEST ms=0",
            "id=4 event=CONNECTED ms=132",
            "id=4 event=CONNECTED ms=133 name=Phone",
            "id=4 event=PHONE ms=134",
            "private id=4 event=FAILED ms=135",
            "id=4 event=FAILED ms=-1",
            "id=4 event=FAILED ms=100,=formula",
        ]
        self.assertEqual(list(events(lines)), [(4, "REQUEST", 0), (4, "CONNECTED", 132)])

    def test_vocabulary_matches_android(self):
        source = next((ROOT / "android/app/src/main").rglob("ConnectionTrace.kt")).read_text()
        body = source.split("enum class Event {", 1)[1].split("}", 1)[0]
        self.assertEqual(set(re.findall("[A-Z_]+", body)), EVENTS)


if __name__ == "__main__":
    unittest.main()
