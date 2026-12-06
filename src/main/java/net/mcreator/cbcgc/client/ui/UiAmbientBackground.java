package net.mcreator.cbcgc.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** Lightweight, client-only background using a shared soft glow texture. */
public final class UiAmbientBackground {
    private static final ResourceLocation GLOW=ResourceLocation.fromNamespaceAndPath(
            "cbc_gc","textures/gui/ui_ambient_glow.png");
    public static void render(GuiGraphics graphics,int x,int y,int width,int height,
                              UiTheme theme,double seconds,float arctic,float intensity,
                              boolean animated,boolean fewerParticles) {
        if(width<=0 || height<=0)return;
        float strength=Math.max(0,Math.min(1,intensity));
        float cold=Math.max(0,Math.min(1,arctic));
        double time=animated?seconds:0;
        graphics.fill(x,y,x+width,y+height,theme.background());
        graphics.flush();
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        int srcRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dstRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int srcAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        int glow=theme.glow();
        graphics.setColor(((glow>>16)&255)/255f,((glow>>8)&255)/255f,(glow&255)/255f,strength);
        for(int i=0;i<6;i++) {
            double phase=time*(.07+i*.018)+i*2.1;
            int cx=x+(int)(width*(.16+.135*i)+Math.sin(phase)*width*.07);
            int cy=y+(int)(height*(.25+.11*(i%4))+Math.cos(phase*.8)*height*.10);
            // A radial glow stays radial on ultrawide and portrait viewports.
            int rx=Math.max(9,Math.min(width,height)/(3+i%3)),ry=rx;
            cx=Math.max(x+rx,Math.min(x+width-rx,cx));
            cy=Math.max(y+ry,Math.min(y+height-ry,cy));
            graphics.blit(GLOW,cx-rx,cy-ry,rx*2,ry*2,0,0,256,256,256,256);
        }
        graphics.flush();
        graphics.setColor(1,1,1,1);
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcAlpha,dstAlpha);
        if(!blend)com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        int count=fewerParticles?10:30;
        for(int i=0;i<count;i++) {
            double phase=i*1.713;
            int px=x+(int)((.5+.48*Math.sin(phase+time*(.13+i*.002)))*width);
            int py=y+(int)((.5+.47*Math.cos(phase*1.4+time*(.08+i*.002)))*height);
            int alpha=Math.round((75+20*cold)*strength);
            int size=i%7==0?2:1;
            graphics.fill(px,py,Math.min(x+width,px+size),Math.min(y+height,py+size),
                    (alpha<<24)|(theme.accent()&0x00ffffff));
        }
        if(cold>0) {
            int scan=y+(int)((.5+.45*Math.sin(time*.12))*height);
            int alpha=Math.round(48*cold*strength);
            graphics.fill(x,scan,x+width,Math.min(y+height,scan+1),(alpha<<24)|(theme.accent()&0x00ffffff));
        }
        int shade=Math.round(95*strength);
        int vignette=shade<<24;
        int vh=Math.max(1,height/4),vw=Math.max(1,width/5);
        graphics.fillGradient(x,y,x+width,y+vh,vignette,0);
        graphics.fillGradient(x,y+height-vh,x+width,y+height,0,vignette);
        for(int i=0;i<24;i++) {
            int left=x+vw*i/24,right=x+vw*(i+1)/24;
            int alpha=Math.round(shade*(1-i/24f)*(1-i/24f));
            graphics.fill(left,y,right,y+height,alpha<<24);
            graphics.fill(x+width-(right-x),y,x+width-(left-x),y+height,alpha<<24);
        }
    }

    private UiAmbientBackground() { }
}
