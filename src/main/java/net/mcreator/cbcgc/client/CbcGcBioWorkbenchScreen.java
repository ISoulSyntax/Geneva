package net.mcreator.cbcgc.client;

import net.mcreator.cbcgc.create.CbcGcLabDrive;

import net.mcreator.cbcgc.bio.CbcGcPathogenModules;
import net.mcreator.cbcgc.bio.CbcGcPathogenType;
import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.mcreator.cbcgc.menu.CbcGcBioWorkbenchMenu;
import net.mcreator.cbcgc.menu.WorkbenchSupply;
import net.mcreator.cbcgc.menu.WorkbenchReagent;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Экран био-верстака. Логика — на сервере; здесь только отрисовка и клики.
 *
 * <p>Geometry is computed in logical Screen coordinates; only the workspace and
 * the 3D model have cameras. No whole-screen scale or fixed aspect ratio.
 */
public class CbcGcBioWorkbenchScreen extends AbstractContainerScreen<CbcGcBioWorkbenchMenu> {
    private static final net.minecraft.resources.ResourceLocation DEMO_TOKEN=
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/ui_demo_token.png");
    private static final net.minecraft.resources.ResourceLocation DEMO_SHADOW=
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/ui_demo_token_shadow.png");

    private int PANEL_BG = 0xFF20252C;
    private int PANEL_BORDER = 0xFF4A5560;
    private int TEXT = 0xFFCFD6DD;
    private int MUTED = 0xFF8FA3B5;
    private int ACCENT = 0xFF5FC7D6;
    private int themeBackground=0xFF15181C;
    private net.mcreator.cbcgc.client.ui.UiTheme activeTheme=CbcGcBioWorkbenchThemes.CRIMSON;
    private float ambientArctic;
    private long ambientLastFrame;
    private CbcGcBioWorkbenchPreferences preferences;
    private CbcGcBioWorkbenchPreferences.Theme selectedTheme;
    private CbcGcBioWorkbenchPreferences.Effects effects=CbcGcBioWorkbenchPreferences.Effects.defaults();
    private boolean effectsOpen;
    private boolean demoOpen;
    private final net.mcreator.cbcgc.client.ui.UiDemoWorkspace demo=new net.mcreator.cbcgc.client.ui.UiDemoWorkspace();
    private final net.mcreator.cbcgc.client.ui.UiWorkspaceViewport demoCamera=new net.mcreator.cbcgc.client.ui.UiWorkspaceViewport();
    private final net.mcreator.cbcgc.client.ui.UiModelCamera appearanceCamera=new net.mcreator.cbcgc.client.ui.UiModelCamera();
    private boolean appearanceDragging;
    private float appearanceAutoYaw;
    private boolean demoPanning;
    private double demoOffsetX,demoOffsetY;
    private net.mcreator.cbcgc.client.ui.UiThemeTransition themeTransition;
    private static final int GREEN = 0xFF6FD08A;
    private static final int YELLOW = 0xFFE0C060;
    private static final int RED = 0xFFE06A6A;

    private static final int MODULE_X = 300;
    private static final int MODULE_Y = 100;
    private static final int MODULE_ROW = 17;
    private static final int MODULE_VISIBLE_ROWS = 16;
    private static final int CATEGORY_X = 296;
    private static final int CATEGORY_Y = 78;
    private static final int CATEGORY_W = 72;
    private static final int CATEGORY_H = 16;

    private static final int CHASSIS_Y = 140;
    private static final int CHASSIS_STEP = 38;

    private static final int PREVIEW_X = 28;
    private static final int PREVIEW_Y = 276;
    private static final int PREVIEW_W = 236;
    private static final int PREVIEW_H = 102;

    private static final int TYPE_X = 26;
    private static final int TYPE_Y = 76;
    private static final int TYPE_W = 224;
    private static final int TYPE_H = 20;
    private static final int TYPE_ROW = 16;

    private static final int STRUCTURE_Y = 122;

    private static final int INV_X = 48;
    private static final int INV_Y = 424;
    private static final int INV_STEP = 22;
    private static final int INV_SLOT = 22;
    private static final int INV_FIRST_SLOT = CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE;

    private static final int VIRUS_DNA = 0xFF79B8FF;
    private static final int VIRUS_RNA = 0xFF7FE0A0;
    private static final int VIRUS_CAPSID = 0xFFB9C6D6;
    private static final int VIRUS_HELICAL = 0xFFD8B878;
    private static final int VIRUS_ENVELOPE = 0xFFE08A6A;
    private static final int VIRUS_SPIKE = 0xFFDDE6EF;
    private static final int VIRUS_ENZYME = 0xFFB98BE8;
    private static final int VIRUS_EMPTY = 0xFF4A5560;

