import json
import math
import sys
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools"))
from generate_stethoscope_audio import RATE, SECONDS, samples


class DiagnosticPolishTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.audio = [samples(mode) for mode in range(8)]

    def test_audio_is_quiet_at_loop_boundary_and_not_clipped(self):
        for pcm in self.audio:
            self.assertEqual(RATE * SECONDS, len(pcm))
            self.assertEqual(0, pcm[0])
            self.assertLess(abs(pcm[-1]), 20)
            self.assertLess(max(map(abs, pcm)), 30000)
            self.assertGreater(math.sqrt(sum(x*x for x in pcm)/len(pcm)), 100)

    def test_weakening_is_audible_without_per_clip_normalization(self):
        for mode in (0, 1, 4, 5):
            normal = sum(x*x for x in self.audio[mode])
            weak = sum(x*x for x in self.audio[mode | 2])
            self.assertAlmostEqual(.35, math.sqrt(weak/normal), places=3)
        self.assertNotEqual(self.audio[0], self.audio[1])
        self.assertNotEqual(self.audio[0], self.audio[4])

    def test_sound_assets_and_subtitles_do_not_disclose_the_observation(self):
        assets = ROOT / "src/main/resources/assets/cbc_gc"
        sounds = json.loads((assets / "sounds.json").read_text(encoding="utf-8-sig"))
        for mode in range(8):
            self.assertEqual("subtitles.cbc_gc.diagnostic_breath", sounds[f"diagnostic_breath_{mode}"]["subtitle"])
            self.assertTrue((assets / f"sounds/diagnostic_breath_{mode}.ogg").read_bytes().startswith(b"OggS"))
        audio = (ROOT / "src/main/java/net/mcreator/cbcgc/client/CbcGcStethoscopeSound.java").read_text()
        self.assertIn("looping=true;delay=0;relative=true", audio)
        self.assertIn("SoundSource.PLAYERS", audio)
        self.assertIn("mc.screen!=owner", audio)
        self.assertNotIn("PacketDistributor", audio)
        screen = (ROOT / "src/main/java/net/mcreator/cbcgc/client/CbcGcExaminationScreen.java").read_text()
        self.assertIn("state.kind()==1 && state.examiner() && state.stage()!=0", screen)
        self.assertIn("screen.breathing.fadeOut()", screen)

    def test_extractor_name_is_not_applied_to_patient_diagnostic_machines(self):
        assets = ROOT / "src/main/resources/assets/cbc_gc"
        for locale, name in (("ru_ru", "Биомолекулярный экстрактор"), ("en_us", "Biomolecular Extractor")):
            lang = json.loads((assets / f"lang/{locale}.json").read_text(encoding="utf-8-sig"))
            self.assertEqual(name, lang["block.cbc_gc.blood_analyzer"])
            self.assertNotEqual(name, lang["block.cbc_gc.medical_analyzer"])
            self.assertNotEqual(name, lang["block.cbc_gc.molecular_analyzer"])

    def test_lab_machines_preserve_pixel_density_on_all_faces(self):
        from PIL import Image
        assets = ROOT / "src/main/resources/assets/cbc_gc"
        blocks = assets / "models/block"
        models = [*blocks.glob("iv_drip_*.json"), *blocks.glob("bio_lab/*.json"),
                  assets / "models/item/bio_workbench.json"]
        for name in ("reference_station", "medical_analyzer", "blood_analyzer", "molecular_analyzer", "immune_station"):
            models.extend([blocks / f"{name}.json", *(blocks/name).glob("*.json")])
        for path in models:
            model = json.loads(path.read_text(encoding="utf-8"))
            texture = model["textures"]["station"].split(":")[1]
            with Image.open(assets / f"textures/{texture}.png") as atlas:
                width, height = atlas.size
            for i, part in enumerate(model["elements"]):
                x, y, z = [b-a for a, b in zip(part["from"], part["to"])]
                for side, face in part["faces"].items():
                    with self.subTest(model=path, part=i, side=side):
                        self.assertEqual("#station", face["texture"])
                        u, v, U, V = face["uv"]
                        pixels = (u*width/16, v*height/16, U*width/16, V*height/16)
                        self.assertTrue(all(0 <= n <= 16 for n in face["uv"]))
                        self.assertTrue(all(p == round(p) for p in pixels))
                        w, h = ((x, z) if side in ("up", "down") else
                                (x, y) if side in ("north", "south") else (z, y))
                        self.assertEqual((w*2, h*2), (abs(U-u)*width/16, abs(V-v)*height/16))


if __name__ == "__main__":
    unittest.main()
