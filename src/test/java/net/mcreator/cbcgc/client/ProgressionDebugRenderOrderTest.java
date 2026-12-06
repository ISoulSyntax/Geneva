package net.mcreator.cbcgc.client;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Source-level guard: headless unit tests cannot instantiate the Minecraft renderer. */
class ProgressionDebugRenderOrderTest {
    @Test void screenBackgroundRunsOnceBeforeInspectorContents() throws Exception {
        String source=Files.readString(Path.of("src/main/java/net/mcreator/cbcgc/client/CbcGcProgressionDebugScreen.java"));
        String render=source.substring(source.indexOf("@Override public void render("),source.indexOf("@Override public boolean mouseScrolled"));
        String call="super.render(g,mouseX,mouseY,partial);";
        assertEquals(1,render.split(java.util.regex.Pattern.quote(call),-1).length-1);
        assertFalse(render.contains("renderBackground(g,mouseX,mouseY,partial);"));
        assertTrue(render.indexOf(call)<render.indexOf("g.drawCenteredString"));
        assertTrue(render.indexOf(call)<render.indexOf("g.enableScissor"));
    }
}
