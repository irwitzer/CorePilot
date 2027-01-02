"""Check the model catalog in a standalone checkout without Android or Bluetooth."""

from pathlib import Path
import re
import runpy
import unittest


ROOT = Path(__file__).resolve().parents[1]
REGISTRY = ROOT / "lib/src/devices/device_model.rs"
ANDROID = ROOT / "android/app/src/main"
IMAGES = ANDROID / "java/com/oppzippy/openscq30/ui/Products.kt"
NAMES = ROOT / "lib/i18n/en/openscq30-lib.ftl"


def variants(source):
    enum = source.split("pub enum DeviceModel {", 1)[1].split("\n}", 1)[0]
    return re.findall(r"^\s*Soundcore([A-Z0-9]+),", enum, re.MULTILINE)


class CatalogTest(unittest.TestCase):
    def test_driver_matrix_matches_android_candidates(self):
        generate = runpy.run_path(str(ROOT / "tests/driver_inventory.py"))
        self.assertEqual(generate["inventory"](), (ROOT / "docs/drivers.md").read_text(encoding="utf-8"))
        with self.assertRaises(ValueError):
            generate["runtime_matrix"]("OWL|SoundcoreA3968|dualConnections|dualConnectionsDevices|control")
        matrix = (ROOT / "docs/driver-settings.md").read_text(encoding="utf-8")
        rows = [line.split("|") for line in matrix.splitlines() if line.startswith("| [")]
        self.assertCountEqual([row[1].split("]")[0].strip()[1:] for row in rows], generate["catalog"]()[0])
        candidates = {"Soundcore" + row[1].split("]")[0].strip()[1:] for row in rows if row[-2].strip() == "Yes"}
        source = (IMAGES.parent / "QuickSources.kt").read_text(encoding="utf-8")
        table = source.split("val sourceModels = setOf(")[1].split(")")[0]
        self.assertEqual(candidates, set(re.findall(r'"(Soundcore\w+)"', table)))


    def test_driver_names_and_artwork(self):
        registry = REGISTRY.read_text(encoding="utf-8")
        models = variants(registry)
        self.assertIn("A3968", models)
        self.assertEqual(len(models), len(set(models)))
        images = re.findall(r'"Soundcore([A-Z0-9]+)" -> R\.drawable\.(\w+)',
                            IMAGES.read_text(encoding="utf-8"))
        self.assertCountEqual([model for model, _ in images], models)
        labels = re.findall(r"^soundcore-([a-z0-9]+) = .+", NAMES.read_text(encoding="utf-8"), re.MULTILINE)
        resources = {p.stem for p in (ANDROID / "res").glob("drawable*/*")}
        for model, resource in images:
            with self.subTest(model=model):
                self.assertEqual(labels.count(model.lower()), 1)
                self.assertIn(resource, resources)
                self.assertEqual(len(re.findall(rf"Self::Soundcore{model}\b", registry)), 1)
        for kind in ("speaker", "earbuds", "headphones"):
            self.assertIn("generic_" + kind, resources)

    def test_published_device_list_matches_registry(self):
        generate = runpy.run_path(str(ROOT / "scripts/generate-readme"))
        readme = (ROOT / "README.md").read_text(encoding="utf-8")
        self.assertEqual(readme, generate["render"](readme),
                         "Run python -I -B scripts/generate-readme after a model change")
        self.assertEqual(set(generate["RATINGS"].values()), {"Extended"})
        self.assertEqual(generate["RATINGS"]["A3968"], "Extended")
        self.assertCountEqual(generate["STANDARD_DEVICES"], ["ACTON BLUETOOTH", "Philips TAT1209"])

    def test_scaffolding_preserves_existing_demo_addresses(self):
        plan = runpy.run_path(str(ROOT / "lib/scripts/new-soundcore-device.py"))["plan"]
        before = REGISTRY.read_text(encoding="utf-8")
        changes = plan(ROOT, "A9999", "Sample", "speaker")
        self.assertEqual(variants(changes[REGISTRY]), variants(before) + ["A9999"])
        self.assertIn("$factory!(soundcore::a9999)", changes[REGISTRY])
        self.assertIn("soundcore-a9999 = Sample", changes[NAMES])
        self.assertIn('"SoundcoreA9999" -> R.drawable.generic_speaker', changes[IMAGES])
        for code, label in (("A3968", "Duplicate"), ("../A9999", "Path"), ("A9999", "X\nY")):
            with self.assertRaises(ValueError):
                plan(ROOT, code, label, "speaker")
        self.assertEqual(REGISTRY.read_text(encoding="utf-8"), before)


if __name__ == "__main__":
    unittest.main()
