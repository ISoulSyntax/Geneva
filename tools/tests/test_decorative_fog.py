import hashlib
import json
from pathlib import Path
import sys
import unittest

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/"tools"))
from generate_decorative_fog import shape
from generate_vapor_palette import decode_rgba


class DecorativeFogTests(unittest.TestCase):
    def test_four_original_deterministic_soft_masks(self):
        hashes=set()
        for variant in range(4):
            data=shape(variant)
            self.assertEqual(data,shape(variant))
            self.assertEqual(64*64*4,len(data))
            hashes.add(hashlib.sha256(data).hexdigest())
            alpha=data[3::4]
            self.assertGreater(max(alpha),65)
            self.assertLess(max(alpha),200)
            self.assertGreater(len(set(alpha)),60)
            for y in range(64):
                for x in range(64):
                    if min(x,y,63-x,63-y)<3:self.assertEqual(0,alpha[y*64+x])
        self.assertEqual(4,len(hashes))

    def test_all_palette_sprites_are_64px_and_keep_mask_alpha(self):
        assets=ROOT/"src/main/resources/assets/cbc_gc"
        textures=json.loads((assets/"particles/experimental_fog.json").read_text())["textures"]
        self.assertEqual(88,len(textures))
        for i,name in enumerate(textures):
            w,h,data=decode_rgba(assets/("textures/particle/"+name.split(":")[1]+".png"))
            self.assertEqual((64,64),(w,h))
            self.assertEqual(shape(i%4)[3::4],data[3::4])

    def test_veil_masks_have_asymmetric_non_radial_structure(self):
        for variant in range(4):
            alpha=shape(variant)[3::4]
            # A circular defocused spot is nearly identical under transpose.
            difference=sum(abs(alpha[y*64+x]-alpha[x*64+y]) for y in range(64) for x in range(64))
            self.assertGreater(difference/4096,12)
            interior=[alpha[y*64+x] for y in range(20,44) for x in range(20,44)]
            self.assertGreater(min(interior),35)
            self.assertGreater(max(interior)-min(interior),25)

    def test_renderer_does_not_change_light_or_sample_gameplay(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/particle/fog/CbcGcDecorativeFogParticle.java").read_text()
        self.assertIn("CbcGcFogRenderType.particles()",source)
        self.assertIn("setColor(1,1,1)",source)
        self.assertNotRegex(source,r"(?:int|Integer)\s+getLightColor\s*\(")
        self.assertIn("int light=getLightColor(partial)",source)
        self.assertNotIn("CbcGcGasField",source)
        self.assertIn("getRenderBoundingBox",source)
        self.assertIn("return renderBounds",source)

    def test_original_vapor_is_default_and_experiment_keeps_separate_atlas_entry(self):
        config=(ROOT/"src/main/java/net/mcreator/cbcgc/config/CbcGcFogClientConfig.java").read_text()
        self.assertIn('.define("experimentalFog",false)',config)
        provider=(ROOT/"src/main/java/net/mcreator/cbcgc/particle/CbcGcVaporParticleProvider.java").read_text()
        self.assertIn("if(!net.mcreator.cbcgc.config.CbcGcFogClientConfig.experimentalFog())",provider)
        self.assertIn("return new CbcGcVaporParticle(level,x,y,z,options,sprites)",provider)
        assets=ROOT/"src/main/resources/assets/cbc_gc"
        original=json.loads((assets/"particles/vapor.json").read_text())["textures"]
        self.assertEqual(22,len(original))
        self.assertTrue(all(name.startswith("cbc_gc:vapor_") for name in original))
        self.assertTrue((ROOT/"src/main/java/net/mcreator/cbcgc/particle/CbcGcExperimentalVaporParticle.java").is_file())

    def test_quality_is_client_only_and_never_sent(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/particle/fog/CbcGcFogClient.java").read_text()
        self.assertIn("value=Dist.CLIENT",source)
        self.assertNotIn("PacketDistributor",source)
        self.assertNotIn("sendToServer",source)
        self.assertIn("BUDGET.admit(clientClock",source)
        self.assertNotIn("BUDGET.admit(level.getGameTime()",source)
        config=(ROOT/"src/main/java/net/mcreator/cbcgc/config/CbcGcFogClientConfig.java").read_text()
        self.assertIn("ModConfig.Type.CLIENT",config)
        self.assertIn("FogQuality.HIGH",config)

    def test_soft_batch_keeps_tiny_alpha_and_never_writes_particle_depth(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/particle/fog/CbcGcFogRenderType.java").read_text()
        self.assertIn("PARTICLE_SHEET_TRANSLUCENT.begin",source)
        self.assertIn("RenderSystem.depthMask(false)",source)
        self.assertIn("lightTexture().turnOnLightLayer()",source)
        self.assertIn("RenderSystem.setShaderColor(1,1,1,1)",source)
        self.assertIn("shaderPackActive()",source)
        self.assertIn("?ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT:SOFT",source)
        self.assertIn("!iris && shader!=null",source)
        fragment=(ROOT/"src/main/resources/assets/cbc_gc/shaders/core/decorative_fog.fsh").read_text()
        self.assertIn("mist.a <= 0.001",fragment)
        self.assertNotIn("mist.a < 0.1)",fragment)

    def test_f10_gates_only_legacy_cube_rendering(self):
        source=(ROOT/"src/main/java/net/mcreator/cbcgc/client/CbcGcGasDebugClient.java").read_text()
        self.assertIn("GLFW_KEY_F10",source)
        self.assertIn("KeyConflictContext.IN_GAME",source)
        self.assertIn("TOGGLE_BLOCKS.consumeClick()",source)
        self.assertIn("CbcGcFogClientConfig.legacyBlocksVisible()",source)
        self.assertNotIn("CbcGcFogClientConfig.quality(",source)
        self.assertIn("CbcGcOverlaySubscription(enabled?generation:0)",source)
        self.assertIn("payload.generation()!=generation",source)
        self.assertNotIn("CbcGcGasField",source)
        for locale in ("ru_ru","en_us"):
            lang=json.loads((ROOT/f"src/main/resources/assets/cbc_gc/lang/{locale}.json").read_text(encoding="utf-8-sig"))
            self.assertIn("key.cbc_gc.toggle_legacy_fog_blocks",lang)


if __name__=="__main__":unittest.main()
