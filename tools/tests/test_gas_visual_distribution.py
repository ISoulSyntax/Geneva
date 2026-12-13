import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class GasVisualDistributionTests(unittest.TestCase):
    def test_gas_cube_radius_is_increased_and_render_is_frustum_culled(self):
        server=(ROOT/"src/main/java/net/mcreator/cbcgc/network/CbcGcGasDebugServer.java").read_text()
        client=(ROOT/"src/main/java/net/mcreator/cbcgc/client/CbcGcGasDebugClient.java").read_text()
        self.assertIn("SEND_RADIUS = 192.0D",server)
        self.assertIn("MAX_CELLS = 4096",server)
        self.assertIn("event.getFrustum().isVisible(box)",client)

    def test_visual_packets_sample_all_chunks_before_emitting(self):
        source = (ROOT / "src/main/java/net/mcreator/cbcgc/fluid/CbcGcGasField.java").read_text(encoding="utf-8")
        particles = source.split("private static void particles(", 1)[1].split("private static Vec3 cellCenter", 1)[0]
        self.assertIn("sample.offer(cellKey)", particles)
        self.assertIn("sample.shuffle()", particles)
        self.assertLess(particles.index("sample.shuffle()"), particles.index("level.sendParticles"))
        self.assertNotIn("emittedCells >=", particles)
        self.assertIn("level.sendParticles(player, options, true", particles)
        self.assertIn("distanceToSqr(center)>reachSq", particles)
        self.assertNotIn("discoverChunk(", particles)
        self.assertNotIn("diffuse(", particles)
        self.assertNotIn("getChunk(", particles)

    def test_server_reach_covers_all_client_presets(self):
        config = (ROOT / "src/main/java/net/mcreator/cbcgc/config/CbcGcConfig.java").read_text(encoding="utf-8")
        reach = int(re.search(r'defineInRange\("particleReachBlocks", (\d+)', config)[1])
        quality = (ROOT / "src/main/java/net/mcreator/cbcgc/particle/fog/FogQuality.java").read_text()
        distances = [int(value) for value in re.findall(r"\w+\(\d+,\d+,(\d+),\d+\)", quality)]
        self.assertEqual(4, len(distances))
        self.assertTrue(all(32 < value <= reach for value in distances))


if __name__ == "__main__":
    unittest.main()
