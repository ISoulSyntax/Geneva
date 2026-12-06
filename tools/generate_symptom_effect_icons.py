"""Reuse our original module artwork for the corresponding visible symptom marker."""
from pathlib import Path
from PIL import Image

root = Path(__file__).resolve().parents[1] / "src/main/resources/assets/cbc_gc/textures"
(root / "mob_effect").mkdir(exist_ok=True)
Image.open(root / "item/module_organ_failure.png").resize((18, 18), Image.Resampling.NEAREST).save(root / "mob_effect/organ_failure.png")
print("organ_failure effect icon generated")
