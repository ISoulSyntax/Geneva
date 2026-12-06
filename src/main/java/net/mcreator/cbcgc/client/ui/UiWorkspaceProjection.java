package net.mcreator.cbcgc.client.ui;

import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.Rect;

/**
 * Workspace-only projection. Saved object positions retain their original world
 * units. Centers reflow within the available area while icons retain their size.
 */
public record UiWorkspaceProjection(Rect bounds,UiWorkspaceViewport camera) {
    public double trackWidth(){return Math.max(1,bounds.width()-40);}
    public double trackHeight(){return Math.max(1,bounds.height()-40);}
    public double normalizedX(double screen){return (screen-bounds.x()-20)/trackWidth();}
    public double normalizedY(double screen){return (screen-bounds.y()-20)/trackHeight();}
    public double worldX(double screen){return 314+camera.worldX(normalizedX(screen))*326;}
    public double worldY(double screen){return 102+camera.worldY(normalizedY(screen))*262;}
    public double screenX(double world){return bounds.x()+20+camera.screenX((world-314)/326)*trackWidth();}
    public double screenY(double world){return bounds.y()+20+camera.screenY((world-102)/262)*trackHeight();}
    public double worldDeltaX(double delta){return delta*326/(trackWidth()*camera.zoom());}
    public double worldDeltaY(double delta){return delta*262/(trackHeight()*camera.zoom());}
    public double itemSize(){return 32*camera.zoom();}
    // Icon rendering is isotropic; position projection is not. Convert each axis separately.
    public double contactWidth(){return worldDeltaX(40*camera.zoom());}
    public double contactHeight(){return worldDeltaY(40*camera.zoom());}
}
