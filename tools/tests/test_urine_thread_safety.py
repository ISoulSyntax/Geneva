import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class UrineThreadSafetyTests(unittest.TestCase):
    def test_client_event_exits_before_execute(self):
        source = (ROOT / "src/main/java/net/mcreator/cbcgc/procedures/MilkUrineProcedure.java").read_text(encoding="utf-8")
        event = source.split("public static void onRightClickItem(", 1)[1].split("public static void execute(", 1)[0]
        self.assertIn("event.getLevel().isClientSide()", event)
        self.assertLess(event.index("event.getLevel().isClientSide()"), event.index("execute("))

    def test_server_guard_precedes_inventory_and_delayed_work(self):
        source = (ROOT / "src/main/java/net/mcreator/cbcgc/procedures/MilkUrineProcedure.java").read_text(encoding="utf-8")
        body = source.split("private static void execute(", 1)[1]
        for guard in ("world instanceof ServerLevel level", "entity instanceof ServerPlayer player",
                      "player.serverLevel() != level", "level.getServer().isSameThread()"):
            self.assertIn(guard, body)
            self.assertLess(body.index(guard), body.index("player.getMainHandItem()"))
            self.assertLess(body.index(guard), body.index("queueServerWork("))
        self.assertIn("player.isRemoved()", body)
        self.assertIn("ItemHandlerHelper.giveItemToPlayer(player,", body)
        self.assertNotIn("playLocalSound", body)


if __name__ == "__main__":
    unittest.main()
