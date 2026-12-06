package net.mcreator.cbcgc.client;

import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryUtil;

/** Native image cursors with tip hotspots, always restored when leaving drawing mode. */
final class JournalToolCursor implements AutoCloseable {
    private long pencil,eraser;
    private int current;
    void select(int tool) {
        if(current==tool)return;
        if(tool==1 && pencil==0)pencil=load("research_journal_pencil_cursor.png",2,29);
        if(tool==2 && eraser==0)eraser=load("research_journal_eraser_cursor.png",4,26);
        GLFW.glfwSetCursor(Minecraft.getInstance().getWindow().getWindow(),tool==1?pencil:tool==2?eraser:0);
        current=tool;
    }
    private long load(String file,int x,int y) {
        var id=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/"+file);
        try(var stream=Minecraft.getInstance().getResourceManager().open(id)) {
            var image=ImageIO.read(stream);
            if(image==null)return 0;
            var bytes=MemoryUtil.memAlloc(image.getWidth()*image.getHeight()*4);
            try(var nativeImage=GLFWImage.malloc()) {
                for(int row=0;row<image.getHeight();row++)for(int col=0;col<image.getWidth();col++) {
                    int color=image.getRGB(col,row);
                    bytes.put((byte)(color>>16)).put((byte)(color>>8)).put((byte)color).put((byte)(color>>24));
                }
                bytes.flip();nativeImage.width(image.getWidth()).height(image.getHeight()).pixels(bytes);
                return GLFW.glfwCreateCursor(nativeImage,x,y);
            } finally {MemoryUtil.memFree(bytes);}
        } catch(IOException e){return 0;}
    }
    @Override public void close() {
        GLFW.glfwSetCursor(Minecraft.getInstance().getWindow().getWindow(),0);
        if(pencil!=0)GLFW.glfwDestroyCursor(pencil);
        if(eraser!=0)GLFW.glfwDestroyCursor(eraser);
        pencil=eraser=0;current=0;
    }
}
