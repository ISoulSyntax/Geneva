package net.mcreator.cbcgc.client;

import com.mojang.math.Axis;
import net.mcreator.cbcgc.bio.CbcGcJournalSheets;
import net.mcreator.cbcgc.bio.CbcGcMedicalReport;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing;
import net.mcreator.cbcgc.bio.CbcGcJournalDrawing.Segment;
import net.mcreator.cbcgc.network.CbcGcJournalDrawPayload;
import net.mcreator.cbcgc.network.CbcGcJournalDrawingPayload;
import net.mcreator.cbcgc.menu.CbcGcLabJournalMenu;
import net.mcreator.cbcgc.network.CbcGcJournalEditPayload;
import net.mcreator.cbcgc.network.CbcGcJournalOpenPayload;
import net.mcreator.cbcgc.network.CbcGcJournalSheetPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Freeform notes are physical items held in this particular journal. */
public final class CbcGcLabJournalScreen extends AbstractContainerScreen<CbcGcLabJournalMenu> {
    private static final ResourceLocation BOOK=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_book_hd.png");
    private static final ResourceLocation NOTE=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_note_hd.png");
    private static final ResourceLocation SHADOW=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_shadow_hd.png");
    private static final ResourceLocation LIFT_SHADOW=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_shadow_lift_hd.png");
    private static final ResourceLocation[] FASTENERS={
            ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_fastener_0.png"),
            ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_fastener_1.png"),
            ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_fastener_2.png")};
    private static final int NOTE_W=120,NOTE_H=132,PAGE_W=148,PAGE_H=214,LEFT=18,RIGHT=178,TOP=10;
    private record Sheet(UUID id,int page,int x,int y,int angle,boolean pinned,int scale,CompoundTag report,boolean legacy) {}
    private record PendingMove(int sequence,Sheet sheet) {}
    private static final class Motion {
        float x,y,wobble,velocity;
        Motion(float x,float y){this.x=x;this.y=y;}
    }
    private final java.util.Map<UUID,PendingMove> pendingMoves=new java.util.HashMap<>();
    private final java.util.Map<UUID,Motion> motions=new java.util.HashMap<>();
    private int nextMoveSequence,lastAcknowledgedSequence;
    private List<Sheet> sheets=List.of();
    private CompoundTag aliases=new CompoundTag();
    private int spread;
    private UUID selected,dragging;
    private double dragX,dragY,offsetX,offsetY;
    private float smoothX,smoothY;
    private EditBox name;
    private boolean updatingName;
    private Button previousPage,nextPage;
    private UUID context,detail,lastClick;
    private int contextX,contextY;
    private int detailScroll;
    private long lastClickAt,turnStarted;
    private long detailStarted,scaleChanged;
    private UUID pendingScale;
    private int pendingScaleValue,pendingX,pendingY;
    private final java.util.Map<UUID,Float> animatedScales=new java.util.HashMap<>();
    private final java.util.Map<UUID,Float> lifts=new java.util.HashMap<>();
    private long lastFrame;
    private int turnDirection;
    private float uiScale=1f;
    private final JournalToolCursor toolCursor=new JournalToolCursor();
    private int drawingTool,strokePage=-1,strokeX,strokeY,nextDrawSequence;
    private boolean strokeDown;
    private long lastDrawSent;
    private final java.util.Map<Integer,JournalDrawingCanvas> canvases=new java.util.HashMap<>();
    private final java.util.Map<UUID,JournalDrawingCanvas> sheetCanvases=new java.util.HashMap<>();
    private UUID strokeSheet=CbcGcJournalDrawing.PAGE,outgoingSheet=CbcGcJournalDrawing.PAGE;
    private final List<CbcGcJournalDrawPayload> pendingDraws=new ArrayList<>();
    private final List<Segment> outgoingDrawing=new ArrayList<>();
    private int outgoingPage;
    private boolean outgoingErase;
    private static final ResourceLocation PENCIL=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_pencil.png");
    private static final ResourceLocation ERASER=ResourceLocation.fromNamespaceAndPath("cbc_gc","textures/gui/research_journal_eraser.png");

    public static void acceptDrawing(CbcGcJournalDrawingPayload payload) {
        if(!(Minecraft.getInstance().screen instanceof CbcGcLabJournalScreen screen)
                || screen.menu.containerId!=payload.containerId()
                || !screen.menu.journalId().equals(payload.journalId())
                || payload.page()<0 || payload.page()>=CbcGcJournalSheets.MAX_PAGES)return;
        screen.pendingDraws.removeIf(p->p.sequence()<=payload.sequence());
        var data=screen.menu.journalData();
        if(!CbcGcJournalDrawing.isPage(payload.sheet()) && CbcGcJournalDrawing.note(data,payload.sheet())==null)return;
        CbcGcJournalDrawing.write(data,payload.page(),payload.sheet(),payload.pixels());screen.menu.acceptData(data);
        var canvas=screen.canvas(payload.page(),payload.sheet());
        canvas.replace(payload.pixels());
        for(var pending:screen.pendingDraws)if(pending.page()==payload.page() && pending.sheet().equals(payload.sheet()))
            for(var s:pending.segments())canvas.stroke(s,pending.erase());
        if(screen.outgoingPage==payload.page() && screen.outgoingSheet.equals(payload.sheet()))
            for(var s:screen.outgoingDrawing)canvas.stroke(s,screen.outgoingErase);
    }
    private boolean drawingPending(int page) {
        return drawingPending(page,CbcGcJournalDrawing.PAGE);
    }
    private boolean drawingPending(int page,UUID sheet) {
        return (!outgoingDrawing.isEmpty() && outgoingPage==page && outgoingSheet.equals(sheet))
                || pendingDraws.stream().anyMatch(p->p.page()==page && p.sheet().equals(sheet));
    }
    private JournalDrawingCanvas canvas(int page,UUID sheet) {
        if(CbcGcJournalDrawing.isPage(sheet))return canvases.computeIfAbsent(page,
                p->new JournalDrawingCanvas(CbcGcJournalDrawing.read(menu.journalData(),p)));
        return sheetCanvases.computeIfAbsent(sheet,
                id->new JournalDrawingCanvas(CbcGcJournalDrawing.read(menu.journalData(),page,id)));
    }
    private void flushDrawing() {
        if(outgoingDrawing.isEmpty())return;
        var payload=new CbcGcJournalDrawPayload(menu.containerId,menu.journalId(),outgoingPage,
                ++nextDrawSequence,outgoingErase,List.copyOf(outgoingDrawing),outgoingSheet);
        pendingDraws.add(payload);outgoingDrawing.clear();
        PacketDistributor.sendToServer(payload);lastDrawSent=net.minecraft.Util.getMillis();
    }
    private void mark(int page,UUID sheet,int x,int y,boolean join) {
        if(pendingDraws.size()>=32)return;
        boolean erase=drawingTool==2;
        if(!outgoingDrawing.isEmpty() && (outgoingPage!=page || outgoingErase!=erase || !outgoingSheet.equals(sheet)))flushDrawing();
        outgoingPage=page;outgoingErase=erase;outgoingSheet=sheet;
        var segment=new Segment(join?strokeX:x,join?strokeY:y,x,y);
        canvas(page,sheet).stroke(segment,erase);
        outgoingDrawing.add(segment);
        if(outgoingDrawing.size()==CbcGcJournalDrawing.MAX_SEGMENTS)flushDrawing();
        strokeX=x;strokeY=y;strokePage=page;strokeSheet=sheet;
    }
    private boolean drawingAt(double x,double y,boolean start) {
        int page=pageAt(x,y);
        if(page<0){strokePage=-1;return false;}
        var sheet=hit(x,y);
        if(sheet!=null) {
            if(sheet.legacy()){strokePage=-1;return false;}
            var local=sheetPoint(sheet,x,y);
            // Transparent paper margins are not writable.
            if(local.x()<5 || local.x()>=NOTE_W-5 || local.y()<9 || local.y()>=NOTE_H-7) {
                strokePage=-1;return false;
            }
            int px=(int)(local.x()/NOTE_W*CbcGcJournalDrawing.WIDTH);
            int py=(int)(local.y()/NOTE_H*CbcGcJournalDrawing.HEIGHT);
            mark(page,sheet.id(),px,py,!start && strokePage==page && strokeSheet.equals(sheet.id()));
            return true;
        }
        double origin=leftPos+(page%2==0?LEFT:RIGHT);
        int px=Math.max(0,Math.min(CbcGcJournalDrawing.WIDTH-1,(int)((x-origin)*2)));
        int py=Math.max(0,Math.min(CbcGcJournalDrawing.HEIGHT-1,(int)((y-topPos-TOP)*2)));
        mark(page,CbcGcJournalDrawing.PAGE,px,py,!start && strokePage==page && CbcGcJournalDrawing.isPage(strokeSheet));return true;
    }
    private void selectTool(int tool) {
        flushDrawing();strokeDown=false;strokePage=-1;stopEditing();context=null;detail=null;dragging=null;
        drawingTool=drawingTool==tool?0:tool;toolCursor.select(drawingTool);
    }
    private int toolAt(double x,double y) {
        if(x>=leftPos-25 && x<leftPos-9 && y>=topPos+10 && y<topPos+236)return 1;
        if(x>=leftPos-51 && x<leftPos-30 && y>=topPos+80 && y<topPos+155)return 2;
        return 0;
    }
    private void drawTools(GuiGraphics g) {
        g.flush();
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        int srcRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dstRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int srcAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        if(drawingTool==1)g.fill(leftPos-26,topPos+8,leftPos-8,topPos+238,0x555C402C);
        if(drawingTool==2)g.fill(leftPos-52,topPos+78,leftPos-29,topPos+157,0x555C402C);
        g.blit(PENCIL,leftPos-25,topPos+10,16,226,0,0,32,452,32,452);
        g.blit(ERASER,leftPos-51,topPos+80,21,75,0,0,42,150,42,150);
        g.flush();
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcAlpha,dstAlpha);
        if(!blend)com.mojang.blaze3d.systems.RenderSystem.disableBlend();
    }