    private CbcGcPathogenModules.Category selectedCategory = CbcGcPathogenModules.Category.SYMPTOMS;
    private boolean typeMenuOpen;
    private int moduleScroll;
    private boolean workspaceOpen=true;
    private final double[] workspaceX=new double[CbcGcPathogenModules.MVP.size()];
    private final double[] workspaceY=new double[CbcGcPathogenModules.MVP.size()];
    private int workspaceDragging=-1;
    private boolean workspaceInitialized;
    private int pendingWorkspaceDrag=-1;
    private int workspaceSequence,pendingWorkspaceSequence;
    private int[] workspaceLocks=new int[net.mcreator.cbcgc.menu.ModuleConnectionRules.COUNT];
    private net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload appliedWorkspace;
    private long workspaceLastMove;
    public static void acceptWorkspace(net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload payload) {
        var client=net.minecraft.client.Minecraft.getInstance();
        if(client.player!=null && client.player.containerMenu instanceof CbcGcBioWorkbenchMenu menu)
            menu.acceptWorkspace(payload);
    }
    private void workspaceCommand(int action,int module,int slot,int target,int targetSlot,double x,double y) {
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                new net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload(menu.containerId,++workspaceSequence,action,module,slot,target,targetSlot,x,y));
    }
    private void beginWorkspaceDrag(int module) {
        if(appliedWorkspace==null || workspaceLocks[module]!=0)return;
        pendingWorkspaceDrag=module;
        workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.BEGIN,module,0,0,0,0,0);
        pendingWorkspaceSequence=workspaceSequence;
    }
    private void endWorkspaceDrag() {
        if(workspaceDragging>=0)
            workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.MOVE,workspaceDragging,0,0,0,
                    workspaceX[workspaceDragging],workspaceY[workspaceDragging]);
        if(workspaceDragging>=0 || pendingWorkspaceDrag>=0)
            workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.END,0,0,0,0,0,0);
        workspaceDragging=-1;pendingWorkspaceDrag=-1;
    }
    private void applySharedWorkspace() {
        var snapshot=menu.clientWorkspace();
        if(snapshot==null || snapshot==appliedWorkspace || workspaceConnections==null)return;
        workspaceLocks=snapshot.locks().clone();
        if(pendingWorkspaceDrag>=0 && snapshot.acknowledged()>=pendingWorkspaceSequence) {
            if(workspaceLocks[pendingWorkspaceDrag]==1)workspaceDragging=pendingWorkspaceDrag;
            pendingWorkspaceDrag=-1;
        }
        if(workspaceDragging>=0 && workspaceLocks[workspaceDragging]!=1)workspaceDragging=-1;
        for(int i=0;i<workspaceX.length;i++)if(i!=workspaceDragging) {
            double dx=snapshot.positions()[i*2]/1000.0-workspaceX[i];
            if(workspaceLocks[i]!=0 && workspaceMotion!=null)workspaceMotion.drag(i,dx);
            workspaceX[i]=snapshot.positions()[i*2]/1000.0;
            workspaceY[i]=snapshot.positions()[i*2+1]/1000.0;
        }
        workspaceConnections.acceptSnapshot(snapshot.links());
        appliedWorkspace=snapshot;
    }
    private net.mcreator.cbcgc.client.ui.UiWorkspaceMotion workspaceMotion;
    private net.mcreator.cbcgc.client.ui.UiWorkspaceConnections workspaceConnections;
    private record WorkspaceAnchorHit(int module,int slot) { }
    private WorkspaceAnchorHit selectedWorkspaceAnchor;
    private final net.mcreator.cbcgc.client.ui.UiWorkspaceViewport workspaceCamera=new net.mcreator.cbcgc.client.ui.UiWorkspaceViewport();
    private boolean workspacePanning;
    private double workspaceMouseX,workspaceMouseY;
    private ResponsiveLayoutEngine.LayoutBounds layoutBounds;
    private boolean debugLayout;

    private void logicalScissor(GuiGraphics g,int x1,int y1,int x2,int y2) {
        g.enableScissor(x1,y1,x2,y2);
    }
    private int WS_X=294,WS_Y=84,WS_W=362,WS_H=298;
    private CbcGcBioWorkbenchLayout.Layout responsiveLayout;
    private CbcGcBioWorkbenchSlotLayout responsiveSlots;
    private int responsiveInfoScroll;
    private int informationMaxScroll;
    private int clippedTextElements;
    private int wrappedLabels,iconFallbackCount;
    private net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences uiPreferences;
    private final UiSettingsPopup settingsPopup=new UiSettingsPopup();
    private final LayoutTransitionAnimator layoutAnimator=new LayoutTransitionAnimator();
    private UiDensityResolver.Resolution densityResolution;

    private void saveUiPreferences() {
        net.mcreator.cbcgc.config.CbcGcUiClientConfig.save(minecraft.getUser().getProfileId(),uiPreferences);
    }
    private ResponsiveLayoutEngine.TextMetrics measureUiText() {
        int maxType=0;
        for(var type:CbcGcPathogenType.values())
            maxType=Math.max(maxType,font.width(Component.translatable(type.translationKey())));
        return new ResponsiveLayoutEngine.TextMetrics(
                font.width(Component.translatable("screen.cbc_gc.bio_workbench.nav.information")),
                font.width(Component.translatable("screen.cbc_gc.bio_workbench.appearance")),
                font.width(Component.translatable("screen.cbc_gc.bio_workbench.nav.create")),
                font.width(Component.translatable("screen.cbc_gc.bio_workbench.clear")),maxType);
    }
    private ResponsiveLayoutEngine.LayoutBounds calculateMeasuredBounds(UiDensityMode selected) {
        var text=measureUiText();
        densityResolution=UiDensityResolver.resolve(selected,width,height,text);
        var draft=ResponsiveLayoutEngine.calculate(width,height,text,selected);
        int lines=0;
        for(var line:responsiveInformationLines())lines+=font.split(line,draft.informationContent().width()-12).size();
        return ResponsiveLayoutEngine.calculate(width,height,text.withInformationLines(lines),selected);
    }
    private void adoptBounds(ResponsiveLayoutEngine.LayoutBounds bounds) {
        layoutBounds=bounds;responsiveLayout=bounds.panels();
        var r=bounds.workspaceContent();WS_X=r.x();WS_Y=r.y();WS_W=r.width();WS_H=r.height();
        if(responsiveSlots!=null)updateResponsiveTabs();
    }
    private void changeDensity(UiDensityMode selected) {
        uiPreferences=new net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences(selected,
                selectedTheme.name(),effects.animated(),effects.intensity(),uiPreferences.decoration(),uiPreferences.smoothness());
        var target=calculateMeasuredBounds(selected);
        // Geometry/topology changes use the same interpolated snapshot for slots and input.
        layoutAnimator.retarget(layoutBounds,target,net.minecraft.Util.getMillis(),
                uiPreferences.smoothness()==0?0:180+uiPreferences.smoothness()*70/100);
        saveUiPreferences();
    }

    private Component settingText(String key,Object... values) {
        return Component.translatable("screen.cbc_gc.ui."+key,values);
    }
    private void drawTab(GuiGraphics g,Component text,String icon,CbcGcBioWorkbenchLayout.Rect r) {
        if(r.width()<=0)return;
        if(font.width(text)>r.width()-6) {
            iconFallbackCount++;drawBounded(g,Component.literal(icon),r,TEXT);
        } else drawBounded(g,text,r,TEXT);
    }
    private boolean adaptive(){return responsiveLayout!=null;}
    private double workspaceScale(){
        var projection=workspaceProjection();
        return workspaceCamera.zoom()*Math.min(1,Math.min(projection.trackWidth()/326,projection.trackHeight()/262));
    }
    private net.mcreator.cbcgc.client.ui.UiWorkspaceProjection workspaceProjection() {
        return new net.mcreator.cbcgc.client.ui.UiWorkspaceProjection(layoutBounds.workspaceContent(),workspaceCamera);
    }
    private double workspaceNormalizedX(double x) {
        return workspaceProjection().normalizedX(x-leftPos);
    }
    private double workspaceNormalizedY(double y) {
        return workspaceProjection().normalizedY(y-topPos);
    }
    private boolean responsiveWorkspaceVisible(){
        return true;
    }
    private boolean responsiveStructureVisible(){
        return true;
    }
    private boolean responsivePreviewVisible() {
        return true;
    }
    private CbcGcBioWorkbenchLayout.Rect activePreviewBounds() {
        return layoutBounds.preview();
    }

    @Override public void removed() {
        endWorkspaceDrag();
        if(responsiveSlots!=null)responsiveSlots.restore();
        super.removed();
    }

    private void updateResponsiveTabs() {
        responsiveSlots.apply(layoutBounds,responsiveStructureVisible());
    }

    private void drawResponsiveLabels(GuiGraphics g) {
        var header=responsiveLayout.header();
        if(layoutBounds.mode()==CbcGcBioWorkbenchLayout.Mode.WIDE && !responsiveLayout.structure().equals(header)) {
            g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.title"),header.x()+10,header.y()+14,TEXT,false);
            int status=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS);
            g.drawString(font,statusText(),header.x()+header.width()/2-90,header.y()+14,
                    status==CbcGcBioWorkbenchBlockEntity.STATUS_READY?GREEN:MUTED,false);
        }
        drawBounded(g,Component.literal(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.ARCTIC?"A":"C"),
                layoutBounds.theme(),ACCENT);
        drawBounded(g,Component.literal("⚙"),layoutBounds.effects(),ACCENT);
        if(responsiveStructureVisible())drawResponsiveStructure(g);
        if(menu.isVirus() && !menu.working() && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).hasItem()) {
            int left=layoutBounds.chassisSlots().getLast().x()+25;
            int space=layoutBounds.theme().x()-left-4;
            Component hint=null;
            for(var supply:SUPPLIES) {
                if(menu.supplied(supply))continue;
                int missing=menu.required(supply)-supply.available(menu.getSlot(supply.slot).getItem());
                var name=supplyText(supply.key);
                hint=supplyText("missing",name,missing);
                if(font.width(hint)>space)hint=supplyText("missing",supplyText(supply.key+".short"),missing);
                if(font.width(hint)>space)hint=supplyText(supply.key+".short").copy().append(": −"+missing);
                break;
            }
            for(int arm=0;hint==null && arm<menu.reagents().size();arm++)if(!menu.armReady(arm)) {
                hint=menu.reagents().get(arm).requirement(arm);
                if(font.width(hint)>space)hint=supplyText("arm.short",arm+1);
            }
            if(hint!=null && font.width(hint)<=space)g.drawString(font,hint,left,header.y()+(header.height()-9)/2,YELLOW,false);
        }
        var r=responsiveLayout.workspace();
        if(responsiveWorkspaceVisible()) {
            g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.modules"),r.x()+8,r.y()+7,ACCENT,false);
            if(menu.isVirus())drawInstalledWorkspace(g);
            else g.drawWordWrap(font,Component.translatable(CbcGcPathogenType.byIndex(
                    menu.data(CbcGcBioWorkbenchBlockEntity.DATA_TYPE)).translationKey()),r.x()+8,r.y()+30,r.width()-16,MUTED);
        }
        drawSectionLabel(g,"nav.information",layoutBounds.informationContent());
        drawResponsiveInfo(g,layoutBounds.informationContent());
        drawSectionLabel(g,"appearance",layoutBounds.preview());
        drawResponsivePreview(g,layoutBounds.preview());
        drawResponsiveInventory(g);
    }

    private void drawSectionLabel(GuiGraphics g,String key,CbcGcBioWorkbenchLayout.Rect content) {
        // Plain non-interactive caption, not a tab or a collapsed section.
        drawTab(g,Component.translatable("screen.cbc_gc.bio_workbench."+key),
                key.equals("appearance")?"V":"i",
                new CbcGcBioWorkbenchLayout.Rect(content.x(),content.y()-14,content.width(),12));
    }

    private Component statusText() {
        return Component.translatable("screen.cbc_gc.bio_workbench.status."+
                switch(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS)) {
                    case CbcGcBioWorkbenchBlockEntity.STATUS_READY -> "ready";
                    case CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW -> "overflow";
                    case CbcGcBioWorkbenchBlockEntity.STATUS_EMPTY -> "empty";
                    default -> "incomplete";
                });
    }

    private void drawBounded(GuiGraphics g,Component text,CbcGcBioWorkbenchLayout.Rect r,int color) {
        if(font.width(text)>Math.max(1,r.width()-6)) {
            var lines=font.split(text,Math.max(1,r.width()-6));
            if(lines.size()*font.lineHeight<=r.height()) {
                wrappedLabels++;
                int y=r.y()+(r.height()-lines.size()*font.lineHeight)/2;
                for(var line:lines){g.drawString(font,line,r.x()+3,y,color,false);y+=font.lineHeight;}
                return;
            }
            clippedTextElements++;
        }
        g.drawString(font,font.plainSubstrByWidth(text.getString(),Math.max(1,r.width()-6)),
                r.x()+3,r.y()+Math.max(0,(r.height()-9)/2),color,false);
    }

    private boolean contains(CbcGcBioWorkbenchLayout.Rect r,double x,double y) {
        return r.contains(x,y);
    }

    private void drawResponsiveStructure(GuiGraphics g) {
        var r=responsiveLayout.structure();
        if(layoutBounds.mode()==CbcGcBioWorkbenchLayout.Mode.WIDE && !responsiveLayout.structure().equals(responsiveLayout.header()))
            g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.type"),r.x()+8,r.y()+6,ACCENT,false);
        var t=layoutBounds.type();
        g.fill(t.x(),t.y(),t.right(),t.bottom(),0xff1b2026);
        drawTab(g,Component.translatable(CbcGcPathogenType.byIndex(menu.data(
                CbcGcBioWorkbenchBlockEntity.DATA_TYPE)).translationKey()),"T",t);
        if(menu.isVirus()) {
            if(layoutBounds.mode()==CbcGcBioWorkbenchLayout.Mode.WIDE && !r.equals(responsiveLayout.header()))g.drawString(font,
                    Component.translatable("screen.cbc_gc.bio_workbench.chassis"),r.x()+8,r.y()+58,ACCENT,false);
            String[] names={"genome","capsid","envelope","surface"};
            for(int i=0;i<4;i++) {
                var p=layoutBounds.chassisSlots().get(i);
                String name=Component.translatable("screen.cbc_gc.bio_workbench.chassis."+names[i]).getString();
                if(layoutBounds.mode()==CbcGcBioWorkbenchLayout.Mode.WIDE && !r.equals(responsiveLayout.header()))
                    g.drawString(font,font.plainSubstrByWidth(name,r.width()-48),p.x()+24,p.y()+4,TEXT,false);
            }
        }
    }

    private void drawResponsivePreviewPanel(GuiGraphics g,CbcGcBioWorkbenchLayout.Rect r) {
        panel(g,r.x(),r.y(),r.width(),r.height());
        if(r.height()>30)g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.appearance"),
                r.x()+6,r.y()+6,ACCENT,false);
        drawResponsivePreview(g,r);
    }

    private boolean canCreateResponsive() {
        for(var supply:SUPPLIES)if(!menu.supplied(supply))return false;
        for(int i=0;i<menu.reagents().size();i++)if(!menu.armReady(i))return false;
        int status=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS);
        int total=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL);
        int progress=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
        return menu.isVirus() && (status==CbcGcBioWorkbenchBlockEntity.STATUS_READY
                || status==CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW)
                && !(total>0 && progress<total) && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).hasItem()
                && networkResult()==net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.READY;
    }
    private net.mcreator.cbcgc.menu.ModuleConnectionRules.Result networkResult() {
        if(workspaceConnections==null)return net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.TOO_FEW;
        boolean[] present=new boolean[workspaceX.length];
        for(int i=0;i<present.length;i++)present[i]=menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem();
        return net.mcreator.cbcgc.menu.ModuleConnectionRules.validate(present,workspaceConnections.activeEdges());
    }
    private Component networkHint() {
        return Component.translatable("screen.cbc_gc.bio_workbench.network."+networkResult().name().toLowerCase(java.util.Locale.ROOT));
    }

    private static final WorkbenchSupply[] SUPPLIES=WorkbenchSupply.values();
    private final ItemStack[] supplyIcons={new ItemStack(CbcGcModItems.TEST_TUBE.get()),
            new ItemStack(CbcGcModItems.BASIC_AMINO_ACID_KIT.get()),new ItemStack(CbcGcModItems.BASIC_NUCLEOTIDE_KIT.get())};

    private Component supplyText(String key,Object... args) {
        return Component.translatable("screen.cbc_gc.supply."+key,args);
    }
    private String quantity(WorkbenchSupply supply) {
        if(menu.working() && supply!=WorkbenchSupply.TUBE)return "✓";
        if(menu.required(supply)==0)return "—";
        return supply.available(menu.getSlot(supply.slot).getItem())+"/"+menu.required(supply);
    }
    private Component checklist(WorkbenchSupply supply) {
        return supplyText(supply.key).copy().append(": "+quantity(supply))
                .withStyle(menu.working() || menu.supplied(supply)?ChatFormatting.GREEN:ChatFormatting.RED);
    }
    private void drawSupplies(GuiGraphics g) {
        var area=layoutBounds.equipment();
        var op=layoutBounds.operationSlots();
        int width=area.width()/4-2;
        for(int i=0;i<4;i++) {
            var p=op.get(i);
            int x=p.x()+8,y=p.y();
            var supply=i==3?null:SUPPLIES[i];
            String key=i==3?"output":supply.key;
            int color=i==3?YELLOW:menu.required(supply)==0?MUTED:menu.working() || menu.supplied(supply)?GREEN:RED;
            g.renderOutline(p.x()-1,y-1,18,18,color);
            var name=supplyText(key);
            if(font.width(name)>width)name=supplyText(key+".short");
            if(font.width(name)<=width)g.drawString(font,name,x-font.width(name)/2,y-14,TEXT,false);
            String count=i==3?"→":quantity(supply);
            if(font.width(count)>width)count="×"+menu.required(supply);
            g.drawString(font,count,x-font.width(count)/2,y+20,color,false);
        }
        if(area.bottom()-op.getFirst().y()>=50) {
            var hint=supplyText(menu.working()?"paid":"hint");
            if(font.width(hint)<=area.width()-8)
                g.drawString(font,hint,area.x()+(area.width()-font.width(hint))/2,area.bottom()-17,MUTED,false);
        }
    }
    private final java.util.Map<WorkbenchReagent,ItemStack> armIcons=new java.util.EnumMap<>(WorkbenchReagent.class);
    private void drawSupplyIcons(GuiGraphics g) {
        if(menu.working())return;
        var reagents=menu.reagents();
        for(int arm=0;arm<reagents.size();arm++) {
            var s=menu.getSlot(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+arm);
            if(!s.hasItem())ghost(g,s,armIcons.computeIfAbsent(reagents.get(arm),WorkbenchReagent::displayTube));
        }
        for(var supply:SUPPLIES) {
            var s=menu.getSlot(supply.slot);
            if(!s.hasItem())ghost(g,s,supplyIcons[supply.ordinal()]);
        }
    }
    private void ghost(GuiGraphics g,Slot s,ItemStack icon) {
        g.renderFakeItem(icon,s.x,s.y);
        g.pose().pushPose();g.pose().translate(0,0,180);
        g.fill(s.x,s.y,s.x+16,s.y+16,0x82172029);
        g.pose().popPose();
    }
    private Component armChecklist(int arm) {
        return menu.reagents().get(arm).requirement(arm).copy()
                .withStyle(menu.working() || menu.armReady(arm)?ChatFormatting.GREEN:ChatFormatting.RED);
    }

    private void drawResponsiveInventory(GuiGraphics g) {
        var create=layoutBounds.create();var clear=layoutBounds.clear();var bar=layoutBounds.progress();
        drawButton(g,create.x(),create.y(),create.width(),create.height(),Component.translatable(
                font.width(Component.translatable("screen.cbc_gc.bio_workbench.create"))<=create.width()-6
                        ?"screen.cbc_gc.bio_workbench.create":"screen.cbc_gc.bio_workbench.nav.create"),canCreateResponsive());
        drawButton(g,clear.x(),clear.y(),clear.width(),clear.height(),Component.translatable(
                "screen.cbc_gc.bio_workbench.clear"),menu.isVirus() && !menu.working());
        int progress=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
        int total=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL);
        g.fill(bar.x(),bar.y(),bar.right(),bar.bottom(),PANEL_BORDER);
        if(total>0)g.fill(bar.x(),bar.y(),bar.x()+(int)(bar.width()*(long)Math.min(progress,total)/total),bar.bottom(),ACCENT);
        var first=layoutBounds.armSlot(0);
        var inventory=layoutBounds.playerSlots().getFirst();
        drawBounded(g,supplyText("arms"),new CbcGcBioWorkbenchLayout.Rect(inventory.x(),first.y(),97,16),TEXT);
        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.REAGENT_COUNT;i++) {
            var p=layoutBounds.armSlot(i);
            g.renderOutline(p.x()-1,p.y()-1,18,18,menu.working() || menu.armReady(i)?GREEN:RED);
        }
        g.fill(inventory.x(),inventory.y()-4,inventory.x()+160,inventory.y()-3,PANEL_BORDER);
        drawSupplies(g);
        int result=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_RESULT);
        if(result!=CbcGcBioWorkbenchBlockEntity.RESULT_NONE)g.drawString(font,font.plainSubstrByWidth(
                Component.translatable(result==CbcGcBioWorkbenchBlockEntity.RESULT_SUCCESS
                        ?"screen.cbc_gc.bio_workbench.success":"screen.cbc_gc.bio_workbench.failure").getString(),bar.width()),
                bar.x(),bar.bottom()+4,result==CbcGcBioWorkbenchBlockEntity.RESULT_SUCCESS?GREEN:RED,false);
        else if(total>0 && progress<total)g.drawString(font,font.plainSubstrByWidth(workStatus(total-progress).getString(),bar.width()),
                bar.x(),bar.bottom()+4,YELLOW,false);
        else {
            var hint=supplyText("counts");
            if(font.width(hint)<=bar.width())g.drawString(font,hint,bar.x(),bar.bottom()+4,MUTED,false);
        }
    }

    private Component workStatus(int remaining) {
        int signal=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_DRIVE);
        if(signal<=0)return Component.translatable(signal<0?"goggles.cbc_gc.filter_basin.overstress"
                :"screen.cbc_gc.bio_workbench.no_rotation");
        return Component.literal(CbcGcLabDrive.time(remaining,signal,true)+" · ")
                .append(Component.translatable("screen.cbc_gc.bio_workbench.progress"));
    }

    private List<Component> responsiveInformationLines() {
        Component[] lines={
                Component.translatable("screen.cbc_gc.bio_workbench.chance").append(": "+menu.data(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE)+"%"),
                Component.translatable("screen.cbc_gc.bio_workbench.module_count",
                        menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULE_COUNT),
                        menu.data(CbcGcBioWorkbenchBlockEntity.DATA_THRESHOLD)),
                Component.translatable("screen.cbc_gc.bio_workbench.status."+
                        switch(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS)) {
                            case CbcGcBioWorkbenchBlockEntity.STATUS_READY -> "ready";
                            case CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW -> "overflow";
                            case CbcGcBioWorkbenchBlockEntity.STATUS_EMPTY -> "empty";
                            default -> "incomplete";
                        })};
        var all=new ArrayList<Component>(List.of(lines));
        String[] keys={"incubation","replication","environment","immune","diagnostic","drug","mutation"};
        int[] values={CbcGcBioWorkbenchBlockEntity.DATA_INCUBATION,CbcGcBioWorkbenchBlockEntity.DATA_REPLICATION,
                CbcGcBioWorkbenchBlockEntity.DATA_ENV,CbcGcBioWorkbenchBlockEntity.DATA_IMMUNE,
                CbcGcBioWorkbenchBlockEntity.DATA_DIAG,CbcGcBioWorkbenchBlockEntity.DATA_DRUG,
                CbcGcBioWorkbenchBlockEntity.DATA_MUTATION};
        for(int i=0;i<keys.length;i++) {
            int value=menu.data(values[i]);
            String formatted=switch(i) {
                case 0 -> value+" min";
                case 1 -> String.format(java.util.Locale.ROOT,"%.2fx",value/100.0);
                case 6 -> String.format(java.util.Locale.ROOT,"%.2f%% / h",value/100.0);
                default -> Integer.toString(value);
            };
            all.add(Component.translatable("screen.cbc_gc.bio_workbench."+keys[i]).append(": "+formatted));
        }
        all.add(Component.translatable("screen.cbc_gc.chassis.extra_stats",
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_COMPATIBILITY_DELTA),
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_HARD_LIMIT)));
        all.add(Component.translatable("screen.cbc_gc.chassis.phase_stats",
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_ENTRY_ENV),menu.data(CbcGcBioWorkbenchBlockEntity.DATA_INCUBATION_ENV)));
        for(var supply:SUPPLIES) {
            all.add(checklist(supply));
            var stack=menu.getSlot(supply.slot).getItem();
            if(stack.getItem() instanceof net.mcreator.cbcgc.item.CbcGcBioKitItem kit)
                all.add(supplyText(supply.key+".risk",kit.quality().lossPercent()));
        }
        for(int i=0;i<menu.reagents().size();i++)all.add(armChecklist(i));
        int validation=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_VALIDATION);
        var errors=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.values();
        if(validation>0 && validation<errors.length)all.add(Component.translatable(
                "message.cbc_gc.chassis."+errors[validation].name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED));
        return all;
    }

    private void drawResponsiveInfo(GuiGraphics g,CbcGcBioWorkbenchLayout.Rect r) {
        int y=r.y()+6;
        var wrapped=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        var all=responsiveInformationLines();
        for(var line:all) {
            var splitLines=font.split(line,r.width()-12);
            if(splitLines.size()>1)wrappedLabels++;
            wrapped.addAll(splitLines);
        }
        int rowHeight=UiDensityProfile.of(densityResolution.effective()).rowHeight();
        int visible=Math.max(1,(r.height()-12)/rowHeight);
        informationMaxScroll=UiInformationScroll.maxOffset(wrapped.size(),visible);
        // Keep the requested offset across resize; only the visible slice is clamped.
        int start=UiInformationScroll.clamp(responsiveInfoScroll,wrapped.size(),visible);
        logicalScissor(g,r.x()+1,r.y()+1,r.right()-1,r.bottom()-1);
        for(int i=start;i<Math.min(wrapped.size(),start+visible);i++,y+=rowHeight)
            g.drawString(font,wrapped.get(i),r.x()+6,y,TEXT,false);
        g.disableScissor();
        if(informationMaxScroll>0) {
            int track=r.height()-8,thumb=Math.max(8,track*visible/Math.max(1,wrapped.size()));
            int thumbY=r.y()+4+(track-thumb)*start/informationMaxScroll;
            g.fill(r.right()-3,r.y()+4,r.right()-1,r.bottom()-4,PANEL_BORDER);
            g.fill(r.right()-3,thumbY,r.right()-1,thumbY+thumb,ACCENT);
        }
    }

    private void drawResponsiveEffects(GuiGraphics g,CbcGcBioWorkbenchLayout.Rect r) {
        panel(g,r.x(),r.y(),r.width(),r.height());
        String[] keys={"intensity","animated","particles","performance"};
        String on=Component.translatable("options.on").getString(),off=Component.translatable("options.off").getString();
        String[] values={effects.intensity()+"%",effects.animated()?on:off,effects.fewerParticles()?on:off,effects.performance()?on:off};
        for(int i=0;i<4;i++)g.drawString(font,font.plainSubstrByWidth(Component.translatable(
                "screen.cbc_gc.bio_workbench.effects."+keys[i],values[i]).getString(),r.width()-12),
                r.x()+6,r.y()+8+i*22,TEXT,false);
    }

    private void drawResponsivePreview(GuiGraphics g,CbcGcBioWorkbenchLayout.Rect r) {
        if(variant(0).isEmpty() && variant(1).isEmpty() && variant(2).isEmpty() && variant(3).isEmpty()) {
            drawTab(g,Component.translatable("screen.cbc_gc.bio_workbench.preview_empty"),"○",r);
            return;
        }
        logicalScissor(g,r.x()+1,r.y()+1,r.right()-1,r.bottom()-1);
        g.pose().pushPose();
        g.pose().translate(r.x()+r.width()/2.0,r.y()+r.height()/2.0,100);
        float scale=(float)net.mcreator.cbcgc.client.ui.UiPreviewFit.scale(r.width(),r.height(),
                variant(1),variant(2),variant(3),appearanceCamera.pitch()+15)*appearanceCamera.zoom();
        g.pose().scale(scale,scale,scale);
        g.pose().mulPose(com.mojang.math.Axis.XP.rotationDegrees(appearanceCamera.pitch()+15));
        g.pose().mulPose(com.mojang.math.Axis.YP.rotationDegrees(appearanceCamera.yaw()+appearanceAutoYaw));
        net.mcreator.cbcgc.client.ui.UiVoxelPreview.draw(g,variant(0),variant(1),variant(2),variant(3));
        g.pose().popPose();g.disableScissor();
    }

    /** Returns true only for UI controls, leaving real inventory clicks to vanilla. */
    private boolean responsiveClick(double mx,double my,int button) {
        if(settingsPopup.open()) {
            if(button==0) {
                int row=settingsPopup.hit(width,height,net.minecraft.Util.getMillis(),mx,my);
                var p=uiPreferences;
                if(row==0 || row==1) {
                    selectedTheme=row==0?CbcGcBioWorkbenchPreferences.Theme.CRIMSON:CbcGcBioWorkbenchPreferences.Theme.ARCTIC;
                    themeTransition.select(row==0?CbcGcBioWorkbenchThemes.CRIMSON:CbcGcBioWorkbenchThemes.ARCTIC,net.minecraft.Util.getMillis());
                } else if(row==2 || row==3) {
                    var bounds=settingsPopup.bounds(width,height,net.minecraft.Util.getMillis());
                    int column=mx<bounds.x()+bounds.width()/2?0:1;
                    changeDensity(UiDensityMode.values()[(row-2)*2+column]);
                } else if(row==4)effects=new CbcGcBioWorkbenchPreferences.Effects(effects.intensity(),!effects.animated(),effects.fewerParticles(),effects.performance());
                else if(row==5)effects=new CbcGcBioWorkbenchPreferences.Effects((effects.intensity()+25)%125,effects.animated(),effects.fewerParticles(),effects.performance());
                else if(row==6 || row==7)uiPreferences=new net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences(
                        p.density(),selectedTheme.name(),effects.animated(),effects.intensity(),
                        row==6?(p.decoration()+25)%125:p.decoration(),row==7?(p.smoothness()+25)%125:p.smoothness());
                else if(row==8) {
                    uiPreferences=net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences.defaults();
                    selectedTheme=CbcGcBioWorkbenchPreferences.Theme.CRIMSON;
                    effects=CbcGcBioWorkbenchPreferences.Effects.defaults();
                    themeTransition.select(CbcGcBioWorkbenchThemes.CRIMSON,net.minecraft.Util.getMillis());
                    changeDensity(UiDensityMode.AUTO);
                } else settingsPopup.setOpen(false,net.minecraft.Util.getMillis());
                uiPreferences=new net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences(uiPreferences.density(),
                        selectedTheme.name(),effects.animated(),effects.intensity(),uiPreferences.decoration(),uiPreferences.smoothness());
                saveUiPreferences();
            }
            return true;
        }
        if(settingsPopup.progress(net.minecraft.Util.getMillis())>.001)return true;
        if(typeMenuOpen) {
            var t=layoutBounds.type();
            int row=(int)(my-t.bottom())/TYPE_ROW;
            if(button==0 && mx>=t.x() && mx<t.right() && my>=t.bottom()
                    && row<CbcGcPathogenType.values().length)
                sendButton(CbcGcBioWorkbenchMenu.BUTTON_TYPE_BASE+row);
            typeMenuOpen=false;return true;
        }
        if(effectsOpen) {
            var r=layoutBounds.effectContent();
            if(button==0 && contains(r,mx,my)) {
                int row=(int)(my-r.y())/22;
                effects=switch(row) {
                    case 0 -> new CbcGcBioWorkbenchPreferences.Effects(effects.intensity()>=100?0:effects.intensity()+25,
                            effects.animated(),effects.fewerParticles(),effects.performance());
                    case 1 -> new CbcGcBioWorkbenchPreferences.Effects(effects.intensity(),!effects.animated(),
                            effects.fewerParticles(),effects.performance());
                    case 2 -> new CbcGcBioWorkbenchPreferences.Effects(effects.intensity(),effects.animated(),
                            !effects.fewerParticles(),effects.performance());
                    case 3 -> new CbcGcBioWorkbenchPreferences.Effects(effects.intensity(),effects.animated(),
                            effects.fewerParticles(),!effects.performance());
                    default -> effects;
                };
                if(preferences!=null)preferences.saveEffects(minecraft.getUser().getProfileId(),effects);
            } else effectsOpen=false;
            return true;
        }
        // The compact header contains real slots: let vanilla handle their hits.
        if(responsiveStructureVisible() && contains(layoutBounds.type(),mx,my) && button==0) {
            typeMenuOpen=true;return true;
        }
        if(responsiveLayout.structure().equals(responsiveLayout.header()))
            for(var p:layoutBounds.chassisSlots())
                if(inside(mx,my,p.x()-1,p.y()-1,18,18))return false;
        if(button==0 && contains(responsiveLayout.header(),mx,my)) {
            if(workspaceDragging>=0 || workspacePanning || appearanceDragging || isQuickCrafting)return true;
            if(contains(layoutBounds.theme(),mx,my) && themeTransition!=null) {
                selectedTheme=selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON
                        ?CbcGcBioWorkbenchPreferences.Theme.ARCTIC:CbcGcBioWorkbenchPreferences.Theme.CRIMSON;
                themeTransition.select(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON
                        ?CbcGcBioWorkbenchThemes.CRIMSON:CbcGcBioWorkbenchThemes.ARCTIC,net.minecraft.Util.getMillis());
                uiPreferences=new net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences(uiPreferences.density(),
                        selectedTheme.name(),effects.animated(),effects.intensity(),uiPreferences.decoration(),uiPreferences.smoothness());
                saveUiPreferences();
            } else if(contains(layoutBounds.effects(),mx,my))settingsPopup.setOpen(true,net.minecraft.Util.getMillis());
            return true;
        }
        if(button==0 && contains(layoutBounds.create(),mx,my)) {
            if(canCreateResponsive())sendButton(CbcGcBioWorkbenchMenu.BUTTON_CREATE);
            return true;
        }
        if(button==0 && contains(layoutBounds.clear(),mx,my)) {
            sendButton(CbcGcBioWorkbenchMenu.BUTTON_CLEAR);
            return true;
        }
        if(button==0 && responsiveStructureVisible() && contains(layoutBounds.type(),mx,my)) {
            typeMenuOpen=true;
            return true;
        }
        if(responsivePreviewVisible() && contains(activePreviewBounds(),mx,my)) {
            if(button==0)appearanceDragging=true;
            if(button==1){appearanceCamera.reset();appearanceAutoYaw=0;}
            return true;
        }
        if(!responsiveWorkspaceVisible() || !menu.isVirus()
                || !inside(mx,my,WS_X,WS_Y,WS_W,WS_H))return false;
        if(button==2){workspacePanning=true;return true;}
        if(handleConnectionClick(mx,my,button))return true;
        int hovered=workspaceItemAt(mx,my);
        if(button==1 && menu.getCarried().isEmpty() && hovered>=0)
            sendButton(CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+hovered*2);
        if(button==0) {
            if(menu.getCarried().isEmpty()){if(hovered>=0)beginWorkspaceDrag(hovered);}
            else {
                var data=net.mcreator.cbcgc.item.CbcGcModuleItem.data(menu.getCarried());
                int index=data==null?-1:CbcGcPathogenModules.indexOf(data.moduleId());
                if(index>=0 && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index).hasItem()) {
                    workspaceX[index]=Math.max(298,Math.min(624,workspaceWorldX(mx)-16));
                    workspaceY[index]=Math.max(86,Math.min(348,workspaceWorldY(my)-16));
                    workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.PLACE,index,0,0,0,workspaceX[index],workspaceY[index]);
                }
            }
        }
        return true;
    }

    private double workspaceWorldX(double screenX) {
        return workspaceProjection().worldX(screenX-leftPos);
    }
    private double workspaceWorldY(double screenY) {
        return workspaceProjection().worldY(screenY-topPos);
    }

    private List<String> workspaceIds() {
        return CbcGcPathogenModules.MVP.stream().map(CbcGcPathogenModules.Module::id).toList();
    }

    public CbcGcBioWorkbenchScreen(CbcGcBioWorkbenchMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        // Screen.width/height are already logical GUI pixels.
        if(uiPreferences==null) {
            var id=minecraft.getUser().getProfileId();
            if(!net.mcreator.cbcgc.config.CbcGcUiClientConfig.hasAccount(id)) {
                var legacy=new CbcGcBioWorkbenchPreferences(minecraft.gameDirectory.toPath().resolve("config").resolve("cbc_gc-workbench"));
                var oldEffects=legacy.loadEffects(id);
                uiPreferences=new net.mcreator.cbcgc.config.CbcGcUiClientConfig.Preferences(UiDensityMode.AUTO,
                        legacy.load(id).name(),oldEffects.animated(),oldEffects.intensity(),100,100);
                saveUiPreferences();
            } else uiPreferences=net.mcreator.cbcgc.config.CbcGcUiClientConfig.load(id);
        }
        layoutBounds=calculateMeasuredBounds(uiPreferences.density());
        layoutAnimator.retarget(layoutBounds,layoutBounds,net.minecraft.Util.getMillis(),0);
        responsiveLayout=layoutBounds.panels();
        imageWidth=width;imageHeight=height;
        super.init();
        if(responsiveSlots==null)responsiveSlots=new CbcGcBioWorkbenchSlotLayout(menu);
        updateResponsiveTabs();
        var workspace=layoutBounds.workspaceContent();
        WS_X=workspace.x();WS_Y=workspace.y();WS_W=workspace.width();WS_H=workspace.height();
        endWorkspaceDrag();workspacePanning=false;appearanceDragging=false;
        isQuickCrafting=false;quickCraftSlots.clear();
        if(!workspaceInitialized) {
            for(int i=0;i<workspaceX.length;i++) {
                workspaceX[i]=315+(i%8)*42;
                workspaceY[i]=112+(i/8)*38;
            }
            workspaceInitialized=true;
        }
        if(workspaceMotion==null)workspaceMotion=new net.mcreator.cbcgc.client.ui.UiWorkspaceMotion(workspaceX,workspaceY);
        if(workspaceConnections==null) {
            workspaceConnections=new net.mcreator.cbcgc.client.ui.UiWorkspaceConnections(
                    CbcGcPathogenModules.MVP.stream().mapToInt(net.mcreator.cbcgc.client.ui.UiWorkspaceConnections::capacity).toArray());
        }
        applySharedWorkspace();
        // init may be called again on window resize; preserve the active transition.
        if(themeTransition==null && minecraft!=null) {
            preferences=new CbcGcBioWorkbenchPreferences(minecraft.gameDirectory.toPath()
                    .resolve("config").resolve("cbc_gc-workbench"));
            selectedTheme=CbcGcBioWorkbenchPreferences.Theme.valueOf(uiPreferences.theme());
            effects=new CbcGcBioWorkbenchPreferences.Effects(uiPreferences.background(),uiPreferences.animated(),false,false);
            var initial=selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON
                    ?CbcGcBioWorkbenchThemes.CRIMSON:CbcGcBioWorkbenchThemes.ARCTIC;
            themeTransition=new net.mcreator.cbcgc.client.ui.UiThemeTransition(initial,400);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        if(adaptive()) {
            net.mcreator.cbcgc.client.ui.UiAmbientBackground.render(graphics,0,0,imageWidth,imageHeight,
                    activeTheme,net.minecraft.Util.getMillis()/1000.0,ambientArctic,effects.intensity()/100f,
                    effects.animated() && !effects.performance(),effects.fewerParticles() || effects.performance());
            var panels=new java.util.LinkedHashSet<CbcGcBioWorkbenchLayout.Rect>();
            panels.add(responsiveLayout.header());panels.add(responsiveLayout.workspace());
            panels.add(responsiveLayout.structure());panels.add(responsiveLayout.information());
            panels.add(layoutBounds.inventoryItems());panels.add(layoutBounds.equipment());panels.add(layoutBounds.controls());
            for(var r:panels)panel(graphics,r.x(),r.y(),r.width(),r.height());
            for(var s:menu.slots)if(s.isActive() && s.x>=0)slot(graphics,s.x-1,s.y-1);
            drawSupplyIcons(graphics);
            return;
        }
        int x = leftPos;
        int y = topPos;

        net.mcreator.cbcgc.client.ui.UiAmbientBackground.render(graphics,x,y,imageWidth,imageHeight,
                activeTheme,net.minecraft.Util.getMillis()/1000.0,ambientArctic,effects.intensity()/100f,
                effects.animated() && !effects.performance(),effects.fewerParticles() || effects.performance());
        panel(graphics, x, y, imageWidth, 42);
        panel(graphics, x + 16, y + 56, 260, 330);
        panel(graphics, x + 290, y + 56, 370, 330);
        panel(graphics, x + 674, y + 56, 270, 330);
        panel(graphics, x + 16, y + 394, 928, 130);
        graphics.fill(x+16,y+40,x+944,y+42,ACCENT);

        // Тип патогена: закрытая плашка с выбранным типом (раскрытый список — в render).
        int typeX = x + TYPE_X;
        int typeY = y + TYPE_Y;
        graphics.fill(typeX, typeY, typeX + TYPE_W, typeY + TYPE_H,
                typeMenuOpen ? 0xFF2F4650 : 0xFF1B2026);
        int typeBorder = typeMenuOpen ? ACCENT : PANEL_BORDER;
        graphics.fill(typeX, typeY, typeX + TYPE_W, typeY + 1, typeBorder);
        graphics.fill(typeX, typeY + TYPE_H - 1, typeX + TYPE_W, typeY + TYPE_H, typeBorder);
        graphics.fill(typeX, typeY, typeX + 1, typeY + TYPE_H, typeBorder);
        graphics.fill(typeX + TYPE_W - 1, typeY, typeX + TYPE_W, typeY + TYPE_H, typeBorder);

        if (menu.isVirus()) {
            // Слоты строения: сверху вниз геном → капсид → оболочка → поверхность.
            for (int i = 0; i < 4; i++) {
                int rowY=y+CHASSIS_Y+i*CHASSIS_STEP;
                graphics.fill(x+34,rowY-4,x+264,rowY+23,(PANEL_BORDER&0x00ffffff)|0x18000000);
                graphics.fill(x+34,rowY-4,x+35,rowY+23,ACCENT);
                slot(graphics, x + 40, y + CHASSIS_Y + i * CHASSIS_STEP);
            }
            // Ниже — окно внешнего вида вируса, он перерисовывается по содержимому слотов.
            panel(graphics, x + PREVIEW_X, y + PREVIEW_Y, PREVIEW_W, PREVIEW_H);
            // Подсветка строки модуля под курсором: клик по строке меняет уровень.
            int hovered = hoveredModuleRow(mouseX, mouseY);
            List<CbcGcPathogenModules.Module> rows=workspaceOpen?List.of():visibleModules();
            for(int i=0;i<rows.size();i++) {
                int rowY=y+MODULE_Y+i*MODULE_ROW;
                int level=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULES
                        +CbcGcPathogenModules.indexOf(rows.get(i).id()));
                int background=i==hovered?0x35ffffff:level>0?0x244f8c70:(i%2==0?0x18000000:0x0a000000);
                graphics.fill(x+294,rowY-1,x+652,rowY+15,background);
                for(int bx:new int[]{578,596,634}) {
                    boolean hot=inside(mouseX,mouseY,x+bx,y+MODULE_Y+i*MODULE_ROW,16,15);
                    graphics.fill(x+bx,rowY,x+bx+15,rowY+14,hot?ACCENT:(PANEL_BORDER&0x00ffffff)|0x80000000);
                }
            }
        }
        // Инвентарь игрока
        for (int i = 0; i < 4; i++) slot(graphics, x + 330 + i * 42, y + 452);
        slot(graphics,x+530,y+452);
        slot(graphics,x+580,y+452);
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                slot(graphics, x + INV_X + col * INV_STEP,
                        y + INV_Y + row * INV_STEP, INV_SLOT);
            }
        }
        for (int col = 0; col < 9; col++) {
            slot(graphics, x + INV_X + col * INV_STEP,
                    y + INV_Y + 3 * INV_STEP + 6, INV_SLOT);
        }
        if (menu.isVirus()) {
            slot(graphics, x + 660, y + 452);
        }
    }

    private void panel(GuiGraphics graphics, int x, int y, int w, int h) {
        int cut=Math.min(5,Math.min(w,h)/2);
        int body=(PANEL_BG&0x00ffffff)|0x90000000;
        graphics.fill(x+cut,y,x+w-cut,y+h,body);
        graphics.fill(x,y+cut,x+cut,y+h-cut,body);
        graphics.fill(x+w-cut,y+cut,x+w,y+h-cut,body);
        for(int i=1;i<cut;i++) {
            int inset=cut-i;
            graphics.fill(x+inset,y+i,x+cut,y+i+1,body);
            graphics.fill(x+w-cut,y+i,x+w-inset,y+i+1,body);
            graphics.fill(x+inset,y+h-i-1,x+cut,y+h-i,body);
            graphics.fill(x+w-cut,y+h-i-1,x+w-inset,y+h-i,body);
        }
        graphics.fill(x+cut,y,x+w-cut,y+1,PANEL_BORDER);
        graphics.fill(x+cut,y+h-1,x+w-cut,y+h,PANEL_BORDER);
        graphics.fill(x,y+cut,x+1,y+h-cut,PANEL_BORDER);
        graphics.fill(x+w-1,y+cut,x+w,y+h-cut,PANEL_BORDER);
        for(int i=0;i<cut;i++) {
            graphics.fill(x+cut-i-1,y+i,x+cut-i,y+i+1,PANEL_BORDER);
            graphics.fill(x+w-cut+i,y+i,x+w-cut+i+1,y+i+1,PANEL_BORDER);
            graphics.fill(x+cut-i-1,y+h-i-1,x+cut-i,y+h-i,PANEL_BORDER);
            graphics.fill(x+w-cut+i,y+h-i-1,x+w-cut+i+1,y+h-i,PANEL_BORDER);
        }
    }

    private void slot(GuiGraphics graphics, int x, int y) {
        slot(graphics, x, y, 18);
    }

    private void slot(GuiGraphics graphics, int x, int y, int size) {
        graphics.fill(x, y, x + size, y + size, PANEL_BORDER);
        graphics.fill(x+1, y+1, x + size-1, y + size-1, PANEL_BG);
        graphics.fill(x+2, y+2, x + size-2, y + 3, (ACCENT&0x00ffffff)|0x50000000);
        graphics.fill(x+1, y + size - 2, x + size-1, y + size-1, 0x70000000);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        if(adaptive()){drawResponsiveLabels(graphics);return;}
        int x = 0;
        int y = 0;
        var font = this.font;

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.title"), 16, 14, TEXT, false);
        var themeLabel=Component.literal(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.ARCTIC?"Arctic":"Crimson");
        graphics.drawString(font,themeLabel,930-font.width(themeLabel),14,ACCENT,false);
        graphics.drawString(font,Component.literal("⚙"),820,14,ACCENT,false);

        CbcGcPathogenType type = CbcGcPathogenType.byIndex(
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_TYPE));
        boolean virus = type == CbcGcPathogenType.VIRUS;

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.type"),
                24, 64, ACCENT, false);
        graphics.drawString(font, Component.translatable(type.translationKey()),
                TYPE_X + 8, TYPE_Y + 6, typeMenuOpen ? TEXT : MUTED, false);
        graphics.drawString(font, "v", TYPE_X + TYPE_W - 14, TYPE_Y + 6, MUTED, false);

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.inventory"),
                INV_X, 405, MUTED, false);
        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.reagents"), 300, 405, MUTED, false);
        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.pathogen_tube"), 430, 405, MUTED, false);

        if (!virus) {
            drawTypePlaceholder(graphics, type);
            return;
        }

        int status = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS);
        Component statusText = switch (status) {
            case CbcGcBioWorkbenchBlockEntity.STATUS_READY -> Component.translatable("screen.cbc_gc.bio_workbench.status.ready");
            case CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW -> Component.translatable("screen.cbc_gc.bio_workbench.status.overflow");
            case CbcGcBioWorkbenchBlockEntity.STATUS_EMPTY -> Component.translatable("screen.cbc_gc.bio_workbench.status.empty");
            default -> Component.translatable("screen.cbc_gc.bio_workbench.status.incomplete");
        };
        int statusColor = status == CbcGcBioWorkbenchBlockEntity.STATUS_READY ? GREEN
                : status == CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW ? YELLOW : RED;
        graphics.drawString(font, statusText, 420, 14, statusColor, false);

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.chassis"),
                24, STRUCTURE_Y, ACCENT, false);
        String[] chassis = {"genome", "capsid", "envelope", "surface"};
        for (int i = 0; i < 4; i++) {
            graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.chassis." + chassis[i]),
                    64, CHASSIS_Y + 5 + i * CHASSIS_STEP, TEXT, false);
        }

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.appearance"),
                PREVIEW_X + 6, PREVIEW_Y + 6, ACCENT, false);
        drawAppearance3d(graphics);

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.modules"), 298, 64, ACCENT, false);
        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.module_count",
                        menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULE_COUNT),
                        menu.data(CbcGcBioWorkbenchBlockEntity.DATA_THRESHOLD)),
                520, 64, MUTED, false);

        if(workspaceOpen) {
            drawInstalledWorkspace(graphics);
        } else {
        drawCategoryTabs(graphics);

        List<CbcGcPathogenModules.Module> visible = visibleModules();
        for (int i = 0; i < visible.size(); i++) {
            CbcGcPathogenModules.Module module = visible.get(i);
            int rowY = MODULE_Y + i * MODULE_ROW;
            int color = categoryColor(module.category());
            graphics.fill(MODULE_X, rowY, MODULE_X + 3, rowY + 12, color);
            int globalIndex = CbcGcPathogenModules.indexOf(module.id());
            ItemStack installed=menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+globalIndex).getItem();
            var iconStack = installed.isEmpty()
                    ? net.mcreator.cbcgc.item.CbcGcModuleItem.create(new net.mcreator.cbcgc.bio.CbcGcModuleData(
                            module.id(),1,net.minecraft.resources.ResourceLocation.withDefaultNamespace("cow"),false,1))
                    : installed;
            graphics.renderItem(iconStack,MODULE_X+5,rowY-1);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(module.translationKey()).getString(), 248),
                    MODULE_X + 25, rowY + 2, TEXT, false);
            int level = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULES + globalIndex);
            graphics.drawString(font, Component.literal("−"), MODULE_X + 300, rowY + 2, TEXT, false);
            graphics.drawString(font, Component.literal(String.valueOf(level)), MODULE_X + 320, rowY + 2, level > 0 ? TEXT : MUTED, false);
            graphics.drawString(font, Component.literal("+"), MODULE_X + 338, rowY + 2, TEXT, false);
            graphics.drawString(font, Component.literal("^"), MODULE_X + 282, rowY + 2, TEXT, false);
        }

        int categorySize = categoryModules().size();
        if (categorySize > MODULE_VISIBLE_ROWS) {
            int trackHeight = MODULE_VISIBLE_ROWS * MODULE_ROW;
            int thumbHeight = trackHeight * MODULE_VISIBLE_ROWS / categorySize;
            int thumbY = MODULE_Y + (trackHeight - thumbHeight) * moduleScroll / (categorySize - MODULE_VISIBLE_ROWS);
            graphics.fill(655, MODULE_Y, 658, MODULE_Y + trackHeight, PANEL_BORDER);
            graphics.fill(655, thumbY, 658, thumbY + thumbHeight, ACCENT);
            graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.scroll",
                    moduleScroll + 1, moduleScroll + visible.size(), categorySize), MODULE_X, 374, MUTED, false);
        }
        }

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.stats"), 682, 64, ACCENT, false);
        int statY = 86;
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.incubation",
                Component.literal(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_INCUBATION) + " min"));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.replication",
                Component.literal(String.format("%.2fx", menu.data(CbcGcBioWorkbenchBlockEntity.DATA_REPLICATION) / 100.0)));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.environment",
                Component.literal(String.valueOf(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_ENV))));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.immune",
                Component.literal(String.valueOf(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_IMMUNE))));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.diagnostic",
                Component.literal(String.valueOf(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_DIAG))));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.drug",
                Component.literal(String.valueOf(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_DRUG))));
        statY = stat(graphics, statY, "screen.cbc_gc.bio_workbench.mutation",
                Component.literal(String.format("%.2f%% / h", menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MUTATION) / 100.0)));
        stat(graphics, statY, "screen.cbc_gc.bio_workbench.chance",
                Component.literal(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_CHANCE) + "%"));
        graphics.drawString(font,Component.translatable("screen.cbc_gc.chassis.extra_stats",
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_COMPATIBILITY_DELTA),
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_HARD_LIMIT)==0?"—":menu.data(CbcGcBioWorkbenchBlockEntity.DATA_HARD_LIMIT)),682,250,MUTED,false);
        graphics.drawString(font,Component.translatable("screen.cbc_gc.chassis.phase_stats",
                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_ENTRY_ENV),menu.data(CbcGcBioWorkbenchBlockEntity.DATA_INCUBATION_ENV)),682,270,MUTED,false);
        int validation=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_VALIDATION);
        var errors=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.values();
        if(validation>0 && validation<errors.length) graphics.drawWordWrap(font,
                Component.translatable("message.cbc_gc.chassis."+errors[validation].name().toLowerCase(java.util.Locale.ROOT)),682,300,245,RED);

        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.kit_cost",
                        menu.data(CbcGcBioWorkbenchBlockEntity.DATA_AMINO_COST),menu.data(CbcGcBioWorkbenchBlockEntity.DATA_NUCLEOTIDE_COST)),
                300, 418, MUTED, false);
        graphics.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.amino_short"),520,438,MUTED,false);
        graphics.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.nucleotide_short"),570,438,MUTED,false);
        drawLossPreview(graphics, CbcGcBioWorkbenchBlockEntity.AMINO_SLOT,520,510);
        drawLossPreview(graphics, CbcGcBioWorkbenchBlockEntity.NUCLEOTIDE_SLOT,580,510);
        graphics.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.loss_preview"),300,510,MUTED,false);
        graphics.drawString(font, Component.translatable("screen.cbc_gc.bio_workbench.output"),
                636, 440, MUTED, false);

        int progress = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
        int total = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL);
        int result = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_RESULT);
        boolean crafting = total > 0 && progress < total && result == CbcGcBioWorkbenchBlockEntity.RESULT_NONE;

        int barX = 300;
        int barY = 492;
        int barW = 360;
        int barH = 10;
        graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF11151A);
        if (total > 0) {
            int filled = Math.max(0, Math.min(barW, barW * progress / total));
            graphics.fill(barX, barY, barX + filled, barY + barH, ACCENT);
        }
        graphics.fill(barX, barY, barX + barW, barY + 1, PANEL_BORDER);
        graphics.fill(barX, barY + barH - 1, barX + barW, barY + barH, PANEL_BORDER);
        graphics.fill(barX, barY, barX + 1, barY + barH, PANEL_BORDER);
        graphics.fill(barX + barW - 1, barY, barX + barW, barY + barH, PANEL_BORDER);

        Component progressText = Component.empty();
        int progressColor = MUTED;
        if (result == CbcGcBioWorkbenchBlockEntity.RESULT_SUCCESS) {
            progressText = Component.translatable("screen.cbc_gc.bio_workbench.success");
            progressColor = GREEN;
        } else if (result == CbcGcBioWorkbenchBlockEntity.RESULT_FAIL) {
            progressText = Component.translatable("screen.cbc_gc.bio_workbench.failure");
            progressColor = RED;
        } else if (crafting) {
            progressText = workStatus(total-progress);
            progressColor = YELLOW;
        }
        graphics.drawString(font, progressText, barX, barY - 12, progressColor, false);

        boolean canCreate = (status == CbcGcBioWorkbenchBlockEntity.STATUS_READY
                || status == CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW)
                && !crafting
                && menu.getSlot(CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT).hasItem()
                && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).hasItem()
                && networkResult()==net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.READY;
        drawButton(graphics, 700, 452, 120, 22, Component.translatable("screen.cbc_gc.bio_workbench.create"), canCreate);
        drawButton(graphics, 830, 452, 100, 22, Component.translatable("screen.cbc_gc.bio_workbench.clear"), true);
    }

    private void drawLossPreview(GuiGraphics graphics, int slot, int x, int y) {
        var stack = menu.getSlot(slot).getItem();
        if (stack.getItem() instanceof net.mcreator.cbcgc.item.CbcGcBioKitItem kit) {
            graphics.drawString(font,Component.literal(kit.quality().lossPercent()+"%"),x,y,YELLOW,false);
        }
    }

    private List<CbcGcPathogenModules.Module> categoryModules() {
        return CbcGcPathogenModules.MVP.stream()
                .filter(module -> module.category() == selectedCategory)
                .toList();
    }

    private List<CbcGcPathogenModules.Module> visibleModules() {
        var all = categoryModules();
        moduleScroll = Math.max(0, Math.min(moduleScroll, Math.max(0, all.size() - MODULE_VISIBLE_ROWS)));
        return all.subList(moduleScroll, Math.min(all.size(), moduleScroll + MODULE_VISIBLE_ROWS));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        return logicalMouseScrolled(mouseX,mouseY,horizontal,vertical);
    }

    private boolean logicalMouseScrolled(double mouseX,double mouseY,double horizontal,double vertical) {
        if(effectsOpen || settingsPopup.open())return true;
        if(adaptive() && responsivePreviewVisible() && contains(activePreviewBounds(),mouseX,mouseY)) {
            if(vertical!=0)appearanceCamera.zoom(Math.pow(1.12,vertical));return true;
        }
        if(adaptive() && contains(layoutBounds.informationContent(),mouseX,mouseY)) {
            if(vertical!=0)responsiveInfoScroll=Math.max(0,Math.min(informationMaxScroll,
                    Math.min(responsiveInfoScroll,informationMaxScroll)+(vertical>0?-2:2)));
            return true;
        }
        if(adaptive() && !responsiveWorkspaceVisible()) {
            return true;
        }
        if(!typeMenuOpen && !demoOpen && menu.isVirus()
                && inside(mouseX,mouseY,leftPos+WS_X,topPos+WS_Y,WS_W,WS_H)) {
            if(vertical!=0)workspaceCamera.zoomAt(workspaceNormalizedX(mouseX),
                    workspaceNormalizedY(mouseY),Math.pow(1.12,vertical));
            return true;
        }
        if(!typeMenuOpen && !demoOpen && menu.isVirus() && inside(mouseX,mouseY,leftPos+PREVIEW_X,topPos+PREVIEW_Y,PREVIEW_W,PREVIEW_H)) {
            if(vertical!=0)appearanceCamera.zoom(vertical>0?1.12:1/1.12);
            return true;
        }
        if(demoOpen && inside(mouseX,mouseY,leftPos+290,topPos+56,370,330)) {
            if(vertical!=0)demoCamera.zoomAt((mouseX-leftPos-290)/370.0,(mouseY-topPos-56)/330.0,
                    vertical>0?1.12:1/1.12);
            return true;
        }
        if (!workspaceOpen && menu.isVirus() && !typeMenuOpen && inside(mouseX, mouseY, leftPos + 290,
                topPos + MODULE_Y, 370, MODULE_VISIBLE_ROWS * MODULE_ROW) && vertical != 0) {
            int max = Math.max(0, categoryModules().size() - MODULE_VISIBLE_ROWS);
            moduleScroll = Math.max(0, Math.min(max, moduleScroll + (vertical > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private void drawCategoryTabs(GuiGraphics graphics) {
        CbcGcPathogenModules.Category[] categories = CbcGcPathogenModules.Category.values();
        for (int i = 0; i < categories.length; i++) {
            CbcGcPathogenModules.Category category = categories[i];
            int x = CATEGORY_X + i * CATEGORY_W;
            boolean active = category == selectedCategory;
            graphics.fill(x, CATEGORY_Y, x + CATEGORY_W, CATEGORY_Y + CATEGORY_H,
                    active ? (ACCENT&0x00ffffff)|0x50000000 : (PANEL_BG&0x00ffffff)|0xd0000000);
            int border = active ? ACCENT : PANEL_BORDER;
            graphics.fill(x, CATEGORY_Y, x + CATEGORY_W, CATEGORY_Y + 1, border);
            graphics.fill(x, CATEGORY_Y + CATEGORY_H - 1, x + CATEGORY_W, CATEGORY_Y + CATEGORY_H, border);
            graphics.fill(x, CATEGORY_Y, x + 1, CATEGORY_Y + CATEGORY_H, border);
            graphics.fill(x + CATEGORY_W - 1, CATEGORY_Y, x + CATEGORY_W, CATEGORY_Y + CATEGORY_H, border);
            if(active)graphics.fill(x+2,CATEGORY_Y+CATEGORY_H-2,x+CATEGORY_W-2,CATEGORY_Y+CATEGORY_H,categoryColor(category));
            Component label = Component.translatable(categoryKey(category));
            int labelWidth = font.width(label);
            int color = active ? TEXT : MUTED;
            if (labelWidth > CATEGORY_W - 6) {
                float scale = (CATEGORY_W - 6f) / labelWidth;
                graphics.pose().pushPose();
                graphics.pose().translate(x + (CATEGORY_W - labelWidth * scale) / 2f,
                        CATEGORY_Y + 4 + (8 - 8 * scale) / 2f, 0);
                graphics.pose().scale(scale, scale, 1f);
                graphics.drawString(font, label, 0, 0, color, false);
                graphics.pose().popPose();
            } else {
                graphics.drawString(font, label, x + (CATEGORY_W - labelWidth) / 2,
                        CATEGORY_Y + 4, color, false);
            }
        }
    }

    private void drawInstalledWorkspace(GuiGraphics g) {
        int count=0;
        logicalScissor(g,leftPos+WS_X,topPos+WS_Y,leftPos+WS_X+WS_W,topPos+WS_Y+WS_H);
        g.pose().pushPose();
        double zoom=workspaceScale();
        var projection=workspaceProjection();
        boolean[] present=new boolean[workspaceX.length];
        for(int i=0;i<present.length;i++)present[i]=menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem();
        int[] components=workspaceConnections==null?new int[present.length]:workspaceConnections.components(present);
        if(workspaceConnections!=null)for(var edge:workspaceConnections.edges()) {
                int i=edge.a(),j=edge.b();
                if(!menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem()
                        || !menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+j).hasItem())continue;
                    double decoration=uiPreferences==null?1:uiPreferences.decoration()/100.0;
                    double opacity=edge.opacity()*decoration;
                if(opacity>.005) {
                    var a=workspaceAnchor(i,edge.slotA());var b=workspaceAnchor(j,edge.slotB());
                    net.mcreator.cbcgc.client.ui.UiConnectionRenderer.draw(g,
                              a.x(),a.y(),b.x(),b.y(),workspaceSag(edge),
                            ((int)Math.round(190*opacity)<<24)|(workspaceComponentColor(components[i])&0xffffff),
                            net.mcreator.cbcgc.client.ui.UiConnectionRenderer.strokeWidth(zoom));
                }
        }
        for(int i=0;i<workspaceX.length;i++) {
            ItemStack stack=menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).getItem();
            if(stack.isEmpty())continue;
            count++;
            var motion=workspaceMotion.item(i);
            float px=(float)projection.screenX(motion.x()+16),py=(float)projection.screenY(motion.y()+16);
            g.pose().pushPose();
            g.pose().translate(px,py,0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float)motion.angle()));
            float scale=(float)(2*zoom*(1+workspaceMotion.lift(i)*.06));
            g.pose().scale(scale,scale,1);
            g.renderItem(stack,-8,-8);
            g.pose().popPose();
            if(workspaceLocks[i]==2) {
                int bx=(int)px,by=(int)(py-20*zoom);
                g.fill(bx-3,by-2,bx+3,by+3,0xffeab75c);
                g.fill(bx-2,by-5,bx+2,by-2,0xffeab75c);
                g.fill(bx-1,by-4,bx+1,by-2,PANEL_BG);
            }
        }
        if(workspaceConnections!=null)for(int i=0;i<workspaceX.length;i++) {
            if(!menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem())continue;
            for(int slot=0;slot<workspaceConnections.capacity(i);slot++) {
                var anchor=workspaceAnchor(i,slot);
                int ax=(int)Math.round(anchor.x()),ay=(int)Math.round(anchor.y());
                boolean selected=selectedWorkspaceAnchor!=null && selectedWorkspaceAnchor.module()==i && selectedWorkspaceAnchor.slot()==slot;
                int color=selected?0xffffffff:workspaceComponentColor(components[i]);
                // Smaller visual marker; keep the existing generous click target.
                g.pose().pushPose();g.pose().translate(anchor.x(),anchor.y(),0);g.pose().scale(.75f,.75f,1);
                g.fill(-3,-3,3,3,PANEL_BG);
                if(workspaceConnections.edgeAt(i,slot)!=null || selected)
                    g.fill(-2,-2,2,2,color);
                else {
                    g.fill(-2,-2,2,-1,color);g.fill(-2,1,2,2,color);
                    g.fill(-2,-1,-1,1,color);g.fill(1,-1,2,1,color);
                }
                g.pose().popPose();
            }
            var motion=workspaceMotion.item(i);
            int cx=(int)Math.round(projection.screenX(motion.x()+16)),cy=(int)Math.round(projection.screenY(motion.y()+16));
            String ports=workspaceConnections.activeDegree(i)+"/"+workspaceConnections.capacity(i);
            // Badge stays inside the icon footprint, not in the next module's contact area.
            g.pose().pushPose();g.pose().translate(cx,cy+8*zoom,0);g.pose().scale((float)(.65*zoom),(float)(.65*zoom),1);
            int tx=-font.width(ports)/2;
            g.fill(tx-2,-1,tx+font.width(ports)+2,10,PANEL_BG);
            g.drawString(font,ports,tx,0,workspaceComponentColor(components[i]),false);
            g.pose().popPose();
        }
        if(selectedWorkspaceAnchor!=null && present[selectedWorkspaceAnchor.module()]) {
            var a=workspaceAnchor(selectedWorkspaceAnchor.module(),selectedWorkspaceAnchor.slot());
            net.mcreator.cbcgc.client.ui.UiConnectionRenderer.draw(g,a.x(),a.y(),
                    workspaceMouseX-leftPos,workspaceMouseY-topPos,0,0xCCFFFFFF,
                    net.mcreator.cbcgc.client.ui.UiConnectionRenderer.strokeWidth(zoom));
        } else selectedWorkspaceAnchor=null;
        g.pose().popPose();
        if(count>0) {
            Component state=selectedWorkspaceAnchor==null?Component.translatable("screen.cbc_gc.bio_workbench.network.short."
                    +networkResult().name().toLowerCase(java.util.Locale.ROOT)):
                    Component.translatable("screen.cbc_gc.bio_workbench.network.choose_target");
            int sx=WS_X+5,sy=WS_Y+WS_H-13;
            g.fill(sx-2,sy-1,sx+font.width(state)+2,sy+10,PANEL_BG);
            g.drawString(font,state,sx,sy,networkResult()==net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.READY?GREEN:RED,false);
        }
        g.disableScissor();
        if(count==0) {
            Component hint=Component.translatable("screen.cbc_gc.bio_workbench.workspace_empty");
            g.drawWordWrap(font,hint,WS_X+6,WS_Y+20,Math.max(20,WS_W-12),MUTED);
        }
        g.drawString(font,"?",responsiveLayout.workspace().right()-16,responsiveLayout.workspace().y()+7,MUTED,false);
    }
    private net.mcreator.cbcgc.client.ui.UiRadialAnchor.Point workspaceAnchor(int module,int slot) {
        var motion=workspaceMotion.item(module);var p=workspaceProjection();
        return workspaceConnections.anchor(module,slot).point(p.screenX(motion.x()+16),p.screenY(motion.y()+16),
                16*workspaceScale()*(1+workspaceMotion.lift(module)*.06),Math.toRadians(motion.angle()));
    }
    private int workspaceComponentColor(int component) {
        return net.mcreator.cbcgc.client.ui.UiWorkspaceConnections.componentColor(Math.max(0,component));
    }
    private double workspaceSag(net.mcreator.cbcgc.client.ui.UiWorkspaceConnections.Edge edge) {
        double decoration=uiPreferences==null?1:uiPreferences.decoration()/100.0;
        double sway=effects.animated() && !effects.performance()
                ?Math.sin(net.minecraft.Util.getMillis()/900.0+edge.a()*1.7+edge.b())*3*decoration:0;
        return (8+sway)*workspaceScale();
    }
    private boolean handleConnectionClick(double mouseX,double mouseY,int button) {
        if(workspaceConnections==null || !menu.getCarried().isEmpty() || (button!=0 && button!=1))return false;
        int total=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL),progress=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
        if(total>0 && progress<total)return false;
        double x=mouseX-leftPos,y=mouseY-topPos;
        WorkspaceAnchorHit hit=null;double nearest=Math.pow(Math.max(5,5*workspaceScale()),2);
        for(int i=0;i<workspaceX.length;i++)if(menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem())
            for(int slot=0;slot<workspaceConnections.capacity(i);slot++) {
                var p=workspaceAnchor(i,slot);double d=Math.pow(x-p.x(),2)+Math.pow(y-p.y(),2);
                if(d<nearest){nearest=d;hit=new WorkspaceAnchorHit(i,slot);}
            }
        if(button==1) {
            if(hit!=null) {
                workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.DISCONNECT,hit.module(),hit.slot(),0,0,0,0);
                selectedWorkspaceAnchor=null;return true;
            }
            if(selectedWorkspaceAnchor!=null){selectedWorkspaceAnchor=null;return true;}
            // Only hit exposed wire, never steal an ordinary module extraction click.
            if(workspaceItemAt(mouseX,mouseY)>=0)return false;
            for(var edge:workspaceConnections.edges())if(edge.active()) {
                var a=workspaceAnchor(edge.a(),edge.slotA());var b=workspaceAnchor(edge.b(),edge.slotB());
                if(net.mcreator.cbcgc.client.ui.UiConnectionRenderer.distance(
                        x,y,a.x(),a.y(),b.x(),b.y(),workspaceSag(edge))<=5) {
                    workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.DISCONNECT,edge.a(),edge.slotA(),0,0,0,0);
                    return true;
                }
            }
            return false;
        }
        if(selectedWorkspaceAnchor==null) {
            if(hit==null)return false;
            selectedWorkspaceAnchor=hit;workspaceDragging=-1;return true;
        }
        int target=hit==null?workspaceItemAt(mouseX,mouseY):hit.module();
        if(target<0 || selectedWorkspaceAnchor.equals(hit)){selectedWorkspaceAnchor=null;return true;}
        workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.CONNECT,
                selectedWorkspaceAnchor.module(),selectedWorkspaceAnchor.slot(),target,hit==null?-1:hit.slot(),0,0);
        selectedWorkspaceAnchor=null;
        return true;
    }

    private static String categoryKey(CbcGcPathogenModules.Category category) {
        return "screen.cbc_gc.bio_workbench.category." + category.name().toLowerCase();
    }

    private static int categoryColor(CbcGcPathogenModules.Category category) {
        return switch (category) {
            case SYMPTOMS -> 0xFFE0A060;
            case TRANSMISSION -> 0xFF60C0E0;
            case RESISTANCE -> 0xFF80C080;
            case STEALTH -> 0xFFB080E0;
            case LIFECYCLE -> 0xFFE0D060;
        };
    }

    private int stat(GuiGraphics graphics, int y, String key, Component value) {
        graphics.drawString(font, Component.translatable(key), 682, y, MUTED, false);
        int width = font.width(value);
        graphics.drawString(font, value, 930 - width, y, TEXT, false);
        return y + 20;
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int w, int h, Component label, boolean enabled) {
        int fill = enabled ? 0xFF2F4650 : 0xFF2A2D31;
        int border = enabled ? ACCENT : 0xFF4A5560;
        graphics.fill(x, y, x + w, y + h, fill);
        graphics.fill(x, y, x + w, y + 1, border);
        graphics.fill(x, y + h - 1, x + w, y + h, border);
        graphics.fill(x, y, x + 1, y + h, border);
        graphics.fill(x + w - 1, y, x + w, y + h, border);
        int color = enabled ? TEXT : 0xFF777777;
        if(adaptive() && font.width(label)>w-6) {
            iconFallbackCount++;
            graphics.drawString(font,label.getString().isEmpty()?"?":label.getString().substring(0,1),
                    x+(w-6)/2,y+(h-9)/2,color,false);
        } else graphics.drawString(font, label, x + (w - font.width(label)) / 2, y + (h-9)/2, color, false);
    }

    private void drawVirus(GuiGraphics graphics, int cx, int cy, int radius) {
        String genome = variant(0);
        String capsid = variant(1);
        String envelope = variant(2);
        String surface = variant(3);
        if (genome.isEmpty() && capsid.isEmpty() && envelope.isEmpty() && surface.isEmpty()) {
            dashedCircle(graphics, cx, cy, radius, VIRUS_EMPTY);
            graphics.drawString(font, "?", cx - 2, cy - 4, VIRUS_EMPTY, false);
            return;
        }

        int capsidColor = "helical".equals(capsid) ? VIRUS_HELICAL : VIRUS_CAPSID;
        if ("lipid".equals(envelope) || "double_layer".equals(envelope)) {
            ring(graphics, cx, cy, radius, radius - 4, VIRUS_ENVELOPE);
        }
        if("double_layer".equals(envelope)) ring(graphics,cx,cy,radius-6,radius-8,VIRUS_RNA);
        if("pseudo".equals(envelope)) dashedCircle(graphics,cx,cy,radius,VIRUS_ENVELOPE);
        int capsidRadius = Math.max(8, !envelope.isEmpty() && !"naked".equals(envelope) ? radius - 9 : radius - 1);
        if ("icosahedral".equals(capsid)) {
            hexagon(graphics, cx, cy, capsidRadius, capsidColor);
        } else if ("helical".equals(capsid)) {
            coil(graphics, cx, cy, capsidRadius, VIRUS_HELICAL);
        } else if("bullet".equals(capsid)) {
            polygon(graphics,new int[]{cx,cx+capsidRadius/2,cx+capsidRadius/2,cx-capsidRadius/2,cx-capsidRadius/2},
                    new int[]{cy-capsidRadius,cy-capsidRadius/2,cy+capsidRadius,cy+capsidRadius,cy-capsidRadius/2},capsidColor);
        } else if("brick".equals(capsid)) {
            graphics.fill(cx-capsidRadius,cy-capsidRadius/2,cx+capsidRadius,cy+capsidRadius/2,capsidColor);
            graphics.fill(cx-capsidRadius+2,cy-capsidRadius/2+2,cx+capsidRadius-2,cy+capsidRadius/2-2,0xFF321B24);
        } else if("conical".equals(capsid)) {
            polygon(graphics,new int[]{cx,cx+capsidRadius,cx-capsidRadius},new int[]{cy-capsidRadius,cy+capsidRadius,cy+capsidRadius},capsidColor);
        } else if("pleomorphic".equals(capsid)) {
            int[] xs=new int[8],ys=new int[8];
            for(int i=0;i<8;i++) { double a=i*Math.PI/4; double r=capsidRadius*(i%2==0?1:.7); xs[i]=cx+(int)(Math.cos(a)*r); ys[i]=cy+(int)(Math.sin(a)*r); }
            polygon(graphics,xs,ys,capsidColor);
        } else {
            circle(graphics, cx, cy, capsidRadius, capsidColor);
        }

        int inner = Math.max(5, capsidRadius - 6);
        if ("dsdna".equals(genome) || "dsrna".equals(genome)) {
            doubleHelix(graphics, cx, cy, inner, "dsdna".equals(genome)?VIRUS_DNA:VIRUS_RNA);
        } else if(!genome.isEmpty()) {
            singleStrand(graphics, cx, cy, inner, "ssdna".equals(genome)?VIRUS_DNA:"ssrna_rt".equals(genome)?VIRUS_ENZYME:VIRUS_RNA);
            if(!"ssdna".equals(genome)) graphics.drawString(font,"ssrna_rt".equals(genome)?"RT":"ssrna_minus".equals(genome)?"−":"+",cx-3,cy+inner/2,TEXT,false);
        }

        if ("enzymatic".equals(surface)) {
            spikes(graphics, cx, cy, radius, 8, true, VIRUS_ENZYME);
        } else if ("classic".equals(surface)) {
            spikes(graphics, cx, cy, radius, 5, false, VIRUS_SPIKE);
        } else if("double_lock".equals(surface)) {
            spikes(graphics,cx,cy,radius,6,true,VIRUS_DNA);
        } else if("glycan".equals(surface)) {
            for(int i=0;i<8;i++) { double a=i*Math.PI/4; circle(graphics,cx+(int)(Math.cos(a)*(radius+3)),cy+(int)(Math.sin(a)*(radius+3)),3,VIRUS_ENZYME); }
        }
    }

    private void drawAppearance3d(GuiGraphics g) {
        int cx=PREVIEW_X+PREVIEW_W/2,cy=PREVIEW_Y+61;
        g.drawString(font,"R",PREVIEW_X+PREVIEW_W-14,PREVIEW_Y+6,MUTED,false);
        if(variant(0).isEmpty() && variant(1).isEmpty() && variant(2).isEmpty() && variant(3).isEmpty()) {
            Component empty=Component.translatable("screen.cbc_gc.bio_workbench.preview_empty");
            g.drawString(font,empty,cx-font.width(empty)/2,cy-4,MUTED,false);
            return;
        }
        g.flush();
        logicalScissor(g,leftPos+PREVIEW_X+1,topPos+PREVIEW_Y+16,
                leftPos+PREVIEW_X+PREVIEW_W-1,topPos+PREVIEW_Y+PREVIEW_H-1);
        g.pose().pushPose();g.pose().translate(cx,cy,100);
        float scale=24*appearanceCamera.zoom();g.pose().scale(scale,scale,scale);
        g.pose().mulPose(com.mojang.math.Axis.XP.rotationDegrees(appearanceCamera.pitch()+15));
        g.pose().mulPose(com.mojang.math.Axis.YP.rotationDegrees(appearanceCamera.yaw()+appearanceAutoYaw));
        net.mcreator.cbcgc.client.ui.UiVoxelPreview.draw(g,variant(0),variant(1),variant(2),variant(3));
        g.pose().popPose();g.disableScissor();
    }

    private String variant(int slot) {
        ItemStack stack = menu.getSlot(slot).getItem();
        if (stack.getItem() instanceof CbcGcChassisItem chassis) {
            return chassis.getVariant();
        }
        return "";
    }

    private static void circle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int dy = -radius; dy <= radius; dy++) {
            int dx = (int) Math.sqrt(radius * radius - dy * dy);
            graphics.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    private static void ring(GuiGraphics graphics, int cx, int cy, int outer, int inner, int color) {
        for (int dy = -outer; dy <= outer; dy++) {
            int ox = (int) Math.sqrt(outer * outer - dy * dy);
            if (Math.abs(dy) <= inner) {
                int ix = (int) Math.sqrt(Math.max(0, inner * inner - dy * dy));
                graphics.fill(cx - ox, cy + dy, cx - ix, cy + dy + 1, color);
                graphics.fill(cx + ix + 1, cy + dy, cx + ox + 1, cy + dy + 1, color);
            } else {
                graphics.fill(cx - ox, cy + dy, cx + ox + 1, cy + dy + 1, color);
            }
        }
    }

    private static void coil(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        // Спиральный (стержневой) капсид: вытянутая капсула с наклонными витками.
        // Раньше здесь рисовалась синусоида внутри круга, поэтому силуэт оставался
        // круглым и спираль не читалась.
        int halfH = radius;
        int halfW = Math.max(6, (int) Math.round(radius * 0.62));
        int flat = halfH - halfW;

        // Контур капсулы.
        for (int y = -halfH; y <= halfH; y++) {
            int dx = capsuleHalfWidth(y, halfW, flat);
            graphics.fill(cx - dx, cy + y, cx - dx + 1, cy + y + 1, color);
            graphics.fill(cx + dx, cy + y, cx + dx + 1, cy + y + 1, color);
        }

        // Наклонные витки спирали, обрезанные по капсуле.
        for (int start = -halfH + 5; start <= halfH - 5; start += 8) {
            for (int i = -halfW; i <= halfW; i++) {
                int y = start + (int) Math.round((i + halfW) * 0.45);
                if (Math.abs(i) > capsuleHalfWidth(y, halfW, flat) - 1) {
                    continue;
                }
                graphics.fill(cx + i, cy + y, cx + i + 2, cy + y + 2, color);
            }
        }
    }

    private static int capsuleHalfWidth(int y, int halfW, int flat) {
        int dy = Math.abs(y) - flat;
        if (dy <= 0) {
            return halfW;
        }
        return (int) Math.round(Math.sqrt(Math.max(0, halfW * halfW - dy * dy)));
    }

    private static void hexagon(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        int[] xs = new int[6];
        int[] ys = new int[6];
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI / 3.0 * i + Math.PI / 6.0;
            xs[i] = (int) Math.round(cx + Math.cos(angle) * radius);
            ys[i] = (int) Math.round(cy + Math.sin(angle) * radius);
        }
        polygon(graphics, xs, ys, color);
    }

    private static void polygon(GuiGraphics graphics, int[] xs, int[] ys, int color) {
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int y : ys) {
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }
        for (int y = minY; y <= maxY; y++) {
            int xMin = Integer.MAX_VALUE;
            int xMax = Integer.MIN_VALUE;
            for (int i = 0; i < xs.length; i++) {
                int j = (i + 1) % xs.length;
                if ((ys[i] <= y && ys[j] > y) || (ys[j] <= y && ys[i] > y)) {
                    double t = (double) (y - ys[i]) / (ys[j] - ys[i]);
                    int x = (int) Math.round(xs[i] + t * (xs[j] - xs[i]));
                    xMin = Math.min(xMin, x);
                    xMax = Math.max(xMax, x);
                }
            }
            if (xMin <= xMax) {
                graphics.fill(xMin, y, xMax + 1, y + 1, color);
            }
        }
    }

    private static void doubleHelix(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int x = -radius; x <= radius; x++) {
            int limit = (int) Math.sqrt(radius * radius - x * x);
            int y1 = (int) Math.round(Math.sin(x * 0.22) * radius * 0.55);
            int y2 = -y1;
            if (Math.abs(y1) <= limit) {
                graphics.fill(cx + x, cy + y1, cx + x + 1, cy + y1 + 1, color);
            }
            if (Math.abs(y2) <= limit) {
                graphics.fill(cx + x, cy + y2, cx + x + 1, cy + y2 + 1, color);
            }
            if (x % 5 == 0 && y1 != y2) {
                int from = Math.min(y1, y2);
                int to = Math.max(y1, y2);
                graphics.fill(cx + x, cy + from, cx + x + 1, cy + to + 1, color);
            }
        }
    }

    private static void singleStrand(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int x = -radius; x <= radius; x++) {
            int limit = (int) Math.sqrt(radius * radius - x * x);
            int y = (int) Math.round(Math.sin(x * 0.22) * radius * 0.6);
            if (Math.abs(y) <= limit) {
                graphics.fill(cx + x, cy + y, cx + x + 1, cy + y + 1, color);
            }
        }
    }

    private static void spikes(GuiGraphics graphics, int cx, int cy, int radius, int length,
                               boolean forked, int color) {
        int count = 12;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2.0 * i / count;
            double dx = Math.cos(angle);
            double dy = Math.sin(angle);
            for (int step = 0; step < length; step++) {
                int x = (int) Math.round(cx + dx * (radius + step));
                int y = (int) Math.round(cy + dy * (radius + step));
                graphics.fill(x, y, x + 2, y + 2, color);
            }
            if (forked) {
                for (int branch = -1; branch <= 1; branch += 2) {
                    double branchAngle = angle + branch * 0.5;
                    for (int step = 1; step <= 3; step++) {
                        int x = (int) Math.round(cx + dx * (radius + length - 1)
                                + Math.cos(branchAngle) * step);
                        int y = (int) Math.round(cy + dy * (radius + length - 1)
                                + Math.sin(branchAngle) * step);
                        graphics.fill(x, y, x + 1, y + 1, color);
                    }
                }
            }
        }
    }

    private static void dashedCircle(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        for (int i = 0; i < 48; i++) {
            if (i % 2 != 0) {
                continue;
            }
            double angle = Math.PI * 2.0 * i / 48.0;
            int x = (int) Math.round(cx + Math.cos(angle) * radius);
            int y = (int) Math.round(cy + Math.sin(angle) * radius);
            graphics.fill(x, y, x + 1, y + 1, color);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        clippedTextElements=0;
        wrappedLabels=0;iconFallbackCount=0;
        var animated=layoutAnimator.at(net.minecraft.Util.getMillis());
        if(animated!=null && !animated.equals(layoutBounds))adoptBounds(animated);
        renderLogical(graphics,mouseX,mouseY,partialTick);
        if(debugLayout)drawLayoutDebug(graphics);
    }

    private void drawLayoutDebug(GuiGraphics g) {
        g.pose().pushPose();g.pose().translate(0,0,700);
        String[] names={"header","structure","workspace","information","inventory","preview","workspace-content"};
        var rects=new CbcGcBioWorkbenchLayout.Rect[]{responsiveLayout.header(),responsiveLayout.structure(),
                responsiveLayout.workspace(),responsiveLayout.information(),responsiveLayout.inventory(),
                layoutBounds.preview(),layoutBounds.workspaceContent()};
        for(int i=0;i<rects.length;i++) {
            var r=rects[i];int color=0xff00ff80+i*0x190010;
            g.renderOutline(r.x(),r.y(),r.width(),r.height(),color);
            g.drawString(font,names[i]+" "+r.width()+"x"+r.height(),r.x()+2,r.y()+2,color,true);
        }
        for(var s:menu.slots)if(s.isActive() && s.x>=0)g.renderOutline(s.x,s.y,16,16,0xffffff00);
        var lines=new ArrayList<String>();
        lines.add("GUI "+width+"x"+height+" | "+layoutBounds.mode()+" | clipped text: "+clippedTextElements);
        lines.add(layoutBounds.selectionReason());
        lines.add("Selected Density: "+densityResolution.selected()+" | Effective Density: "+densityResolution.effective());
        lines.add("Available Space: "+width+"x"+height+" | wrappedLabels "+wrappedLabels+
                " | clippedLabels "+clippedTextElements+" | iconFallbackCount "+iconFallbackCount);
        lines.add(densityResolution.reason());
        lines.add(String.format(java.util.Locale.ROOT,"Docked body area %.1f%% | preview fit %.1f px/unit (no fixed cap)",
                layoutBounds.dockedAreaPercent(),net.mcreator.cbcgc.client.ui.UiPreviewFit.scale(
                        layoutBounds.preview().width(),layoutBounds.preview().height(),variant(1),variant(2),variant(3),appearanceCamera.pitch()+15)));
        for(var usage:layoutBounds.usage()) {
            lines.add(String.format(java.util.Locale.ROOT,"%s %dx%d | useful %dx%d = %.1f%% | min/pref %d/%d",
                    usage.name(),usage.outer().width(),usage.outer().height(),usage.useful().width(),
                    usage.useful().height(),usage.percent(),usage.spec().min(),usage.spec().preferred()));
        }
        lines.add("Information scroll "+responsiveInfoScroll+"/"+informationMaxScroll+" | all views visible");
        int overlayWidth=Math.min(width-16,520),dy=responsiveLayout.header().bottom()+4;
        var wrapped=new ArrayList<net.minecraft.util.FormattedCharSequence>();
        for(var line:lines)wrapped.addAll(font.split(Component.literal(line),overlayWidth-8));
        g.fill(8,dy,8+overlayWidth,Math.min(height-20,dy+wrapped.size()*10+8),0xe8000000);
        for(var line:wrapped) {
            if(dy+14>=height-20)break;
            g.drawString(font,line,12,dy+4,0xffffffff,false);dy+=10;
        }
        g.fill(6,height-18,Math.min(width-6,500),height-4,0xe0000000);
        g.drawString(font,"F8 | GUI "+width+"x"+height+" | "+layoutBounds.mode()
                +" | slots 16x16, step "+layoutBounds.slotStep()+" | camera "+String.format(java.util.Locale.ROOT,"%.2f",workspaceCamera.zoom()),
                8,height-15,0xffffffff,false);
        g.pose().popPose();
    }

    private void renderLogical(GuiGraphics graphics,int mouseX,int mouseY,float partialTick) {
        applySharedWorkspace();
        if(workspaceDragging>=0 && net.minecraft.Util.getMillis()-workspaceLastMove>=100) {
            workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.MOVE,workspaceDragging,0,0,0,
                    workspaceX[workspaceDragging],workspaceY[workspaceDragging]);
            workspaceLastMove=net.minecraft.Util.getMillis();
        }
        workspaceMouseX=mouseX;workspaceMouseY=mouseY;
        if(themeTransition!=null) {
            var theme=themeTransition.at(net.minecraft.Util.getMillis());
            activeTheme=theme;
            themeBackground=theme.background();PANEL_BG=theme.panel();PANEL_BORDER=theme.border();
            TEXT=theme.text();ACCENT=theme.accent();
            MUTED=net.mcreator.cbcgc.client.ui.UiTheme.blend(
                    new net.mcreator.cbcgc.client.ui.UiTheme(theme.text(),0,0,0,0,0),
                    new net.mcreator.cbcgc.client.ui.UiTheme(theme.border(),0,0,0,0,0),.4f).background();
            long now=net.minecraft.Util.getMillis();
            float dt=ambientLastFrame==0?0:Math.min(.05f,(now-ambientLastFrame)/1000f);
            ambientLastFrame=now;
            if(demoOpen)demo.update(dt);
            if(workspaceMotion!=null) {
                boolean[] present=new boolean[workspaceX.length];
                for(int i=0;i<present.length;i++)
                    present[i]=menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem();
                var contactProjection=workspaceProjection();
                boolean[] held=new boolean[present.length];
                for(int i=0;i<held.length;i++)held[i]=workspaceLocks[i]!=0;
                workspaceMotion.update(workspaceX,workspaceY,present,held,dt);
                if(workspaceConnections!=null) {
                    double[] centersX=new double[present.length],centersY=new double[present.length];
                    for(int i=0;i<present.length;i++) {
                        var motion=workspaceMotion.item(i);
                        centersX[i]=contactProjection.screenX(motion.x()+16)/workspaceScale();
                        centersY[i]=contactProjection.screenY(motion.y()+16)/workspaceScale();
                    }
                    workspaceConnections.animate(centersX,centersY,dt);
                }
            }
            if(!appearanceDragging && effects.animated() && !effects.performance())
                appearanceAutoYaw=(appearanceAutoYaw+dt*15*uiPreferences.decoration()/100f)%360;
            float target=selectedTheme==CbcGcBioWorkbenchPreferences.Theme.ARCTIC?1f:0f;
            ambientArctic+=(target-ambientArctic)*(1-(float)Math.exp(-dt*8));
        }
        super.render(graphics, mouseX, mouseY, partialTick);
        if(adaptive()) {
            if(settingsPopup.progress(net.minecraft.Util.getMillis())>.001) {
                drawSettingsPopup(graphics);
                return;
            }
            if(effectsOpen) {
                drawResponsiveEffects(graphics,layoutBounds.effectContent());return;
            }
            if(typeMenuOpen) {
                var t=layoutBounds.type();
                graphics.pose().pushPose();graphics.pose().translate(0,0,350);
                var types=CbcGcPathogenType.values();
                for(int i=0;i<types.length;i++) {
                    int rowY=t.bottom()+i*TYPE_ROW;
                    graphics.fill(t.x(),rowY,t.right(),rowY+TYPE_ROW,PANEL_BG|0xff000000);
                    graphics.drawString(font,Component.translatable(types[i].translationKey()),t.x()+4,rowY+4,TEXT,false);
                }
                graphics.pose().popPose();return;
            }
            if(!renderSupplyHint(graphics,mouseX,mouseY)) {
                renderTooltip(graphics,mouseX,mouseY);
                if(hoveredSlot!=null && !hoveredSlot.hasItem() && menu.getCarried().isEmpty())
                    renderResponsiveSlotHint(graphics,mouseX,mouseY);
            }
            if(responsiveWorkspaceVisible() && workspaceDragging<0 && selectedWorkspaceAnchor==null && menu.getCarried().isEmpty()) {
                int hovered=workspaceItemAt(mouseX,mouseY);
                if(hovered>=0)graphics.renderTooltip(font,menu.getSlot(
                        CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+hovered).getItem(),mouseX,mouseY);
            }
            if(contains(layoutBounds.theme(),mouseX,mouseY))
                graphics.renderComponentTooltip(font,List.of(Component.literal(selectedTheme.name())),mouseX,mouseY);
            if(contains(layoutBounds.effects(),mouseX,mouseY))
                graphics.renderComponentTooltip(font,List.of(settingText("title")),mouseX,mouseY);
            if(contains(layoutBounds.type(),mouseX,mouseY))graphics.renderComponentTooltip(font,List.of(
                    Component.translatable(CbcGcPathogenType.byIndex(menu.data(CbcGcBioWorkbenchBlockEntity.DATA_TYPE)).translationKey())),mouseX,mouseY);
            if(contains(layoutBounds.create(),mouseX,mouseY) || contains(layoutBounds.progress(),mouseX,mouseY)) {
                int signal=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_DRIVE);
                int remaining=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL)
                        -menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
                var lines=new java.util.ArrayList<Component>();
                lines.add(Component.translatable("screen.cbc_gc.bio_workbench.create").append(" · ")
                        .append(CbcGcLabDrive.time(remaining>0?remaining:CbcGcBioWorkbenchBlockEntity.CRAFT_TICKS,
                                signal,remaining>0)));
                if(!menu.working()) {
                    if(menu.getSlot(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).hasItem())
                        lines.add(Component.translatable("message.cbc_gc.bio_workbench.output_full").withStyle(ChatFormatting.RED));
                    for(int i=0;i<4;i++)if(!menu.getSlot(i).hasItem())
                        lines.add(Component.translatable("screen.cbc_gc.bio_workbench.chassis."+
                                new String[]{"genome","capsid","envelope","surface"}[i]).withStyle(ChatFormatting.RED));
                    int error=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_VALIDATION);
                    var errors=net.mcreator.cbcgc.bio.CbcGcChassisRules.Error.values();
                    if(error>0 && error<errors.length)lines.add(Component.translatable(
                            "message.cbc_gc.chassis."+errors[error].name().toLowerCase(java.util.Locale.ROOT)).withStyle(ChatFormatting.RED));
                    lines.add(networkHint());
                    for(var supply:SUPPLIES)lines.add(checklist(supply));
                    for(int i=0;i<menu.reagents().size();i++)lines.add(armChecklist(i));
                    lines.add(supplyText("hint"));
                } else lines.add(supplyText("paid"));
                lines.addAll(CbcGcLabDrive.WORKBENCH.details(signal));
                graphics.renderComponentTooltip(font,lines,mouseX,mouseY);
            }
            if(contains(layoutBounds.clear(),mouseX,mouseY))graphics.renderComponentTooltip(font,List.of(
                    Component.translatable("screen.cbc_gc.bio_workbench.clear")),mouseX,mouseY);
            if(contains(layoutBounds.preview(),mouseX,mouseY))graphics.renderComponentTooltip(font,List.of(
                    Component.translatable("screen.cbc_gc.bio_workbench.appearance"),
                    Component.translatable("screen.cbc_gc.bio_workbench.preview_controls")),mouseX,mouseY);
            var help=new CbcGcBioWorkbenchLayout.Rect(responsiveLayout.workspace().right()-20,
                    responsiveLayout.workspace().y()+3,16,16);
            if(help.contains(mouseX,mouseY))graphics.renderComponentTooltip(font,List.of(
                    Component.translatable("screen.cbc_gc.bio_workbench.workspace_controls"),networkHint(),
                    Component.translatable("screen.cbc_gc.bio_workbench.network.edit_controls")),mouseX,mouseY);
            return;
        }
        if(demoOpen)drawDemo(graphics);
        if(demoOpen && inside(mouseX,mouseY,leftPos+290,topPos+56,370,330))return;
        if(effectsOpen) {
            drawEffects(graphics);
            return;
        }
        // Ванильные подсказки предметов вызываются подклассом вручную: без этого
        // в инвентаре и слотах строения тултипов не было бы вовсе.
        if (!typeMenuOpen) {
            this.renderTooltip(graphics, mouseX, mouseY);
            renderSlotHint(graphics, mouseX, mouseY);
        }
        drawTypeDropdown(graphics, mouseX, mouseY);
        if (menu.isVirus()) {
            if(!typeMenuOpen && !demoOpen && workspaceDragging<0 && menu.getCarried().isEmpty()) {
                int hovered=workspaceItemAt(mouseX,mouseY);
                if(hovered>=0)graphics.renderTooltip(font,
                        menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+hovered).getItem(),mouseX,mouseY);
            }
            if(!typeMenuOpen && !demoOpen && inside(mouseX,mouseY,leftPos+PREVIEW_X,topPos+PREVIEW_Y,PREVIEW_W,PREVIEW_H)) {
                graphics.renderComponentTooltip(font,List.of(
                        Component.translatable("screen.cbc_gc.bio_workbench.preview_controls"),
                        Component.translatable("screen.cbc_gc.bio_workbench.preview_reset")),mouseX,mouseY);
            }
            renderModuleTooltip(graphics, mouseX, mouseY);
            if (!typeMenuOpen && inside(mouseX,mouseY,leftPos+674,topPos+220,270,24)) {
                int levelSum=0;
                for(int i=0;i<CbcGcPathogenModules.MVP.size();i++) levelSum+=menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULES+i);
                graphics.renderComponentTooltip(font,List.of(
                        Component.translatable("tooltip.cbc_gc.assembly.chance",levelSum*2,
                                menu.data(CbcGcBioWorkbenchBlockEntity.DATA_OVERCAP)),
                        Component.translatable("tooltip.cbc_gc.assembly.limits")),mouseX,mouseY);
            }
        }
    }

    private void drawSettingsPopup(GuiGraphics g) {
        long now=net.minecraft.Util.getMillis();
        var r=settingsPopup.bounds(width,height,now);
        int alpha=(int)(settingsPopup.progress(now)*255);
        g.pose().pushPose();g.pose().translate(0,0,500);
        g.fill(r.x(),r.y(),r.right(),r.bottom(),(PANEL_BG&0xffffff)|(alpha<<24));
        g.renderOutline(r.x(),r.y(),r.width(),r.height(),ACCENT);
        drawBounded(g,settingText("title"),new CbcGcBioWorkbenchLayout.Rect(r.x()+8,r.y()+3,r.width()-16,18),ACCENT);
        Component[] rows={
                settingText("theme","Crimson"+(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON?" ✓":"")),
                settingText("theme","Arctic"+(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.ARCTIC?" ✓":"")),
                Component.empty(),Component.empty(),
                settingText("animated",settingText(effects.animated()?"on":"off")),
                settingText("background",effects.intensity()),
                settingText("decoration",uiPreferences.decoration()),
                settingText("smoothness",uiPreferences.smoothness()),
                settingText("reset"),settingText("close")};
        for(int i=0;i<rows.length;i++) {
            var row=settingsPopup.row(r,i);
            if(row.bottom()>r.bottom()-2)break;
            g.fill(row.x(),row.y(),row.right(),row.bottom(),(PANEL_BORDER&0xffffff)|0x55000000);
            if(i==2 || i==3) {
                for(int column=0;column<2;column++) {
                    var mode=UiDensityMode.values()[(i-2)*2+column];
                    var cell=new CbcGcBioWorkbenchLayout.Rect(row.x()+column*row.width()/2,row.y(),row.width()/2-2,row.height());
                    if(mode==uiPreferences.density())g.renderOutline(cell.x(),cell.y(),cell.width(),cell.height(),ACCENT);
                    drawTab(g,settingText("density."+mode.name().toLowerCase(java.util.Locale.ROOT)),mode.name().substring(0,1),cell);
                }
            } else drawBounded(g,rows[i],row,TEXT);
        }
        g.pose().popPose();
    }

    private boolean renderSupplyHint(GuiGraphics g,int mx,int my) {
        if(hoveredSlot!=null && hoveredSlot.index>=CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST
                && hoveredSlot.index<CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT && menu.getCarried().isEmpty()) {
            var lines=new ArrayList<Component>();
            if(hoveredSlot.hasItem())lines.addAll(getTooltipFromContainerItem(hoveredSlot.getItem()));
            int arm=hoveredSlot.index-CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST;
            lines.add(armChecklist(arm));
            lines.add(supplyText(menu.working()?"paid":"arm.help"));
            g.renderComponentTooltip(font,lines,mx,my);
            return true;
        }
        if(!layoutBounds.equipment().contains(mx,my) || !menu.getCarried().isEmpty())return false;
        for(var supply:SUPPLIES) {
            var slot=menu.getSlot(supply.slot);
            if(Math.abs(mx-slot.x-8)>layoutBounds.equipment().width()/8 || my<slot.y-15 || my>slot.y+30)continue;
            var lines=new ArrayList<Component>();
            if(slot.hasItem()) {
                if(supply==WorkbenchSupply.TUBE)lines.addAll(getTooltipFromContainerItem(slot.getItem()));
                else lines.add(slot.getItem().getHoverName());
            }
            lines.add(checklist(supply));
            lines.add(supplyText(supply.key+".help",menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULE_COUNT),
                    menu.data(CbcGcBioWorkbenchBlockEntity.DATA_NUCLEOTIDE_UNIT)));
            if(slot.getItem().getItem() instanceof net.mcreator.cbcgc.item.CbcGcBioKitItem kit)
                lines.add(supplyText(supply.key+".risk",kit.quality().lossPercent()));
            if(supply!=WorkbenchSupply.TUBE)lines.add(supplyText(menu.working()?"paid":"charge"));
            g.renderComponentTooltip(font,lines,mx,my);
            return true;
        }
        return false;
    }

    private void renderResponsiveSlotHint(GuiGraphics g,int mx,int my) {
        int index=hoveredSlot.index;
        if(index>=INV_FIRST_SLOT)return;
        Component label;
        if(index<4)label=Component.translatable("screen.cbc_gc.bio_workbench.chassis."+
                new String[]{"genome","capsid","envelope","surface"}[index]);
        else label=Component.translatable("tooltip.cbc_gc.chassis_slot.output");
        g.renderComponentTooltip(font,List.of(label),mx,my);
    }

    private void drawDemo(GuiGraphics g) {
        int x=leftPos+290,y=topPos+56,w=370,h=330;
        g.pose().pushPose();g.pose().translate(0,0,350);
        g.fill(x,y,x+w,y+h,PANEL_BG);
        logicalScissor(g,x,y+24,x+w,y+h);
        for(int i=0;i<demo.size();i++)for(int j=i+1;j<demo.size();j++)if(demo.linkOpacity(i,j)>.005) {
            var a=demo.visual(i);var b=demo.visual(j);
            double x0=x+demoCamera.screenX(a.x())*w,y0=y+demoCamera.screenY(a.y())*h;
            double x1=x+demoCamera.screenX(b.x())*w,y1=y+demoCamera.screenY(b.y())*h;
            double sway=Math.sin(net.minecraft.Util.getMillis()/900.0+i*1.7+j)*3;
            int alpha=(int)Math.round(160*demo.linkOpacity(i,j));
            int linkColor=(alpha<<24)|(ACCENT&0x00ffffff);
            net.mcreator.cbcgc.client.ui.UiConnectionRenderer.draw(g,x0,y0,x1,y1,18+sway,linkColor);
        }
        for(int i=0;i<demo.size();i++) {
            var p=demo.visual(i);float px=(float)(x+demoCamera.screenX(p.x())*w),py=(float)(y+demoCamera.screenY(p.y())*h);
            float size=(float)(demoCamera.zoom()*(1+demo.lift(i)*.06));
            g.pose().pushPose();g.pose().translate(px,py,0);
            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees((float)p.angle()));
            g.pose().scale(size,size,1);
            drawDemoSprite(g,demo.lift(i));
            String label=Integer.toString(i+1);
            g.drawString(font,label,-font.width(label)/2,-4,0xFFF6E9E6,false);
            g.pose().popPose();
        }
        g.disableScissor();
        g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.demo_title"),x+10,y+8,TEXT,false);
        g.pose().popPose();
    }

    private void drawDemoSprite(GuiGraphics g,double lift) {
        g.flush();
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        int sr=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dr=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int sa=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int da=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        g.pose().pushPose();g.pose().translate(.5,1+lift,0);
        g.blit(DEMO_SHADOW,-12,-12,24,24,0,0,128,128,128,128);
        g.pose().popPose();
        g.blit(DEMO_TOKEN,-12,-12,24,24,0,0,128,128,128,128);
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(sr,dr,sa,da);
        if(!blend)com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }

    private void drawEffects(GuiGraphics g) {
        int x=leftPos+700,y=topPos+44,w=240;
        g.pose().pushPose();g.pose().translate(0,0,400);
        g.fill(x,y,x+w,y+100,PANEL_BG);
        g.fill(x,y,x+w,y+1,ACCENT);
        String[] keys={"intensity","animated","particles","performance"};
        String on=Component.translatable("options.on").getString(),off=Component.translatable("options.off").getString();
        String[] values={effects.intensity()+"%",effects.animated()?on:off,effects.fewerParticles()?on:off,effects.performance()?on:off};
        for(int i=0;i<keys.length;i++)
            g.drawString(font,Component.translatable("screen.cbc_gc.bio_workbench.effects."+keys[i],values[i]),x+8,y+7+i*22,TEXT,false);
        g.pose().popPose();
    }

    /** Подсказка для пустого слота строения или выхода. */
    private void renderSlotHint(GuiGraphics graphics, int mouseX, int mouseY) {
        Slot slot = getSlotUnderMouse();
        if (slot == null || slot.hasItem() || slot.index > 4) {
            return;
        }
        String[] chassis = {"genome", "capsid", "envelope", "surface"};
        MutableComponent title = slot.index < 4
                ? Component.translatable("screen.cbc_gc.bio_workbench.chassis." + chassis[slot.index])
                : Component.translatable("screen.cbc_gc.bio_workbench.output");
        String hintKey = slot.index < 4
                ? "tooltip.cbc_gc.chassis_slot." + chassis[slot.index]
                : "tooltip.cbc_gc.chassis_slot.output";
        List<Component> lines = new ArrayList<>(2);
        lines.add(title.withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(hintKey).withStyle(ChatFormatting.GRAY));
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    /** Пустая страница нереализованного типа: панели остаются, содержимого нет. */
    private void drawTypePlaceholder(GuiGraphics graphics, CbcGcPathogenType type) {
        int centerX = 617;
        Component title = Component.translatable("screen.cbc_gc.bio_workbench.type.empty");
        Component hint = Component.translatable("screen.cbc_gc.bio_workbench.type.empty_hint",
                Component.translatable(type.translationKey()));
        graphics.drawString(font, title, centerX - font.width(title) / 2, 180, ACCENT, false);
        graphics.drawString(font, hint, centerX - font.width(hint) / 2, 198, MUTED, false);
    }

    /** Раскрытый список типов поверх всего: рисуется в render, чтобы быть выше панелей. */
    private void drawTypeDropdown(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!typeMenuOpen) {
            return;
        }
        // Список рисуется выше предметов: слоты рендерятся на z≈100–200, поэтому
        // обычная заливка на z=0 не перекрыла бы иконки и они «просвечивали» бы.
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 350.0F);

        int x = leftPos + TYPE_X;
        int top = topPos + TYPE_Y + TYPE_H;
        CbcGcPathogenType[] types = CbcGcPathogenType.values();
        int height = types.length * TYPE_ROW + 2;
        graphics.fill(x, top, x + TYPE_W, top + height, 0xFF161A1F);
        graphics.fill(x, top, x + TYPE_W, top + 1, ACCENT);
        graphics.fill(x, top + height - 1, x + TYPE_W, top + height, ACCENT);
        graphics.fill(x, top, x + 1, top + height, ACCENT);
        graphics.fill(x + TYPE_W - 1, top, x + TYPE_W, top + height, ACCENT);

        int selected = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_TYPE);
        for (int i = 0; i < types.length; i++) {
            int rowY = top + 1 + i * TYPE_ROW;
            boolean hovered = inside(mouseX, mouseY, x, rowY, TYPE_W, TYPE_ROW);
            if (hovered) {
                graphics.fill(x + 1, rowY, x + TYPE_W - 1, rowY + TYPE_ROW, 0x33FFFFFF);
            }
            int color = i == selected ? ACCENT : (types[i].implemented() ? TEXT : MUTED);
            graphics.drawString(font, Component.translatable(types[i].translationKey()),
                    x + 8, rowY + 4, color, false);
        }
        graphics.pose().popPose();
    }

    /**
     * Предметы в инвентаре центрируются в увеличенном слоте 22×22.
     * Слоты строения и выхода остаются стандартными 18×18 и не смещаются.
     */
    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        if(adaptive()){super.renderSlot(graphics,slot);return;}
        if (slot.index < INV_FIRST_SLOT) {
            super.renderSlot(graphics, slot);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate((INV_SLOT - 16) / 2.0F, (INV_SLOT - 16) / 2.0F, 0.0F);
        super.renderSlot(graphics, slot);
        graphics.pose().popPose();
    }

    /** Подсветка под курсором растёт вместе со слотом, а не остаётся 16×16. */
    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY,
                                        float partialTick) {
        if(adaptive()){super.renderSlotHighlight(graphics,slot,mouseX,mouseY,partialTick);return;}
        if (!slot.isHighlightable()) {
            return;
        }
        if (slot.index < INV_FIRST_SLOT) {
            super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTick);
            return;
        }
        int color = getSlotColor(slot.index);
        graphics.fillGradient(RenderType.guiOverlay(), slot.x, slot.y,
                slot.x + INV_SLOT, slot.y + INV_SLOT, color, color, 0);
    }

    /**
     * Зона наведения на слот тоже растёт вместе с иконкой: ванильная проверка
     * всегда 16×16, поэтому по краям увеличенного слота подсветки не было.
     */
    @Override
    protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
        if(adaptive())return super.isHovering(x,y,width,height,mouseX,mouseY);
        if (width == 16 && height == 16 && isInventorySlotAt(x, y)) {
            return mouseX >= leftPos + x - 1 && mouseX < leftPos + x + INV_SLOT + 1
                    && mouseY >= topPos + y - 1 && mouseY < topPos + y + INV_SLOT + 1;
        }
        return super.isHovering(x, y, width, height, mouseX, mouseY);
    }

    private boolean isInventorySlotAt(int x, int y) {
        for (int i = INV_FIRST_SLOT; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.x == x && slot.y == y) {
                return true;
            }
        }
        return false;
    }

    private void renderModuleTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int row = hoveredModuleRow(mouseX, mouseY);
        if (row < 0) {
            return;
        }
        CbcGcPathogenModules.Module module = visibleModules().get(row);
        int globalIndex = CbcGcPathogenModules.indexOf(module.id());
        int level = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_MODULES + globalIndex);

        List<Component> lines = new ArrayList<>(6);
        lines.add(Component.translatable(module.translationKey()).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(categoryKey(module.category()))
                .withStyle(ChatFormatting.DARK_GRAY));
        var symptom = net.mcreator.cbcgc.bio.CbcGcSymptomModules.find(module.id());
        if (symptom != null) {
            lines.add(Component.translatable(symptom.severity().translationKey()).withStyle(ChatFormatting.GOLD));
            lines.addAll(wrap(Component.translatable(symptom.descriptionKey(Math.max(1, level))).getString(), 260));
            if(!net.mcreator.cbcgc.bio.CbcGcSymptomDebug.supports(module.id(),Math.max(1,level)))
                lines.addAll(wrap(Component.translatable("tooltip.cbc_gc.symptom.pending").getString(), 260));
        } else {
            boolean progression = net.mcreator.cbcgc.bio.CbcGcProgressionModules.contains(module.id());
            lines.addAll(wrap(Component.translatable(progression
                    ? net.mcreator.cbcgc.bio.CbcGcProgressionModules.descriptionKey(module.id(), Math.max(1, level))
                    : module.category()==net.mcreator.cbcgc.bio.CbcGcPathogenModules.Category.TRANSMISSION && !module.id().equals("livestock_transmission")
                        ?"tooltip.cbc_gc.route."+module.id()+"."+Math.max(1,level):"tooltip.cbc_gc.module." + module.id()).getString(), 260));
            if (progression) lines.addAll(wrap(Component.translatable("tooltip.cbc_gc.progression.pending").getString(), 260));
        }
        lines.add(Component.translatable("screen.cbc_gc.bio_workbench.module.level",
                        level, module.maxLevel())
                .withStyle(level > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lines.add(Component.translatable("screen.cbc_gc.bio_workbench.module.risk")
                .withStyle(ChatFormatting.DARK_GRAY));
        lines.add(Component.translatable("tooltip.cbc_gc.module.transfer").withStyle(ChatFormatting.GRAY));
        var installed = menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+globalIndex).getItem();
        var moduleData = net.mcreator.cbcgc.item.CbcGcModuleItem.data(installed);
        if (moduleData != null) lines.add(moduleData.sourceMob().equals(net.mcreator.cbcgc.bio.CbcGcModuleData.CRAFTED_SOURCE)
                ? Component.translatable("tooltip.cbc_gc.module.crafted").withStyle(ChatFormatting.DARK_GRAY)
                : Component.literal(moduleData.sourceMob().toString()).withStyle(ChatFormatting.DARK_GRAY));
        graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
    }

    /** Простой перенос по словам: ванильный split отдаёт FormattedCharSequence, а тултип ждёт текст. */
    private List<Component> wrap(String text, int width) {
        List<Component> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (font.width(candidate) > width && !line.isEmpty()) {
                lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.GRAY));
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(Component.literal(line.toString()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }

    private int hoveredModuleRow(double mouseX, double mouseY) {
        if(workspaceOpen)return -1;
        if (mouseX < leftPos + 290 || mouseX >= leftPos + 660) {
            return -1;
        }
        int relativeY = (int) (mouseY - topPos - MODULE_Y);
        if (relativeY < 0) {
            return -1;
        }
        int row = relativeY / MODULE_ROW;
        List<CbcGcPathogenModules.Module> visible = visibleModules();
        return row < visible.size() ? row : -1;
    }

    private int workspaceItemAt(double mouseX,double mouseY) {
        if(workspaceMotion==null || !inside(mouseX,mouseY,leftPos+WS_X,topPos+WS_Y,WS_W,WS_H))return -1;
        var projection=workspaceProjection();
        for(int i=workspaceX.length-1;i>=0;i--) {
            var motion=workspaceMotion.item(i);
            double cx=leftPos+projection.screenX(motion.x()+16),cy=topPos+projection.screenY(motion.y()+16);
            double half=16*workspaceScale()*(1+workspaceMotion.lift(i)*.06);
            double angle=Math.toRadians(-motion.angle()),dx=mouseX-cx,dy=mouseY-cy;
            double localX=dx*Math.cos(angle)-dy*Math.sin(angle),localY=dx*Math.sin(angle)+dy*Math.cos(angle);
            if(menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem()
                    && Math.abs(localX)<=half && Math.abs(localY)<=half)return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return logicalMouseClicked(mouseX,mouseY,button);
    }

    private boolean logicalMouseClicked(double mouseX,double mouseY,int button) {
        if(adaptive() && !responsiveClick(mouseX,mouseY,button))
            return super.mouseClicked(mouseX,mouseY,button);
        if(adaptive())return true;
        int x = leftPos;
        int y = topPos;
        if(!effectsOpen && !typeMenuOpen && !demoOpen && menu.isVirus()
                && inside(mouseX,mouseY,x+WS_X,y+WS_Y,WS_W,WS_H)
                && handleConnectionClick(mouseX,mouseY,button))return true;
        if(!effectsOpen && !typeMenuOpen && !demoOpen && button==2 && menu.isVirus()
                && inside(mouseX,mouseY,x+WS_X,y+WS_Y,WS_W,WS_H)) {
            workspacePanning=true;return true;
        }
        if(!effectsOpen && !typeMenuOpen && !demoOpen && button==0 && menu.isVirus()
                && inside(mouseX,mouseY,x+PREVIEW_X,y+PREVIEW_Y,PREVIEW_W,PREVIEW_H)) {
            if(inside(mouseX,mouseY,x+PREVIEW_X+PREVIEW_W-22,y+PREVIEW_Y,22,20)) {
                appearanceCamera.reset();appearanceAutoYaw=0;
            } else appearanceDragging=true;
            return true;
        }
        if(demoOpen && button==2 && inside(mouseX,mouseY,x+290,y+56,370,330)) {
            demoPanning=true;return true;
        }
        if(effectsOpen && button!=0)return true;
        if(demoOpen && button!=0 && inside(mouseX,mouseY,x+290,y+56,370,330))return true;
        if (button == 0) {
            if(!effectsOpen && !typeMenuOpen && workspaceOpen && menu.isVirus()
                    && inside(mouseX,mouseY,x+294,y+84,362,298)) {
                if(!menu.getCarried().isEmpty()) {
                    var data=net.mcreator.cbcgc.item.CbcGcModuleItem.data(menu.getCarried());
                    int index=data==null?-1:CbcGcPathogenModules.indexOf(data.moduleId());
                    if(index>=0 && index<workspaceX.length
                            && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+index).hasItem()) {
                        workspaceX[index]=Math.max(298,Math.min(624,workspaceWorldX(mouseX)-16));
                        workspaceY[index]=Math.max(86,Math.min(348,workspaceWorldY(mouseY)-16));
                        workspaceCommand(net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.PLACE,index,0,0,0,workspaceX[index],workspaceY[index]);
                    }
                    return true;
                }
                int hovered=workspaceItemAt(mouseX,mouseY);
                if(hovered>=0){beginWorkspaceDrag(hovered);return true;}
                return true;
            }
            if(demoOpen && inside(mouseX,mouseY,x+290,y+56,370,330)) {
                for(int i=demo.size()-1;i>=0;i--) {
                    var p=demo.visual(i);
                    double dx=mouseX-(x+290+demoCamera.screenX(p.x())*370),dy=mouseY-(y+56+demoCamera.screenY(p.y())*330);
                    double radius=14*demoCamera.zoom();
                    if(dx*dx+dy*dy<=radius*radius){
                        demoOffsetX=demoCamera.worldX((mouseX-x-290)/370.0)-demo.x(i);
                        demoOffsetY=demoCamera.worldY((mouseY-y-56)/330.0)-demo.y(i);
                        demo.begin(i);break;
                    }
                }
                return true;
            }
            if(inside(mouseX,mouseY,x+805,y+4,30,34)) {
                effectsOpen=!effectsOpen;typeMenuOpen=false;return true;
            }
            if(effectsOpen) {
                if(inside(mouseX,mouseY,x+700,y+44,240,100)) {
                    int row=(int)(mouseY-(y+44))/22;
                    int intensity=effects.intensity();boolean animated=effects.animated(),fewer=effects.fewerParticles(),performance=effects.performance();
                    if(row==0)intensity=intensity>=100?0:intensity+25;
                    else if(row==1)animated=!animated;
                    else if(row==2)fewer=!fewer;
                    else if(row==3)performance=!performance;
                    effects=new CbcGcBioWorkbenchPreferences.Effects(intensity,animated,fewer,performance);
                    if(preferences!=null && minecraft!=null)preferences.saveEffects(minecraft.getUser().getProfileId(),effects);
                } else effectsOpen=false;
                return true;
            }
            if(inside(mouseX,mouseY,x+840,y+4,100,34) && themeTransition!=null) {
                selectedTheme=selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON
                        ?CbcGcBioWorkbenchPreferences.Theme.ARCTIC:CbcGcBioWorkbenchPreferences.Theme.CRIMSON;
                themeTransition.select(selectedTheme==CbcGcBioWorkbenchPreferences.Theme.CRIMSON
                        ?CbcGcBioWorkbenchThemes.CRIMSON:CbcGcBioWorkbenchThemes.ARCTIC,net.minecraft.Util.getMillis());
                if(preferences!=null && minecraft!=null)preferences.save(minecraft.getUser().getProfileId(),selectedTheme);
                return true;
            }
            // Раскрытый список типов перехватывает клик целиком: выбор строки или закрытие.
            if (typeMenuOpen) {
                int listX = x + TYPE_X;
                int listTop = y + TYPE_Y + TYPE_H + 1;
                CbcGcPathogenType[] types = CbcGcPathogenType.values();
                for (int i = 0; i < types.length; i++) {
                    int rowY = listTop + i * TYPE_ROW;
                    if (inside(mouseX, mouseY, listX, rowY, TYPE_W, TYPE_ROW)) {
                        sendButton(CbcGcBioWorkbenchMenu.BUTTON_TYPE_BASE + i);
                        typeMenuOpen = false;
                        return true;
                    }
                }
                typeMenuOpen = false;
                return true;
            }
            if (inside(mouseX, mouseY, x + TYPE_X, y + TYPE_Y, TYPE_W, TYPE_H)) {
                typeMenuOpen = true;
                return true;
            }
            if (!menu.isVirus()) {
                return super.mouseClicked(mouseX, mouseY, button);
            }

            int status = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_STATUS);
            int progress = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS);
            int total = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL);
            int result = menu.data(CbcGcBioWorkbenchBlockEntity.DATA_RESULT);
            boolean crafting = total > 0 && progress < total && result == CbcGcBioWorkbenchBlockEntity.RESULT_NONE;
            boolean canCreate = (status == CbcGcBioWorkbenchBlockEntity.STATUS_READY
                    || status == CbcGcBioWorkbenchBlockEntity.STATUS_OVERFLOW)
                    && !crafting
                    && !menu.getSlot(CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT).hasItem()
                    && networkResult()==net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.READY;
            if (inside(mouseX, mouseY, x + 700, y + 452, 120, 22)) {
                if (canCreate) {
                    sendButton(CbcGcBioWorkbenchMenu.BUTTON_CREATE);
                }
                return true;
            }
            if (inside(mouseX, mouseY, x + 830, y + 452, 100, 22)) {
                sendButton(CbcGcBioWorkbenchMenu.BUTTON_CLEAR);
                return true;
            }
            if(workspaceOpen && inside(mouseX,mouseY,x+290,y+78,370,308))return true;
            CbcGcPathogenModules.Category[] categories = CbcGcPathogenModules.Category.values();
            for (int i = 0; i < categories.length; i++) {
                int tabX = x + CATEGORY_X + i * CATEGORY_W;
                if (inside(mouseX, mouseY, tabX, y + CATEGORY_Y, CATEGORY_W, CATEGORY_H)) {
                    selectedCategory = categories[i];
                    moduleScroll = 0;
                    return true;
                }
            }
            if (mouseX >= x + 290 && mouseX < x + 660 && mouseY >= y + MODULE_Y
                    && mouseY < y + MODULE_Y + visibleModules().size() * MODULE_ROW) {
                int row = (int) ((mouseY - y - MODULE_Y) / MODULE_ROW);
                List<CbcGcPathogenModules.Module> visible = visibleModules();
                if (row >= 0 && row < visible.size()) {
                    int globalIndex = CbcGcPathogenModules.indexOf(visible.get(row).id());
                    int localX = (int) (mouseX - x - MODULE_X);
                    if (localX >= 278 && localX < 294) {
                        sendButton(CbcGcBioWorkbenchMenu.BUTTON_UPGRADE_BASE + globalIndex);
                        return true;
                    }
                    if (localX >= 296 && localX <= 312) {
                        sendButton(CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE + globalIndex * 2);
                        return true;
                    }
                    if (localX >= 334 && localX <= 350) {
                        sendButton(CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE + globalIndex * 2 + 1);
                        return true;
                    }
                }
            }
        }
        if(!effectsOpen && !typeMenuOpen && workspaceOpen && button==1 && menu.isVirus()
                && menu.getCarried().isEmpty()) {
            int hovered=workspaceItemAt(mouseX,mouseY);
            if(hovered>=0){sendButton(CbcGcBioWorkbenchMenu.BUTTON_TRANSFER_BASE+hovered*2);return true;}
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==256 && selectedWorkspaceAnchor!=null){selectedWorkspaceAnchor=null;return true;}
        if(settingsPopup.open() && key==256){settingsPopup.setOpen(false,net.minecraft.Util.getMillis());return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_F8){debugLayout=!debugLayout;return true;}
        if(settingsPopup.open())return true;
        if(adaptive() && key==82 && responsivePreviewVisible()
                && contains(activePreviewBounds(),workspaceMouseX,workspaceMouseY)) {
            appearanceCamera.reset();appearanceAutoYaw=0;return true;
        }
        if(effectsOpen && key==256){effectsOpen=false;return true;}
        if(typeMenuOpen && key==256){typeMenuOpen=false;return true;}
        if(demoOpen && key==256){demoOpen=false;demoPanning=false;demo.release();return true;}
        // Move the container origin itself, so vanilla slot rendering and hit-testing
        // use the same coordinates as our panels. Never shift during a drag.
        if (!adaptive() && (modifiers & org.lwjgl.glfw.GLFW.GLFW_MOD_ALT)!=0
                && !effectsOpen && !typeMenuOpen && !demoOpen && workspaceDragging<0
                && !workspacePanning && !appearanceDragging) {
            int dx=0,dy=0;
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT)dx=80;
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT)dx=-80;
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_UP)dy=80;
            if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN)dy=-80;
            if(dx!=0 || dy!=0) {
                leftPos=CbcGcBioWorkbenchNavigation.clampOrigin(leftPos+dx,width,imageWidth);
                topPos=CbcGcBioWorkbenchNavigation.clampOrigin(topPos+dy,height,imageHeight);
                return true;
            }
        }
        if(demoOpen && key==82){demoCamera.reset();return true;}
        if((!adaptive() || responsiveWorkspaceVisible()) && !typeMenuOpen && !effectsOpen && menu.isVirus() && key==82
                && inside(workspaceMouseX,workspaceMouseY,leftPos+WS_X,topPos+WS_Y,WS_W,WS_H)) {
            workspaceCamera.reset();return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }

    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        return logicalMouseDragged(x,y,button,dx,dy);
    }

    private boolean logicalMouseDragged(double x,double y,int button,double dx,double dy) {
        if(settingsPopup.open())return true;
        if(workspacePanning && button==2){
            var projection=workspaceProjection();
            workspaceCamera.pan(dx/projection.trackWidth(),dy/projection.trackHeight());return true;
        }
        if(workspaceDragging>=0 && button==0) {
            var projection=workspaceProjection();
            double worldDx=projection.worldDeltaX(dx),worldDy=projection.worldDeltaY(dy);
            workspaceMotion.drag(workspaceDragging,worldDx);
            workspaceX[workspaceDragging]=Math.max(298,Math.min(624,workspaceX[workspaceDragging]+worldDx));
            workspaceY[workspaceDragging]=Math.max(86,Math.min(348,workspaceY[workspaceDragging]+worldDy));
            return true;
        }
        if(appearanceDragging && button==0){appearanceCamera.rotate(dx,dy);return true;}
        if(demoOpen && demoPanning && button==2){demoCamera.pan(dx/370,dy/330);return true;}
        if(demoOpen && demo.dragging()>=0 && button==0) {
            demo.drag(demoCamera.worldX((x-leftPos-290)/370.0)-demoOffsetX,
                    demoCamera.worldY((y-topPos-56)/330.0)-demoOffsetY);return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }

    @Override public boolean mouseReleased(double x,double y,int button) {
        return logicalMouseReleased(x,y,button);
    }

    @Override public void mouseMoved(double x,double y) {
        super.mouseMoved(x,y);
    }

    private boolean logicalMouseReleased(double x,double y,int button) {
        if(workspacePanning && button==2){workspacePanning=false;return true;}
        if((workspaceDragging>=0 || pendingWorkspaceDrag>=0) && button==0){
            endWorkspaceDrag();
            // Reapply the last authoritative positions even if no more movement follows.
            appliedWorkspace=null;applySharedWorkspace();
            return true;
        }
        if(appearanceDragging && button==0){appearanceDragging=false;return true;}
        if(demoPanning && button==2){demoPanning=false;return true;}
        if(demoOpen && demo.dragging()>=0 && button==0){demo.release();return true;}
        return super.mouseReleased(x,y,button);
    }

    private static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void sendButton(int id) {
        if(id==CbcGcBioWorkbenchMenu.BUTTON_CREATE) {
            if(networkResult()==net.mcreator.cbcgc.menu.ModuleConnectionRules.Result.READY)
                net.neoforged.neoforge.network.PacketDistributor.sendToServer(
                        new net.mcreator.cbcgc.network.CbcGcWorkbenchCreatePayload(menu.containerId,workspaceConnections.activeEdges()));
            return;
        }
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }
    }
}
