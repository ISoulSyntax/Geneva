package net.mcreator.cbcgc.client;

import java.util.*;
import net.mcreator.cbcgc.bio.*;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.block.entity.CbcGcImmuneStationBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.menu.CbcGcImmuneStationMenu;
import net.mcreator.cbcgc.network.CbcGcFormulaPayload;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CbcGcImmuneStationScreen extends AbstractContainerScreen<CbcGcImmuneStationMenu> {
    private static final ResourceLocation BOARD=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/lab_matrix.png");
    private static final ResourceLocation TRAY=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/lab_tray.png");
    private static final int CREAM=0xfff9edcf,GOLD=0xffffd681,MINT=0xff8ce6cb;
    private boolean vaccine;
    private int mask,index;
    private List<UUID> targets=List.of();
    private Button serum,shot,prev,next,start;
    private final Button[] cells=new Button[25];
    private final ItemStack[] costs=new ItemStack[5];
    private static Component tr(String id,Object... args){return Component.translatable("lab.cbc_gc."+id,args);}
    public CbcGcImmuneStationScreen(CbcGcImmuneStationMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);imageWidth=292;imageHeight=236;
    }
    private Button button(Component text,int x,int y,int w,Runnable action) {
        return addRenderableWidget(Button.builder(text,b->action.run()).bounds(leftPos+x,topPos+y,w,17).build());
    }
    @Override protected void init(){
        super.init();
        serum=button(tr("serum"),123,26,76,()->mode(false));
        shot=button(tr("vaccine"),202,26,77,()->mode(true));
        prev=button(Component.literal("<"),123,48,16,()->cycle(-1));
        next=button(Component.literal(">"),263,48,16,()->cycle(1));
        start=button(tr("start"),194,108,85,()->{
            if(vaccine || !targets.isEmpty())
                PacketDistributor.sendToServer(new CbcGcFormulaPayload(menu.containerId,vaccine?Util.NIL_UUID:targets.get(index),mask));
        });
        for(int i=0;i<25;i++){
            int pair=i;
            cells[i]=button(Component.literal(CbcGcImmuneCodes.pairName(pair)),11+21*(i%5),26+18*(i/5),20,()->{
                int bit=1<<pair;
                mask=vaccine?bit:Integer.bitCount(mask)<5 || (mask&bit)!=0?mask^bit:mask;
                update();
            });
        }
        update();
    }
    private void mode(boolean value){vaccine=value;mask=0;update();}
    private void cycle(int step){index=Math.floorMod(index+step,targets.size());mask=0;update();}
    @Override protected void containerTick(){super.containerTick();update();}
    private void update() {
        var list=CbcGcImmuneStationBlockEntity.targets(CbcGcMedicalReport.get(menu.getSlot(0).getItem()));
        if(!targets.equals(list)){targets=list;index=0;if(!vaccine)mask=0;}
        boolean busy=menu.working(),done=menu.getSlot(4).hasItem();
        if(busy)vaccine=menu.total()==3600;
        var dose=CbcGcImmuneDose.get(menu.getSlot(4).getItem());
        if(dose!=null) {
            vaccine=dose.vaccine();
            if(vaccine)mask=1<<dose.pair();
            else index=Math.max(0,targets.indexOf(dose.target()));
        }
        serum.active=vaccine && !busy && !done;shot.active=!vaccine && !busy && !done;
        prev.visible=next.visible=!vaccine && targets.size()>1 && !busy && !done;
        for(int i=0;i<25;i++) {
            cells[i].active=!busy && !done;
            cells[i].setFGColor((mask&(1<<i))!=0?GOLD:busy?0xffafa9a9:0xffffffff);
        }
        var formula=vaccine?new CbcGcImmuneFormula(mask==0?0:Integer.numberOfTrailingZeros(mask)):CbcGcImmuneFormula.SERUM;
        boolean ready=!busy && !done && (vaccine?mask!=0:!targets.isEmpty() && Integer.bitCount(mask)>=4);
        for(int i=0;i<5;i++){
            costs[i]=formula.ingredient(i);
            if(i>0 && i<4) {
                var input=menu.getSlot(i).getItem();
                ready&=input.is(costs[i].getItem()) && input.getCount()>=costs[i].getCount();
            }
        }
        start.active=ready;
        start.setMessage(tr(busy?menu.powered()?"running":"pause":done?"done":"start"));
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){renderBg(g,tick,x,y);}
    @Override protected void renderBg(GuiGraphics g,float tick,int mx,int my) {
        g.pose().pushPose();g.pose().translate(leftPos,topPos,0);
        g.blit(BOARD,0,0,0,0,292,136,292,136);
        g.blit(TRAY,58,136,0,0,176,100,176,100);
        g.renderItem(CbcGcModItems.IMMUNE_STATION.get().getDefaultInstance(),11,6);
        for(var slot:menu.slots) {
            int x=slot.x,y=slot.y,i=slot.index;
            g.fill(x-2,y-2,x+18,y+18,i==4?GOLD:i<5?0xff8a838d:0xfff9f5e9);
            g.fill(x-1,y-1,x+16,y+16,0xff433f46);
            g.fill(x,y,x+16,y+16,i<5?0xff393847:0xff8d8789);
            if(i<5 && !slot.hasItem() && !costs[i].isEmpty()) {
                g.renderFakeItem(costs[i],x,y);
                g.pose().pushPose();g.pose().translate(0,0,180);
                g.fill(x,y,x+16,y+16,0x99373742);g.pose().popPose();
            }
        }
        g.pose().popPose();
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {
        g.drawCenteredString(font,title,146,10,CREAM);
        g.fill(268,11,274,17,menu.powered()?MINT:0xffeb8758);
        int tab=vaccine?202:123;
        g.fill(tab,43,tab+76,45,MINT);
        var dose=CbcGcImmuneDose.get(menu.getSlot(4).getItem());
        if(menu.working())g.drawCenteredString(font,100*menu.progress()/menu.total()+"%",201,53,MINT);
        else if(dose!=null)g.drawCenteredString(font,tr("complete"),201,53,MINT);
        else if(vaccine)g.drawCenteredString(font,mask==0?tr("pick_one"):
                tr("vaccine_pair",CbcGcImmuneCodes.pairName(Integer.numberOfTrailingZeros(mask))),201,53,MINT);
        else if(targets.isEmpty())g.drawCenteredString(font,tr("insert"),201,53,GOLD);
        else {
            var id=targets.get(index).toString();
            g.drawCenteredString(font,id.substring(0,18),201,48,MINT);
            g.drawCenteredString(font,id.substring(18),201,58,MINT);
        }
        g.drawCenteredString(font,"→",246,82,GOLD);
        if(!menu.working() && dose==null && (!vaccine || mask!=0))
            for(int i=1;i<=3;i++) {
                var input=menu.getSlot(i).getItem();
                boolean enough=input.is(costs[i].getItem()) && input.getCount()>=costs[i].getCount();
                g.drawCenteredString(font,"×"+costs[i].getCount(),menu.getSlot(i).x+8,97,enough?CREAM:0xfff49073);
            }
        int remaining=dose!=null?0:menu.working()?menu.total()-menu.progress():vaccine?3600:2400;
        g.drawCenteredString(font,CbcGcLabDrive.time(remaining,menu.driveSignal(),menu.working()),155,113,CREAM);
        if(menu.working()) {
            g.fill(11,119,115,125,0xff282533);
            g.fill(11,119,11+104*menu.progress()/menu.total(),125,menu.powered()?MINT:GOLD);
        } else g.drawCenteredString(font,tr("pairs",Integer.bitCount(mask),vaccine?"1":"4–5"),63,118,CREAM);
        g.drawString(font,playerInventoryTitle,65,143,0xff44373c,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick) {
        super.render(g,x,y,tick);
        for(int i=0;i<25;i++)if((mask&(1<<i))!=0) {
            int a=cells[i].getX(),b=cells[i].getY();
            g.fill(a+1,b+14,a+19,b+16,GOLD);
        }
        renderTooltip(g,x,y);
        if(hoveredSlot!=null && hoveredSlot.index<5 && !hoveredSlot.hasItem()) {
            int i=hoveredSlot.index;
            var hint=i==0?tr(vaccine?"optional":"insert"):costs[i].getHoverName().copy()
                    .append(i==4 || vaccine && mask==0?"":" ×"+costs[i].getCount());
            g.renderTooltip(font,font.split(hint,170),x,y);
        } else if(isHovering(263,7,16,15,x,y) || isHovering(122,107,66,19,x,y) || start.isHovered() && !menu.powered())
            g.renderComponentTooltip(font,CbcGcLabDrive.IMMUNE.details(menu.driveSignal()),x,y);
        else if(serum.isHovered() || shot.isHovered())
            g.renderTooltip(font,font.split(tr(serum.isHovered()?"jei_serum":"jei_vaccine"),165),x,y);
    }
}