    public CbcGcLabJournalScreen(CbcGcLabJournalMenu menu,Inventory inventory,Component title) {
        super(menu,inventory,title);imageWidth=344;imageHeight=344;inventoryLabelX=91;inventoryLabelY=249;
    }
    public static void accept(CbcGcJournalOpenPayload payload) {
        if(Minecraft.getInstance().screen instanceof CbcGcLabJournalScreen screen
                && payload.data().hasUUID("Id") && payload.data().getUUID("Id").equals(screen.menu.journalId())) {
            var data=payload.data();
            int seq=data.getInt("_MoveSequence");
            int revision=data.getInt("_ServerMoveSequence");
            if(seq>0 && data.hasUUID("_MoveNote")) {
                var id=data.getUUID("_MoveNote");var pending=screen.pendingMoves.get(id);
                if(pending!=null && pending.sequence()==seq)screen.pendingMoves.remove(id);
            }
            if(data.contains("_ServerMoveSequence") && revision<screen.lastAcknowledgedSequence)return;
            if(seq>0) {
                screen.lastAcknowledgedSequence=Math.max(screen.lastAcknowledgedSequence,revision);
            }
            screen.menu.acceptData(data);screen.refresh();
        }
    }
    private void refresh() {
        var data=menu.journalData();aliases=data.getCompound("Entries").copy();
        for(int page=0;page<CbcGcJournalSheets.MAX_PAGES;page++)
            if(!drawingPending(page)) {
                var bytes=CbcGcJournalDrawing.read(data,page);
                var canvas=canvases.get(page);
                if(canvas==null)canvases.put(page,new JournalDrawingCanvas(bytes));else canvas.replace(bytes);
            }
        // An older server echo must not replace the live draft on other sheets.
        if(name!=null && name.isVisible()) {
            String id=genome(find(selected));
            if(!id.isEmpty()) {
                if(name.getValue().isBlank())aliases.remove(id);
                else aliases.putString(id,name.getValue().strip());
            }
        }
        var result=new ArrayList<Sheet>();
        var list=data.getList("PhysicalSheets",Tag.TAG_COMPOUND);
        for(int i=0;i<Math.min(CbcGcJournalSheets.MAX_SHEETS,list.size());i++) {
            var n=list.getCompound(i);
            if(!n.hasUUID("Id") || minecraft==null || minecraft.level==null)continue;
            var stack=ItemStack.parseOptional(minecraft.level.registryAccess(),n.getCompound("Item"));
            var report=CbcGcMedicalReport.get(stack);
            int scale=n.contains("Scale",Tag.TAG_INT)?Math.max(450,Math.min(1200,n.getInt("Scale"))):1000;
            if(report.hasUUID("Snapshot")) {
                var id=n.getUUID("Id");var pending=pendingMoves.get(id);
                if(!drawingPending(n.getInt("Page"),id)) {
                    var bytes=CbcGcJournalDrawing.read(data,n.getInt("Page"),id);
                    sheetCanvases.computeIfAbsent(id,key->new JournalDrawingCanvas(bytes)).replace(bytes);
                }
                var s=new Sheet(id,n.getInt("Page"),n.getInt("X"),n.getInt("Y"),n.getInt("Angle"),n.getBoolean("Pinned"),scale,report,false);
                if(pending!=null) {
                    var p=pending.sheet();
                    s=new Sheet(id,p.page(),p.x(),p.y(),p.angle(),s.pinned(),p.scale(),report,false);
                }
                result.add(s);
            }
        }
        // Earlier versions stored copied reports, not physical items. Show them without inventing extractable paper.
        var legacy=data.getCompound("Reports");var keys=new ArrayList<>(legacy.getAllKeys());keys.sort(String::compareTo);
        for(int i=0;i<keys.size();i++) {
            var r=legacy.getCompound(keys.get(i));if(!r.hasUUID("Snapshot"))continue;
            result.add(new Sheet(r.getUUID("Snapshot"),Math.min(31,i),400,400,0,true,1000,r.copy(),true));
        }
        sheets=List.copyOf(result);
        var activeSheets=new java.util.HashSet<UUID>();
        for(var sheet:sheets)activeSheets.add(sheet.id());
        for(var pending:pendingDraws)activeSheets.add(pending.sheet());
        if(!outgoingDrawing.isEmpty())activeSheets.add(outgoingSheet);
        sheetCanvases.keySet().retainAll(activeSheets);
        if(find(selected)==null)selected=null;updateControls();
    }
    private Sheet find(UUID id){if(id==null)return null;for(var n:sheets)if(n.id().equals(id))return n;return null;}
    private final java.util.Map<UUID,Integer> visibleEntry=new java.util.HashMap<>();
    private int entryIndex(Sheet note,int count) {
        return Math.min(visibleEntry.getOrDefault(note.id(),0),Math.max(0,count-1));
    }
    private String genome(Sheet note) {
        if(note==null)return "";
        var strains=note.report().getList("Strains",Tag.TAG_COMPOUND);
        if(strains.isEmpty())return "";
        var entry=strains.getCompound(entryIndex(note,strains.size()));
        return entry.hasUUID("Genome")?entry.getUUID("Genome").toString():"";
    }
    private void updateControls() {
        var s=find(selected);
        if(name!=null && !name.isVisible()){updatingName=true;name.setValue(aliases.getString(genome(s)));updatingName=false;}
        if(previousPage!=null)previousPage.active=spread>0;
        if(nextPage!=null)nextPage.active=spread<30;
    }
    private void stopEditing() {
        if(name!=null){name.setVisible(false);name.setFocused(false);}
        setFocused(null);
    }
    private void startEditing(Sheet sheet) {
        selected=sheet.id();dragging=null;lastClick=null;
        updatingName=true;name.setValue(aliases.getString(genome(sheet)));updatingName=false;
        name.setVisible(true);setFocused(name);name.setFocused(true);
        name.moveCursorToEnd(false);
    }
    private CbcGcJournalLayout.Point sheetPoint(Sheet sheet,double x,double y) {
        var motion=motions.computeIfAbsent(sheet.id(),id->new Motion(nx(sheet),ny(sheet)));
        return CbcGcJournalLayout.toSheet(x,y,motion.x,motion.y,visualScale(sheet),
                sheet.angle()+motion.wobble,NOTE_W,NOTE_H);
    }
    private void send(int op,UUID id,int page,int x,int y,int angle,boolean pinned) {
        var sheet=find(id);
        int scale=sheet==null?700:sheet.scale();
        if(id!=null && id.equals(pendingScale))scale=pendingScaleValue;
        int seq=0;
        if(op==1 && sheet!=null && !sheet.legacy()) {
            seq=++nextMoveSequence;
            var updated=new Sheet(sheet.id(),page,x,y,angle,pinned,scale,sheet.report(),false);
            pendingMoves.put(id,new PendingMove(seq,updated));
            var ordered=new ArrayList<>(sheets);ordered.remove(sheet);ordered.add(updated);sheets=List.copyOf(ordered);
        }
        PacketDistributor.sendToServer(new CbcGcJournalSheetPayload(menu.containerId,op,id==null?new UUID(0,0):id,page,x,y,angle,pinned,scale,seq));
    }
    private void turn(int amount) {
        flushDrawing();strokeDown=false;strokePage=-1;
        int next=Math.max(0,Math.min(30,spread+amount*2));if(next==spread)return;
        var s=find(selected);
        if(hasShiftDown() && s!=null && !s.pinned() && !s.legacy()) {
            int target=Math.max(0,Math.min(31,s.page()+amount*2));
            send(1,s.id(),target,s.x(),s.y(),s.angle(),false);
        }
        spread=next;turnStarted=net.minecraft.Util.getMillis();turnDirection=amount;context=null;
        stopEditing();updateControls();
        menu.bookmark(spread);
        send(4,null,spread,0,0,0,false);
    }
    @Override protected void init() {
        boolean editing=name!=null && name.isVisible();
        String draft=editing?name.getValue():"";
        uiScale=CbcGcJournalLayout.scaleFor(width,height,imageWidth+108,imageHeight);
        width=Math.max(imageWidth,(int)(width/uiScale));height=Math.max(imageHeight,(int)(height/uiScale));
        super.init();spread=Math.max(0,Math.min(30,menu.journalData().getInt("CurrentPage")&~1));
        // Input is registered for keyboard/narration, but drawn only in the paper's pose.
        name=addWidget(new EditBox(font,8,24,104,10,Component.translatable("screen.cbc_gc.journal.name")));
        name.setBordered(false);name.setTextColor(0x3D3027);name.setTextColorUneditable(0x3D3027);
        name.setTextShadow(false);
        name.setMaxLength(64);
        name.setResponder(value->{
            if(updatingName)return;
            String id=genome(find(selected));if(id.isEmpty())return;
            PacketDistributor.sendToServer(new CbcGcJournalEditPayload(menu.hand()==InteractionHand.OFF_HAND,menu.journalId(),id,value));
            if(value.isBlank())aliases.remove(id);else aliases.putString(id,value.strip());
        });
        name.setVisible(false);
        previousPage=addRenderableWidget(new JournalPageButton(leftPos+7,topPos+224,-1,b->turn(-1)));
        nextPage=addRenderableWidget(new JournalPageButton(leftPos+315,topPos+224,1,b->turn(1)));
        refresh();
        if(editing && find(selected)!=null) {
            updatingName=true;name.setValue(draft);updatingName=false;
            name.setVisible(true);setFocused(name);name.setFocused(true);
        }
    }
    private float targetScale(Sheet s){return (s.id().equals(pendingScale)?pendingScaleValue:s.scale())/1000f;}
    private float visualScale(Sheet s){return animatedScales.getOrDefault(s.id(),targetScale(s));}
    private float nx(Sheet s){return leftPos+(s.page()%2==0?LEFT:RIGHT)+(PAGE_W-NOTE_W*visualScale(s))*(s.id().equals(pendingScale)?pendingX:s.x())/1000f;}
    private float ny(Sheet s){return topPos+TOP+(PAGE_H-NOTE_H*visualScale(s))*(s.id().equals(pendingScale)?pendingY:s.y())/1000f;}
    private Sheet hit(double x,double y) {
        for(int i=sheets.size()-1;i>=0;i--) {
            var n=sheets.get(i);if(n.page()!=spread && n.page()!=spread+1)continue;
            var local=sheetPoint(n,x,y);
            if(local.x()>=0 && local.x()<=NOTE_W && local.y()>=0 && local.y()<=NOTE_H)return n;
        }
        return null;
    }
    private int pageAt(double x,double y) {
        int lx=(int)x-leftPos,ly=(int)y-topPos;
        if(ly<TOP || ly>TOP+PAGE_H)return -1;
        if(lx>=LEFT && lx<=LEFT+PAGE_W)return spread;
        if(lx>=RIGHT && lx<=RIGHT+PAGE_W)return spread+1;
        return -1;
    }
    private int xAt(double x,int page,float scale) {
        double origin=leftPos+(page%2==0?LEFT:RIGHT);
        return (int)Math.max(0,Math.min(1000,(x-origin)/(PAGE_W-NOTE_W*scale)*1000));
    }
    private int yAt(double y,float scale){return (int)Math.max(0,Math.min(1000,(y-topPos-TOP)/(PAGE_H-NOTE_H*scale)*1000));}
    @Override public boolean mouseClicked(double x,double y,int button) {
        x/=uiScale;y/=uiScale;
        int tool=toolAt(x,y);
        if(button==0 && tool!=0){selectTool(tool);return true;}
        if(drawingTool!=0 && button==1){selectTool(drawingTool);return true;}
        if(drawingTool!=0 && button==0 && pageAt(x,y)>=0 && menu.getCarried().isEmpty()) {
            stopEditing();strokeDown=true;drawingAt(x,y,true);return true;
        }
        if(detail!=null){if(x<leftPos+52 || x>leftPos+292 || y<topPos+21 || y>topPos+218){detail=null;detailScroll=0;}return true;}
        if(context!=null) {
            var selectedSheet=find(context);
            if(button==0 && x>=contextX && x<contextX+108 && y>=contextY && y<contextY+72 && selectedSheet!=null) {
                int action=(int)(y-contextY)/18;
                selected=selectedSheet.id();context=null;
                if(action==0 && !genome(selectedSheet).isEmpty()) {
                    startEditing(selectedSheet);
                } else if(action==1 && !selectedSheet.legacy() && !selectedSheet.pinned())
                    send(2,selectedSheet.id(),selectedSheet.page(),selectedSheet.x(),selectedSheet.y(),selectedSheet.angle(),true);
                else if(action==2 && !selectedSheet.legacy() && selectedSheet.pinned())
                    send(2,selectedSheet.id(),selectedSheet.page(),selectedSheet.x(),selectedSheet.y(),selectedSheet.angle(),false);
                else if(action==3 && !selectedSheet.legacy() && !selectedSheet.pinned())
                    send(3,selectedSheet.id(),selectedSheet.page(),selectedSheet.x(),selectedSheet.y(),selectedSheet.angle(),false);
                return true;
            }
            context=null;
        }
        if(name!=null && name.isVisible()) {
            var editing=find(selected);
            if(editing!=null) {
                var local=sheetPoint(editing,x,y);
                if(name.isMouseOver(local.x(),local.y())) {
                    name.mouseClicked(local.x(),local.y(),button);return true;
                }
            }
            stopEditing();
        }
        int page=pageAt(x,y);
        if(page>=0 && button==0 && CbcGcMedicalReport.get(menu.getCarried()).hasUUID("Snapshot")) {
            send(0,null,page,xAt(x-NOTE_W*.35,page,.7f),yAt(y-NOTE_H*.35,.7f),0,false);return true;
        }
        var s=hit(x,y);
        if(s!=null && menu.getCarried().isEmpty() && page>=0) {
            selected=s.id();updateControls();
            var local=sheetPoint(s,x,y);
            int count=s.report().getList("Strains",Tag.TAG_COMPOUND).size();
            if(button==0 && count>1 && local.x()>=73 && local.x()<=114 && local.y()>=75 && local.y()<88) {
                int step=local.x()<93?-1:1;
                visibleEntry.put(s.id(),Math.floorMod(entryIndex(s,count)+step,count));
                lastClick=null;updateControls();return true;
            }
            if(button==0 && !genome(s).isEmpty() && local.x()>=8 && local.x()<112
                    && local.y()>=24 && local.y()<34) {
                startEditing(s);return true;
            }
            if(button==1) {
                context=s.id();contextX=(int)Math.min(Math.max(leftPos,x),leftPos+imageWidth-108);
                contextY=(int)Math.min(Math.max(topPos,y),topPos+246-72);return true;
            }
            else if(button==0 && !s.pinned() && !s.legacy()) {
                long now=net.minecraft.Util.getMillis();
                if(s.id().equals(lastClick) && now-lastClickAt<350){detail=s.id();detailStarted=now;detailScroll=0;dragging=null;lastClick=null;if(name!=null)name.setVisible(false);return true;}
                lastClick=s.id();lastClickAt=now;
                var ordered=new ArrayList<>(sheets);ordered.remove(s);ordered.add(s);sheets=List.copyOf(ordered);
                var motion=motions.computeIfAbsent(s.id(),id->new Motion(nx(s),ny(s)));
                dragging=s.id();offsetX=x-motion.x;offsetY=y-motion.y;dragX=motion.x;dragY=motion.y;
            } else if(button==0) {
                long now=net.minecraft.Util.getMillis();
                if(s.id().equals(lastClick) && now-lastClickAt<350){detail=s.id();detailStarted=now;detailScroll=0;lastClick=null;if(name!=null)name.setVisible(false);return true;}
                lastClick=s.id();lastClickAt=now;
            }
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        x/=uiScale;y/=uiScale;dx/=uiScale;dy/=uiScale;
        if(strokeDown && button==0){drawingAt(x,y,false);return true;}
        if(dragging!=null && button==0){dragX=x-offsetX;dragY=y-offsetY;return true;}
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        x/=uiScale;y/=uiScale;
        if(strokeDown && button==0){drawingAt(x,y,false);strokeDown=false;strokePage=-1;flushDrawing();return true;}
        if(dragging!=null && button==0) {
            var s=find(dragging);int page=pageAt(x,y);
            if(s!=null && page>=0)send(1,s.id(),page,xAt(x-offsetX,page,visualScale(s)),yAt(y-offsetY,visualScale(s)),s.angle(),false);
            dragging=null;return true;
        }
        int page=pageAt(x,y);
        if(button==0 && page>=0 && CbcGcMedicalReport.get(menu.getCarried()).hasUUID("Snapshot")) {
            send(0,null,page,xAt(x-NOTE_W*.35,page,.7f),yAt(y-NOTE_H*.35,.7f),0,false);return true;
        }
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        x/=uiScale;y/=uiScale;
        if(drawingTool!=0)return true;
        if(name!=null && name.isVisible())return true;
        if(detail!=null) {
            detailScroll=Math.max(0,Math.min(Math.max(0,detailLines(find(detail)).size()-12),detailScroll+(vertical<0?1:-1)));
            return true;
        }
        var s=hit(x,y);
        if(s!=null && !s.pinned() && !s.legacy() && vertical!=0) {
            if(hasControlDown()) {
                if(pendingScale!=null && !pendingScale.equals(s.id()))flushScale();
                int previous=s.id().equals(pendingScale)?pendingScaleValue:s.scale();
                int oldX=s.id().equals(pendingScale)?pendingX:s.x(),oldY=s.id().equals(pendingScale)?pendingY:s.y();
                float old=previous/1000f;
                double centerX=(PAGE_W-NOTE_W*old)*oldX/1000.0+NOTE_W*old/2;
                double centerY=(PAGE_H-NOTE_H*old)*oldY/1000.0+NOTE_H*old/2;
                pendingScale=s.id();pendingScaleValue=Math.max(450,Math.min(1200,previous+(vertical>0?50:-50)));
                float next=pendingScaleValue/1000f;
                pendingX=(int)Math.max(0,Math.min(1000,Math.round((centerX-NOTE_W*next/2)/(PAGE_W-NOTE_W*next)*1000)));
                pendingY=(int)Math.max(0,Math.min(1000,Math.round((centerY-NOTE_H*next/2)/(PAGE_H-NOTE_H*next)*1000)));
                scaleChanged=net.minecraft.Util.getMillis();return true;
            }
            int angle=Math.max(-20,Math.min(20,s.angle()+(vertical>0?2:-2)));
            send(1,s.id(),s.page(),s.x(),s.y(),angle,false);return true;
        }
        return super.mouseScrolled(x,y,horizontal,vertical);
    }
    private void flushScale() {
        var s=find(pendingScale);
        if(s!=null) {
            send(1,s.id(),s.page(),pendingX,pendingY,s.angle(),false);
        }
        pendingScale=null;
    }
    @Override protected void renderBg(GuiGraphics g,float tick,int x,int y) {
        g.blit(BOOK,leftPos,topPos,344,246,0,0,1376,704,1376,704);
        drawTools(g);
        for(int page=spread;page<=spread+1;page++) {
            var canvas=canvases.get(page);
            if(canvas!=null)canvas.render(g,leftPos+(page%2==0?LEFT:RIGHT),topPos+TOP);
        }
        for(var slot:menu.slots)if(slot.x>=0)g.fill(leftPos+slot.x-1,topPos+slot.y-1,leftPos+slot.x+17,topPos+slot.y+17,0x9953483C);
        for(var s:sheets)if((s.page()==spread || s.page()==spread+1) && !s.id().equals(dragging))drawSheet(g,s);
        var dragged=find(dragging);if(dragged!=null)drawSheet(g,dragged);
        long elapsed=net.minecraft.Util.getMillis()-turnStarted;
        if(turnStarted>0 && elapsed<280) {
            float phase=elapsed/280f;
            int band=Math.round(145*(1-phase));
            int start=turnDirection>0?leftPos+172:leftPos+172-band;
            g.fill(start,topPos+11,start+band,topPos+221,0x55D2AD7B);
        }
        g.drawCenteredString(font,Component.literal(Integer.toString(spread+1)),leftPos+90,topPos+226,0x74533A);
        g.drawCenteredString(font,Component.literal(Integer.toString(spread+2)),leftPos+252,topPos+226,0x74533A);
    }
    private void fitted(GuiGraphics g,String text,int x,int y,int maxWidth,int color) {
        if(text==null || text.isEmpty())return;
        float scale=Math.min(1f,(float)maxWidth/Math.max(1,font.width(text)));
        var pose=g.pose();pose.pushPose();pose.translate(x,y,0);pose.scale(scale,scale,1);
        g.drawString(font,text,0,0,color,false);pose.popPose();
    }
    private static String compact(UUID id) {
        return CbcGcJournalLayout.compact(id);
    }
    private void drawSheet(GuiGraphics g,Sheet s) {
        var motion=motions.computeIfAbsent(s.id(),id->new Motion(nx(s),ny(s)));
        float x=motion.x,y=motion.y;
        float scale=visualScale(s);
        float angle=s.angle()+motion.wobble;
        var pose=g.pose();pose.pushPose();pose.translate(x+NOTE_W*scale/2f,y+NOTE_H*scale/2f,200);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));pose.scale(scale,scale,1);pose.translate(-NOTE_W/2f,-NOTE_H/2f,0);
        float lift=lifts.getOrDefault(s.id(),0f);
        // GuiGraphics' plain blit does not enable blending. Both PNGs use straight,
        // not premultiplied, alpha; keep this state change local to the shadow.
        g.flush();
        boolean blend=org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_BLEND);
        int srcRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
        int dstRgb=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
        int srcAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
        int dstAlpha=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
        pose.pushPose();pose.translate(1f+lift,1.5f+lift*1.5f,0);
        float strength=s.pinned()?.08f:1f;
        g.setColor(1,1,1,strength*(1f-lift));
        g.blit(SHADOW,0,0,NOTE_W,NOTE_H,0,0,480,528,480,528);
        if(lift>0f) {
            g.setColor(1,1,1,strength*lift);
            g.blit(LIFT_SHADOW,0,0,NOTE_W,NOTE_H,0,0,480,528,480,528);
        }
        g.setColor(1,1,1,1);pose.popPose();
        // Transparent paper pixels must blend as well; otherwise they overwrite
        // the shadow around the alpha silhouette with opaque pale pixels.
        g.blit(NOTE,0,0,NOTE_W,NOTE_H,0,0,480,528,480,528);
        com.mojang.blaze3d.systems.RenderSystem.blendFuncSeparate(srcRgb,dstRgb,srcAlpha,dstAlpha);
        if(!blend)com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        int variant=Math.floorMod(s.id().hashCode(),3);
        if(variant==1)g.fill(5,9,NOTE_W-5,NOTE_H-7,0x08A56334);
        if(variant==2)g.fill(5,9,NOTE_W-5,NOTE_H-7,0x08736548);
        var r=s.report();
        if(net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.isReport(r)) {
            molecularSheet(g,r);
        } else if(net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.isReport(r)) {
            laboratorySheet(g,r,false);
        } else if(net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.isDiagnostic(r)) {
            diagnosticSheet(g,r);
        } else {
        sheetTitle(g,"screen.cbc_gc.journal.protocol");
        var strains=r.getList("Strains",Tag.TAG_COMPOUND);
        String label=Component.translatable("screen.cbc_gc.journal.unnamed").getString();
        String genomeCode="";int protection=-1,innate=-1;
        if(!strains.isEmpty()) {
            var entry=strains.getCompound(entryIndex(s,strains.size()));String id=entry.hasUUID("Genome")?entry.getUUID("Genome").toString():"";
            String alias=aliases.getString(id);if(!alias.isBlank())label=alias;
            if(entry.hasUUID("Genome"))genomeCode=entry.getUUID("Genome").toString().toUpperCase(java.util.Locale.ROOT);
            if(entry.contains("Protection",Tag.TAG_INT))protection=Math.max(0,Math.min(100,entry.getInt("Protection")));
            if(entry.contains("Innate",Tag.TAG_INT))innate=entry.getInt("Innate");
        }
        if(name!=null && name.isVisible() && s.id().equals(selected)) {
            g.fill(8,33,112,34,0x886E5D4B);
            name.render(g,-1,-1,0);
        } else fitted(g,label,8,24,104,0x3D3027);
        fitted(g,Component.translatable("screen.cbc_gc.journal.detail_donor",r.getString("Donor")).getString(),8,35,104,0x665243);
        String timestamp=CbcGcMedicalReport.formatDate(r.getLong("CollectedAtMillis"));
        fitted(g,timestamp.isEmpty()?Component.translatable("screen.cbc_gc.journal.date_unknown").getString():timestamp,8,46,104,0x665243);
        fitted(g,Component.translatable("screen.cbc_gc.journal.immune_label").getString(),8,57,104,0x665243);
        String code=r.getString("Immune");
        if(innate>=0 && code.length()>=14)code="§2"+CbcGcMedicalReport.innateCode(r)+"§r"+code.substring(14);
        fitted(g,code,8,67,104,0x3D3027);
        fitted(g,Component.translatable("screen.cbc_gc.journal.genome_label").getString(),8,78,strains.size()>1?62:104,0x665243);
        if(strains.size()>1) {
            g.fill(73,76,114,87,0x34538271);
            fitted(g,"< "+(entryIndex(s,strains.size())+1)+"/"+strains.size()+" >",75,78,38,0x275549);
        }
        sheetCode(g,genomeCode,88);
        sheetRule(g,106);
        var result=innate>=0?Component.translatable("lab.cbc_gc.dual",innate,protection)
                :Component.translatable("screen.cbc_gc.journal.protection_value",protection<0?"—":protection+"%");
        fitted(g,result.getString(),8,110,104,0x473829);
        g.fill(8,122,112,126,0x887B6C5B);
        if(protection>=0)g.fill(8,122,8+104*protection/100,126,0xFF68846C);
        }
        var ink=sheetCanvases.get(s.id());
        if(ink!=null) {
            pose.pushPose();pose.translate(0,0,1);
            pose.scale(NOTE_W/(CbcGcJournalDrawing.WIDTH*.5f),NOTE_H/(CbcGcJournalDrawing.HEIGHT*.5f),1);
            ink.render(g,0,0,5*CbcGcJournalDrawing.WIDTH/NOTE_W,9*CbcGcJournalDrawing.HEIGHT/NOTE_H,
                    (NOTE_W-5)*CbcGcJournalDrawing.WIDTH/NOTE_W,(NOTE_H-7)*CbcGcJournalDrawing.HEIGHT/NOTE_H);
            pose.popPose();
        }
        if(s.pinned())g.blit(FASTENERS[variant],(NOTE_W-58)/2,-5,58,18,0,0,256,80,256,80);
        g.flush();
        pose.popPose();
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,playerInventoryTitle,91,249,0xD8CDBD,false);
    }
    private List<Component> detailLines(Sheet sheet) {
        if(sheet==null)return List.of();
        if(net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.isReport(sheet.report()))
            return net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.lines(sheet.report());
        if(net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.isReport(sheet.report()))
            return net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.lines(sheet.report());
        if(net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.isDiagnostic(sheet.report()))
            return net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.lines(sheet.report());
        var r=sheet.report();var lines=new ArrayList<Component>();
        lines.add(Component.translatable("screen.cbc_gc.journal.detail_donor",r.getString("Donor")));
        String date=CbcGcMedicalReport.formatDate(r.getLong("CollectedAtMillis"));
        lines.add(date.isEmpty()?Component.translatable("screen.cbc_gc.journal.date_unknown")
                :Component.translatable("message.cbc_gc.medical_analyzer.collected",date));
        lines.add(Component.translatable("screen.cbc_gc.journal.detail_immune",r.getString("Immune")));
        var strains=r.getList("Strains",Tag.TAG_COMPOUND);
        if(strains.isEmpty())lines.add(Component.translatable("message.cbc_gc.medical_analyzer.none"));
        for(int i=0;i<Math.min(8,strains.size());i++) {
            var entry=strains.getCompound(i);if(!entry.hasUUID("Genome"))continue;
            var id=entry.getUUID("Genome");String alias=aliases.getString(id.toString());
            if(!alias.isBlank())lines.add(Component.literal(alias));
            String full=id.toString().toUpperCase(java.util.Locale.ROOT);
            lines.add(Component.translatable("screen.cbc_gc.journal.genome_short",full.substring(0,18)));
            lines.add(Component.literal(full.substring(18)));
            if(entry.contains("GenomeType",Tag.TAG_STRING))
                lines.add(Component.translatable("message.cbc_gc.medical_analyzer.genome_type",entry.getString("GenomeType")));
            lines.add(Component.translatable("screen.cbc_gc.journal.protection_value",
                    entry.contains("Protection",Tag.TAG_INT)?entry.getInt("Protection")+"%":"—"));
            if(entry.contains("Innate",Tag.TAG_INT))
                lines.add(Component.translatable("lab.cbc_gc.innate",CbcGcMedicalReport.innateCode(r),entry.getInt("Innate")));
        }
        return lines;
    }
    private void sheetRule(GuiGraphics g,int y) {g.fill(8,y,112,y+1,0x806E5D4B);}
    private void sheetTitle(GuiGraphics g,String key) {
        fitted(g,Component.translatable(key).getString(),8,12,104,0x533C2D);
        sheetRule(g,22);
    }
    private void sheetCode(GuiGraphics g,String code,int y) {
        if(code.length()==36) {
            fitted(g,code.substring(0,18),8,y,104,0x3D3027);
            fitted(g,code.substring(18),8,y+9,104,0x3D3027);
        } else fitted(g,"—",8,y,104,0x3D3027);
    }
    /** One paper style; only the fields and result are specific to each examination. */
    private void molecularSheet(GuiGraphics g,CompoundTag r) {
        laboratorySheet(g,r,true);
    }
    private void laboratorySheet(GuiGraphics g,CompoundTag r,boolean molecular) {
        sheetTitle(g,molecular?"molecular.cbc_gc.title":"rapid.cbc_gc.title");
        fitted(g,Component.translatable("screen.cbc_gc.journal.detail_donor",r.getString("Donor")).getString(),8,25,104,0x665243);
        fitted(g,Component.translatable("molecular.cbc_gc.collected_label").getString(),8,36,104,0x665243);
        fitted(g,net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.date(r,"CollectedAtMillis"),8,46,104,0x3D3027);
        fitted(g,Component.translatable("molecular.cbc_gc.analyzed_label").getString(),8,57,104,0x665243);
        fitted(g,net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.date(r,"AnalyzedAtMillis"),8,67,104,0x3D3027);
        fitted(g,Component.translatable("molecular.cbc_gc.reference_label").getString(),8,78,104,0x665243);
        sheetCode(g,r.hasUUID("Target")?r.getUUID("Target").toString().toUpperCase(java.util.Locale.ROOT):"",88);
        sheetRule(g,108);
        var result=molecular?Component.translatable("molecular.cbc_gc.units",r.getInt("Units"))
                :Component.translatable(r.getBoolean("Detected")?"rapid.cbc_gc.result_positive":"rapid.cbc_gc.result_negative");
        fitted(g,result.getString(),8,114,104,0x3D3027);
    }
    /** The printed checkboxes are deliberately never filled or interpreted by the game. */
    private void diagnosticSheet(GuiGraphics g,CompoundTag r) {
        int kind=r.getInt("Kind");String key=net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.kindKey(kind);
        sheetTitle(g,"diagnostic.cbc_gc."+key);
        fitted(g,Component.translatable("diagnostic.cbc_gc.patient",r.getString("Donor")).getString(),8,25,104,0x3D3027);
        fitted(g,Component.translatable("diagnostic.cbc_gc.examiner",r.getString("ExaminerName")).getString(),8,36,104,0x665243);
        fitted(g,Component.translatable("diagnostic.cbc_gc.time_label").getString(),8,47,104,0x665243);
        fitted(g,net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.date(r,"ExaminedAtMillis"),8,57,104,0x3D3027);
        sheetRule(g,68);
        if(kind==0) {
            fitted(g,Component.translatable("diagnostic.cbc_gc.temperature_label").getString(),8,75,104,0x665243);
            fitted(g,net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.temperature(r.getInt("Temperature")),8,88,104,0x3D3027);
            return;
        }
        for(int i=0;i<4;i++) {
            // Full-width rows avoid shrinking all option text to the former 45% columns.
            int bx=8,by=74+i*13;
            g.fill(bx,by,bx+5,by+5,0xff665243);g.fill(bx+1,by+1,bx+4,by+4,0xffefdfbf);
            var option=Component.translatable("diagnostic.cbc_gc."+key+".option"+i);
            var wrapped=font.split(option,147);
            if(wrapped.size()<=2) {
                g.pose().pushPose();g.pose().translate(bx+8,by,0);g.pose().scale(.65f,.65f,1);
                for(int line=0;line<wrapped.size();line++)g.drawString(font,wrapped.get(line),0,line*9,0x3D3027,false);
                g.pose().popPose();
            } else fitted(g,option.getString(),bx+8,by,96,0x3D3027);
        }
    }
    private void drawContext(GuiGraphics g) {
        var s=find(context);if(s==null)return;
        g.fill(contextX-1,contextY-1,contextX+109,contextY+73,0xFF3A2B22);
        g.fill(contextX,contextY,contextX+108,contextY+72,0xFFF0DDBA);
        String[] keys={"rename","pin","unpin","take"};
        for(int i=0;i<4;i++) {
            boolean enabled=i==0?!genome(s).isEmpty():!s.legacy() && (i==1?!s.pinned():i==2?s.pinned():!s.pinned());
            g.drawString(font,Component.translatable("screen.cbc_gc.journal."+keys[i]),contextX+5,contextY+5+i*18,enabled?0x49372B:0xA39583,false);
        }
    }
    private void drawDetail(GuiGraphics g) {
        var sheet=find(detail);if(sheet==null){detail=null;return;}
        int x=leftPos+52,y=topPos+21,w=240,h=197;
        g.fill(leftPos,topPos,leftPos+imageWidth,topPos+246,0x50000000);
        float t=Math.min(1f,(net.minecraft.Util.getMillis()-detailStarted)/220f);
        float zoom=.8f+.2f*(1-(1-t)*(1-t));
        g.pose().pushPose();g.pose().translate(x+w/2f,y+h/2f,0);g.pose().scale(zoom,zoom,1);g.pose().translate(-x-w/2f,-y-h/2f,0);
        g.blit(NOTE,x,y,w,h,0,0,480,528,480,528);
        var heading=Component.translatable("screen.cbc_gc.journal.protocol");
        g.drawString(font,heading,x+(w-font.width(heading))/2,y+13,0x48372B,false);
        g.fill(x+16,y+26,x+w-16,y+27,0x806E5D4B);
        var lines=detailLines(sheet);
        for(int i=detailScroll;i<Math.min(lines.size(),detailScroll+12);i++)
            g.drawString(font,font.plainSubstrByWidth(lines.get(i).getString(),w-32),x+16,y+33+(i-detailScroll)*12,0x48372B,false);
        var closeHint=Component.translatable("screen.cbc_gc.journal.detail_close");
        g.drawString(font,closeHint,x+(w-font.width(closeHint))/2,y+h-14,0x6C5945,false);
        g.pose().popPose();
    }
    @Override public void removed() {
        flushDrawing();toolCursor.close();
        if(pendingScale!=null)flushScale();
        super.removed();
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(key==256 && drawingTool!=0){selectTool(drawingTool);return true;}
        if(key==256 && detail!=null){detail=null;detailScroll=0;return true;}
        if(key==256 && context!=null){context=null;return true;}
        if((key==256 || key==257 || key==335) && name!=null && name.isVisible()) {
            stopEditing();return true;
        }
        // Do not let inventory shortcuts close the book while typing a name.
        if(name!=null && name.isVisible()){name.keyPressed(key,scan,mods);return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void render(GuiGraphics g,int x,int y,float tick) {
        if(!outgoingDrawing.isEmpty() && net.minecraft.Util.getMillis()-lastDrawSent>=100)flushDrawing();
        if(pendingScale!=null && net.minecraft.Util.getMillis()-scaleChanged>250)flushScale();
        long now=net.minecraft.Util.getMillis();
        float dt=lastFrame==0?0.016f:Math.min(.05f,Math.max(0,now-lastFrame)/1000f);
        float step=1f-(float)Math.exp(-dt*9);lastFrame=now;
        for(var s:sheets) {
            float current=visualScale(s),target=targetScale(s);
            animatedScales.put(s.id(),current+(target-current)*step);
            float lift=lifts.getOrDefault(s.id(),0f),desired=s.id().equals(dragging)?1f:0f;
            lifts.put(s.id(),lift+(desired-lift)*step);
            var motion=motions.computeIfAbsent(s.id(),id->new Motion(nx(s),ny(s)));
            float tx=s.id().equals(dragging)?(float)dragX:nx(s),ty=s.id().equals(dragging)?(float)dragY:ny(s);
            motion.x+=(tx-motion.x)*step;motion.y+=(ty-motion.y)*step;
            float targetWobble=s.id().equals(dragging)?(float)Math.sin(now/150.0)*2f:0f;
            motion.velocity+=(targetWobble-motion.wobble)*45f*dt;
            motion.velocity*=(float)Math.exp(-7f*dt);
            motion.wobble+=motion.velocity*dt;
        }
        int sx=(int)(x/uiScale),sy=(int)(y/uiScale);
        g.pose().pushPose();g.pose().scale(uiScale,uiScale,1);
        super.render(g,sx,sy,tick);renderTooltip(g,sx,sy);
        g.pose().pushPose();g.pose().translate(0,0,400);
        if(context!=null)drawContext(g);
        if(detail!=null)drawDetail(g);
        g.pose().popPose();
        var hovered=hit(sx,sy);
        if(hovered!=null && drawingTool==0 && dragging==null && context==null && detail==null && !name.isVisible() && menu.getCarried().isEmpty()) {
            var lines=new ArrayList<Component>(CbcGcMedicalReport.lines(hovered.report()));
            if(hovered.legacy())lines.add(Component.translatable("screen.cbc_gc.journal.legacy"));
            else lines.add(Component.translatable("screen.cbc_gc.journal.controls"));
            g.renderComponentTooltip(font,lines,sx,sy);
        }
        int hoveredTool=toolAt(sx,sy);
        if(hoveredTool!=0 && !strokeDown)
            g.renderComponentTooltip(font,List.of(
                    Component.translatable("screen.cbc_gc.journal.tool."+(hoveredTool==1?"pencil":"eraser")),
                    Component.translatable("screen.cbc_gc.journal.tool.controls")),sx,sy);
        g.pose().popPose();
    }
}
