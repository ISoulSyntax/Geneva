package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.init.CbcGcModItems;
import net.mcreator.cbcgc.bio.CbcGcBioQuality;
import net.mcreator.cbcgc.block.entity.CbcGcBloodAnalyzerBlockEntity;
import net.mcreator.cbcgc.item.CbcGcBioKitItem;
import net.mcreator.cbcgc.item.CbcGcModuleItem;
import net.mcreator.cbcgc.create.CbcGcLabDrive;
import net.mcreator.cbcgc.menu.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.*;

/** One instrument panel for all four benches. The server alone validates and pays for a run. */
final class CbcGcLabScreen<M extends AbstractContainerMenu & CbcGcLabMenu> extends AbstractContainerScreen<M> {
    private static final ResourceLocation CONSOLE=texture("console"),TRAY=texture("tray");
    private static final int CREAM=0xfff7e9c8,GOLD=0xffffd681,MINT=0xff8ce6cb,ALUMINUM=0xffd5ecfa;
    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/lab_"+name+".png");
    }

    private record Port(String label,String hint,ItemStack icon) {}
    private static Port port(String prefix,int i,Item item) {
        return new Port(prefix+".slot"+i,prefix+".help"+i,new ItemStack(item));
    }
    private final Port[] ports;
    private final String action;
    private final ItemStack machine;
    private final int outputs,powerIndex;
    private final CbcGcLabDrive drive;
    private Button start;

    CbcGcLabScreen(M menu,Inventory inventory,Component title) {
        super(menu,inventory,title);
        imageWidth=236;imageHeight=216;
        var tube=CbcGcModItems.TEST_TUBE.get();
        var kit=CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get();
        var ref=CbcGcModItems.SAFE_REFERENCE.get();
        String r="reference.cbc_gc",m="molecular.cbc_gc";
        var blood=port(r,0,tube);
        var kits=port(r,1,kit);
        var paper=port(m,3,Items.PAPER);
        outputs=menu instanceof CbcGcBloodAnalyzerMenu?2:1;
        if(menu instanceof CbcGcBloodAnalyzerMenu) {
            drive=CbcGcLabDrive.EXTRACTOR;
            machine=CbcGcModItems.BLOOD_ANALYZER.get().getDefaultInstance();
            ports=new Port[]{new Port("lab.cbc_gc.input","lab.cbc_gc.animal",new ItemStack(tube)),kits,
                    new Port("lab.cbc_gc.module","lab.cbc_gc.extracted",CbcGcModItems.PATHOGEN_MODULE.get().getDefaultInstance()),
                    new Port(r+".slot2","lab.cbc_gc.return",new ItemStack(tube))};
            action="screen.cbc_gc.analyzer.start";powerIndex=4;
        } else if(menu instanceof CbcGcMedicalAnalyzerMenu) {
            drive=CbcGcLabDrive.MEDICAL;
            machine=CbcGcModItems.MEDICAL_ANALYZER.get().getDefaultInstance();
            ports=new Port[]{new Port(r+".slot0","lab.cbc_gc.patient",new ItemStack(tube)),kits,paper,
                    new Port(m+".slot4","lab.cbc_gc.form",new ItemStack(Items.PAPER))};
            action="screen.cbc_gc.medical_analyzer.start";powerIndex=6;
        } else if(menu instanceof CbcGcMolecularAnalyzerMenu) {
            drive=CbcGcLabDrive.MOLECULAR;
            machine=CbcGcModItems.MOLECULAR_ANALYZER.get().getDefaultInstance();
            ports=new Port[]{port(m,0,tube),port(m,1,ref),kits,paper,port(m,4,Items.PAPER)};
            action=m+".start";powerIndex=3;
        } else {
            drive=CbcGcLabDrive.REFERENCE;
            machine=CbcGcModItems.REFERENCE_STATION.get().getDefaultInstance();
            ports=new Port[]{blood,kits,port(r,2,tube),port(r,3,ref)};
            action=r+".start";powerIndex=3;
        }
    }
    @Override protected void init() {
        super.init();
        start=addRenderableWidget(Button.builder(Component.translatable(action),button->{
            if(minecraft!=null && minecraft.gameMode!=null)minecraft.gameMode.handleInventoryButtonClick(menu.containerId,upgradeLevel()>0?1:0);
        }).bounds(leftPos+61,topPos+87,114,20).build());
        updateButton();
    }
    private boolean powered(){return menu.data(powerIndex)>0;}
    private int upgradeLevel() {
        if(!(menu instanceof CbcGcBloodAnalyzerMenu))return 0;
        var module=CbcGcModuleItem.data(menu.getSlot(0).getItem());
        return module==null?0:module.level();
    }
    private boolean enoughKits() {
        return menu.getSlot(1).getItem().getCount()>=menu.data(3);
    }
    private int percent(){
        return menu.working()?Math.clamp(menu.data(0)*100/Math.max(1,menu.data(1)),0,100):finished()?100:0;
    }
    private boolean finished(){
        if(menu instanceof CbcGcMedicalAnalyzerMenu medical && medical.finished())return true;
        for(int i=ports.length-outputs;i<ports.length;i++)if(menu.getSlot(i).hasItem())return true;
        return false;
    }
    private void updateButton(){
        int level=upgradeLevel();
        start.active=!menu.working() && !finished() && level<5 &&
                (!(menu instanceof CbcGcBloodAnalyzerMenu) || CbcGcBloodAnalyzerBlockEntity.validSlot(0,menu.getSlot(0).getItem()) && enoughKits());
        start.setMessage(Component.translatable(menu.working()?(powered()?"reference.cbc_gc.running":"lab.cbc_gc.pause")
                :finished()?"lab.cbc_gc.done":level==5?"lab.cbc_gc.max":level>0?"lab.cbc_gc.upgrade":
                menu instanceof CbcGcMedicalAnalyzerMenu medical && medical.ready()
                ?"screen.cbc_gc.medical_analyzer.claim":action));
    }
    @Override protected void containerTick(){super.containerTick();updateButton();}

    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){renderBg(g,tick,x,y);}
    @Override protected void renderBg(GuiGraphics g,float tick,int mouseX,int mouseY) {
        g.pose().pushPose();
        g.pose().translate(leftPos,topPos,0);
        g.blit(CONSOLE,0,0,0,0,236,116,236,116);
        g.blit(TRAY,30,116,0,0,176,100,176,100);
        g.renderItem(machine,10,6);
        boolean upgrading=upgradeLevel()>0;
        for(int i=0;i<menu.slots.size();i++) {
            var slot=menu.getSlot(i);
            int x=slot.x,y=slot.y;
            if(!slot.isActive())continue;
            boolean station=i<ports.length;
            boolean output=station && i>=ports.length-outputs;
            if(station) {
                g.fill(x-3,y-3,x+19,y+19,output?0xffbe884b:0xff647c8d);
                g.fill(x-3,y-3,x+19,y-2,output?GOLD:ALUMINUM);
            }
            g.fill(x-1,y-1,x+17,y+17,station?0xff948894:0xfff9f5e9);
            g.fill(x-1,y-1,x+16,y+16,station?0xff181921:0xff433f46);
            g.fill(x,y,x+16,y+16,station?0xff403f4d:0xff8d8789);
            if(station && !slot.hasItem()) {
                g.renderFakeItem(upgrading && i==2?menu.getSlot(0).getItem():ports[i].icon(),x,y);
                g.pose().pushPose();g.pose().translate(0,0,180);
                g.fill(x,y,x+16,y+16,0xba373742);
                g.pose().popPose();
            }
        }
        int left=menu.getSlot(ports.length-outputs-1).x+24;
        int right=menu.getSlot(ports.length-outputs).x-9;
        g.fill(left,48,right-3,51,0xff96815c);
        for(int i=0;i<6;i++)g.fill(right-6+i,44+i,right-5+i,55-i,GOLD);
        int progress=percent();
        int color=powered()||finished()?MINT:GOLD;
        if(!upgrading || menu.working() || finished())
            for(int n=0;n<20;n++)g.fill(15+n*5,72,19+n*5,78,n*5<progress?color:0xff575464);
        g.fill(213,11,220,18,0xff233237);
        g.fill(214,12,219,17,powered()?MINT:0xffef895d);
        g.pose().popPose();
    }
    private void centered(GuiGraphics g,Component text,int x,int y,int maxWidth,int color) {
        float s=Math.min(1f,(float)maxWidth/Math.max(1,font.width(text)));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(s,s,1);
        g.drawString(font,text,-font.width(text)/2,0,color,false);g.pose().popPose();
    }
    @Override protected void renderLabels(GuiGraphics g,int mouseX,int mouseY) {
        centered(g,title,118,10,181,CREAM);
        int level=upgradeLevel();
        for(int i=0;i<ports.length;i++) {
            if(!menu.getSlot(i).isActive())continue;
            Component label=Component.translatable(ports[i].label());
            if(level>0 && i==0)label=Component.translatable("lab.cbc_gc.level",level);
            if(level>0 && i==2)label=Component.translatable("lab.cbc_gc.level",Math.min(level+1,5));
            centered(g,label,menu.getSlot(i).x+8,27,ports.length==5?36:44,i>=ports.length-outputs?GOLD:ALUMINUM);
        }
        var status=menu.working() && powered()?Component.literal(percent()+"%")
                :Component.translatable(finished()?"lab.cbc_gc.complete":powered()?"lab.cbc_gc.ready":
                        menu.data(powerIndex)<0?"goggles.cbc_gc.filter_basin.overstress":"lab.cbc_gc.drive");
        int statusColor=!powered() && !finished()?GOLD:MINT;
        if(level>0 && !menu.working() && !finished()) {
            centered(g,Component.translatable(level==5?"lab.cbc_gc.max":"lab.cbc_gc.chance",
                    CbcGcBioQuality.upgradeChance(level)),65,71,101,ALUMINUM);
            var kit=CbcGcBioKitItem.kit(menu.getSlot(1).getItem(),CbcGcBioKitItem.Kind.NUCLEOTIDE);
            if(level<5)status=kit==null?Component.translatable("message.cbc_gc.analyzer.kits"):
                    Component.translatable("lab.cbc_gc.loss",kit.quality().lossPercent());
            statusColor=GOLD;
        } else if(menu instanceof CbcGcBloodAnalyzerMenu && menu.data(5)>0) {
            status=Component.translatable("lab.cbc_gc.result."+menu.data(5));
            statusColor=menu.data(5)==CbcGcBloodAnalyzerBlockEntity.UPGRADED?MINT:GOLD;
        } else if(menu instanceof CbcGcBloodAnalyzerMenu && !menu.getSlot(0).hasItem() && !finished()) {
            status=Component.translatable("lab.cbc_gc.choose");
        }
        centered(g,status,170,71,100,statusColor);
        int remaining=finished()?0:menu.data(1)-(menu.working()?menu.data(0):0);
        centered(g,Component.literal(CbcGcLabDrive.time(remaining,menu.data(powerIndex),menu.working())),34,93,42,CREAM);
        if(menu instanceof CbcGcBloodAnalyzerMenu && !menu.working() && !finished() && menu.data(5)==0)
            centered(g,Component.literal(level==5?"—":menu.getSlot(1).getItem().getCount()+"/"+menu.data(3)),
                    202,93,42,enoughKits()?MINT:0xffff9277);
        else centered(g,Component.translatable("lab.cbc_gc.cost",powerIndex==3?1:menu.data(3)),202,93,42,GOLD);
        g.drawString(font,playerInventoryTitle,37,123,0xff44373c,false);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick) {
        super.render(g,x,y,tick);renderTooltip(g,x,y);
        if(hoveredSlot!=null && hoveredSlot.index==2 && upgradeLevel()>0 && !hoveredSlot.hasItem()) {
            g.renderTooltip(font,font.split(Component.translatable("lab.cbc_gc.upgrade_help"),180),x,y);
            return;
        }
        if(hoveredSlot!=null && hoveredSlot.index<ports.length && !hoveredSlot.hasItem())
            g.renderTooltip(font,font.split(Component.translatable(ports[hoveredSlot.index].hint()),170),x,y);
        else if(upgradeLevel()>0 && !menu.working() && isHovering(10,66,210,17,x,y))
            g.renderTooltip(font,font.split(Component.translatable("lab.cbc_gc.upgrade_help"),180),x,y);
        else if(isHovering(117,66,106,17,x,y) || isHovering(210,7,14,14,x,y) || isHovering(10,86,47,22,x,y))
            g.renderComponentTooltip(font,drive.details(menu.data(powerIndex)),x,y);
        else if(isHovering(179,86,46,22,x,y))
            g.renderTooltip(font,font.split(Component.translatable("reference.cbc_gc.help1"),170),x,y);
    }
}
