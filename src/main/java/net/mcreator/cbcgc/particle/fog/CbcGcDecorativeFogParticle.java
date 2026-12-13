package net.mcreator.cbcgc.particle.fog;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.world.phys.AABB;
import net.mcreator.cbcgc.particle.CbcGcVaporPalette;
import net.mcreator.cbcgc.config.CbcGcFogClientConfig;

/** Shared billboard for haze/steam. No light override, world writes, collision or gameplay reads. */
public class CbcGcDecorativeFogParticle extends TextureSheetParticle {
    public enum Style {
        MIST(.003F,.43F), STEAM(.012F,.33F), HAZE(.001F,.30F);
        final float rise,alpha;
        Style(float rise,float alpha) { this.rise=rise;this.alpha=alpha; }
    }
    private final float baseSize,phase,peak;
    private final double originX,originY,originZ,worldPhase;
    private final Style style;
    private AABB renderBounds;
    private float distanceLimit,oldDistanceLimit;
    private final org.joml.Vector3f corner=new org.joml.Vector3f();
    public CbcGcDecorativeFogParticle(ClientLevel level,double x,double y,double z,int rgb,float size,
                                      SpriteSet sprites,int lifetime,Style style) {
        super(level,x,y,z);
        this.style=style;this.lifetime=lifetime;
        distanceLimit=oldDistanceLimit=CbcGcFogClientConfig.quality().distance;
        hasPhysics=false;gravity=0;xd=yd=zd=0;
        originX=x;originY=y;originZ=z;
        baseSize=Math.clamp(size,.2F,2.4F)*1.15F;
        phase=random.nextFloat()*(float)(Math.PI*2);
        worldPhase=level.getGameTime()*.025+x*.16+z*.13;
        peak=style.alpha*(.9F+random.nextFloat()*.1F);
        roll=oRoll=(random.nextFloat()-.5F)*.32F;
        // All animation stays on one sprite: no hard frame changes/texture flicker.
        int index=CbcGcVaporPalette.nearest(rgb)*FogAnimation.VARIANTS+random.nextInt(FogAnimation.VARIANTS);
        setSprite(sprites.get(index,CbcGcVaporPalette.size()*FogAnimation.VARIANTS-1));
        setColor(1,1,1);setAlpha(0);
        // Conservative bound covers rotated billboards and their maximum breathing size.
        setSize(baseSize*4,baseSize*4);
        bounds();
    }
    private void bounds() {
        double r=baseSize*2.2;
        renderBounds=new AABB(Math.min(x,xo)-r,Math.min(y,yo)-r,Math.min(z,zo)-r,
                Math.max(x,xo)+r,Math.max(y,yo)+r,Math.max(z,zo)+r);
        setBoundingBox(renderBounds);
    }
    @Override public void tick() {
        xo=x;yo=y;zo=z;oRoll=roll;
        oldDistanceLimit=distanceLimit;
        distanceLimit+=(CbcGcFogClientConfig.quality().distance-distanceLimit)*.1F;
        if(++age>=lifetime) { remove();return; }
        double t=age*.025;
        // Nearby puffs share a slow, world-space flow; individual motion is small.
        double dx=.18*(Math.sin(worldPhase+t)-Math.sin(worldPhase))+.045*Math.sin(t*1.3+phase);
        double dz=.16*(Math.cos(worldPhase+t*.8)-Math.cos(worldPhase))+.045*Math.cos(t+phase);
        x=originX+dx;y=originY+age*style.rise+.04*Math.sin(t+phase);z=originZ+dz;
        bounds();
        roll+=.00035F*(float)Math.sin(t*.6+phase);
    }
    @Override public float getQuadSize(float partial) {
        return baseSize*FogAnimation.scale(age+partial,lifetime,phase);
    }
    @Override protected void renderRotatedQuad(VertexConsumer buffer,org.joml.Quaternionf rotation,
                                               float x,float y,float z,float partial) {
        float size=getQuadSize(partial);
        int light=getLightColor(partial);
        veilVertex(buffer,rotation,x,y,z,1,-1,size,getU1(),getV1(),light);
        veilVertex(buffer,rotation,x,y,z,1,1,size,getU1(),getV0(),light);
        veilVertex(buffer,rotation,x,y,z,-1,1,size,getU0(),getV0(),light);
        veilVertex(buffer,rotation,x,y,z,-1,-1,size,getU0(),getV1(),light);
    }
    private void veilVertex(VertexConsumer buffer,org.joml.Quaternionf rotation,float x,float y,float z,
                            float sx,float sy,float size,float u,float v,int light) {
        // Wide overlapping sheets rather than rotating circular smoke billboards.
        // Scratch vector is owned by this particle, not allocated four times per frame.
        corner.set(sx*1.65F,sy*.85F,0).rotate(rotation).mul(size).add(x,y,z);
        buffer.addVertex(corner.x,corner.y,corner.z).setUv(u,v).setColor(rCol,gCol,bCol,alpha).setLight(light);
    }
    @Override public void render(VertexConsumer buffer,Camera camera,float partial) {
        var pos=camera.getPosition();
        double dx=xo+(x-xo)*partial-pos.x,dy=yo+(y-yo)*partial-pos.y,dz=zo+(z-zo)*partial-pos.z;
        float fade=FogAnimation.distanceFade(Math.sqrt(dx*dx+dy*dy+dz*dz),
                oldDistanceLimit+(distanceLimit-oldDistanceLimit)*partial);
        alpha=peak*FogAnimation.opacity(age+partial,lifetime,phase)*fade;
        if(alpha>.001F)super.render(buffer,camera,partial);
    }
    @Override public AABB getRenderBoundingBox(float partial) { return renderBounds; }
    @Override public ParticleRenderType getRenderType() { return CbcGcFogRenderType.particles(); }
}
