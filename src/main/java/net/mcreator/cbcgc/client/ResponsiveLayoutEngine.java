package net.mcreator.cbcgc.client;

import java.util.ArrayList;
import java.util.List;
import net.mcreator.cbcgc.client.CbcGcBioWorkbenchLayout.*;

/** Pure layout in Minecraft logical GUI pixels. No GUI-scale or framebuffer input. */
public final class ResponsiveLayoutEngine {
    public enum Anchor { TOP_LEFT, TOP_RIGHT, BOTTOM, FILL }
    public record PanelSpec(int min,int preferred,int max,int grow,int shrink,int padding,Anchor anchor) { }
    public static final PanelSpec STRUCTURE=new PanelSpec(220,260,280,0,1,8,Anchor.TOP_LEFT);
    public static final PanelSpec INFORMATION=new PanelSpec(190,270,290,0,1,8,Anchor.TOP_RIGHT);
    public static final PanelSpec WORKSPACE=new PanelSpec(240,362,Integer.MAX_VALUE,1,1,8,Anchor.FILL);
    public static final PanelSpec HEADER=new PanelSpec(24,42,42,0,1,6,Anchor.TOP_LEFT);
    public static final PanelSpec PREVIEW=new PanelSpec(64,102,Integer.MAX_VALUE,1,1,8,Anchor.FILL);
    // Four inventory rows, hotbar gap, title and outer padding; never scaled.
    public static final PanelSpec INVENTORY=new PanelSpec(6+4*18+4+12,26+4*22+4+18,
            26+4*22+4+18,0,0,8,Anchor.BOTTOM);

    /** Values measured with the active Font, including the active language. */
    public record TextMetrics(int properties,int appearance,int create,int clear,int type,int informationLines) {
        public TextMetrics(int properties,int appearance,int create,int clear,int type) {
            this(properties,appearance,create,clear,type,18);
        }
        public static TextMetrics defaults(){return new TextMetrics(48,66,42,48,100);}
        public int informationMinimum(){return Math.max(160,2*(Math.max(properties,appearance)+6)+8);}
        public TextMetrics withInformationLines(int lines){return new TextMetrics(properties,appearance,create,clear,type,lines);}
    }

    public record PanelUsage(String name,Rect outer,Rect useful,PanelSpec spec) {
        public double percent(){return outer.width()*outer.height()==0?0:
                100.0*useful.width()*useful.height()/(outer.width()*outer.height());}
    }

    /** Bounded flex allocation. Surplus grows only grow-enabled tracks. */
    public static int[] flex(int available,PanelSpec... specs) {
        int[] sizes=new int[specs.length];
        int total=0;
        for(int i=0;i<specs.length;i++) {
            sizes[i]=Math.max(specs[i].min(),Math.min(specs[i].max(),specs[i].preferred()));
            total+=sizes[i];
        }
        while(total!=available) {
            boolean changed=false;
            boolean growing=total<available;
            for(int i=0;i<specs.length && total!=available;i++) {
                var s=specs[i];
                int weight=growing?s.grow():s.shrink();
                int capacity=growing?s.max()-sizes[i]:sizes[i]-s.min();
                int amount=Math.min(Math.abs(available-total),Math.min(capacity,weight));
                if(amount>0) {
                    sizes[i]+=growing?amount:-amount;
                    total+=growing?amount:-amount;changed=true;
                }
            }
            if(!changed)break;
        }
        return sizes;
    }

    /** One immutable geometry snapshot shared by painting, slots and input. */
    public record LayoutBounds(int width,int height,Layout panels,Rect workspaceContent,
            Rect type,Rect preview,Rect expandedPreview,Rect create,Rect clear,Rect progress,Rect theme,
            Rect effects,Rect effectContent,List<Rect> tabs,List<Point> playerSlots,
            List<Point> operationSlots,List<Point> chassisSlots,int slotStep,
            List<Rect> rightTabs,Rect informationContent,Rect inventoryItems,Rect equipment,Rect controls,
            String selectionReason,TextMetrics textMetrics) {
        public LayoutBounds {
            tabs=List.copyOf(tabs);playerSlots=List.copyOf(playerSlots);
            operationSlots=List.copyOf(operationSlots);chassisSlots=List.copyOf(chassisSlots);
            rightTabs=List.copyOf(rightTabs);
        }
        public Mode mode(){return panels.mode();}
        public double dockedAreaPercent() {
            long assigned=0;
            for(var r:List.of(panels.workspace(),panels.information(),inventoryItems,equipment,controls))
                assigned+=(long)r.width()*r.height();
            int bottom=Math.max(panels.information().bottom(),panels.inventory().bottom());
            long available=(long)panels.header().width()*(bottom-panels.workspace().y());
            return available<=0?0:100.0*assigned/available;
        }
        public Rect selectedPanel(int tab) {
            return switch(tab) {
                case 1 -> panels.structure();
                case 2 -> panels.information();
                case 3 -> expandedPreview;
                default -> panels.workspace();
            };
        }
        public List<PanelUsage> usage() {
            var infoSpec=mode()==Mode.COMPACT?new PanelSpec(textMetrics.informationMinimum(),210,290,0,1,6,Anchor.TOP_RIGHT):INFORMATION;
            var result=new ArrayList<>(List.of(new PanelUsage("header",panels.header(),inset(panels.header(),4),HEADER),
                    new PanelUsage("workspace",panels.workspace(),workspaceContent,WORKSPACE),
                    new PanelUsage("information",panels.information(),informationContent,infoSpec),
                    new PanelUsage("preview",preview,preview,PREVIEW),
                    new PanelUsage("inventory",panels.inventory(),inset(panels.inventory(),6),INVENTORY),
                    new PanelUsage("equipment",equipment,inset(equipment,4),INVENTORY),
                    new PanelUsage("controls",controls,inset(controls,4),INVENTORY)));
            if(mode()==Mode.WIDE)result.add(new PanelUsage("structure",panels.structure(),inset(panels.structure(),8),STRUCTURE));
            return List.copyOf(result);
        }
    }

    public static LayoutBounds calculate(int width,int height) {
        return calculate(width,height,TextMetrics.defaults());
    }

    public static Rect inset(Rect r,int padding) {
        return new Rect(r.x()+padding,r.y()+padding,Math.max(1,r.width()-2*padding),Math.max(1,r.height()-2*padding));
    }

    public static LayoutBounds calculate(int width,int height,TextMetrics text) {
        return calculateInternal(width,height,text,null);
    }

    public static LayoutBounds calculate(int width,int height,TextMetrics text,UiDensityMode selected) {
        var resolution=UiDensityResolver.resolve(selected,width,height,text);
        return calculateDocked(width,height,text,UiDensityProfile.of(resolution.effective()));
    }

    /**
     * Content-sized footer tracks dock to the workspace, while the independent
     * inspector/preview column uses the remaining full height. No window/scale
     * templates or width caps on the combined footer.
     */
    private static LayoutBounds calculateDocked(int width,int height,TextMetrics text,UiDensityProfile p) {
        if(width<320 || height<240)throw new IllegalArgumentException("Minimum logical GUI is 320x240");
        int outer=p.outerPadding(),gap=p.panelGap(),available=width-2*outer;
        int slotPadding=Math.min(6,p.panelPadding());
        if(160+124+4*slotPadding+gap>available)slotPadding=2;
        int inventoryWidth=160+2*slotPadding;
        int equipmentMinimum=124+2*slotPadding;
        int supportMinimum=Math.max(equipmentMinimum,48+gap+2*slotPadding);
        int footerMinimum=inventoryWidth+gap+supportMinimum;
        int sideMinimum=Math.max(104,Math.max(text.properties(),text.appearance())+2*p.panelPadding());
        boolean fullHeightSide=available>=footerMinimum+gap+sideMinimum;
        int sidePreferred=Math.max(p.preferredPanelWidth(),available*28/100);
        int sideWidth=fullHeightSide?Math.min(sidePreferred,available-gap-footerMinimum):
                Math.min(sidePreferred,available-gap-160);
        sideWidth=Math.max(80,sideWidth);
        int mainWidth=available-gap-sideWidth;
        int footerWidth=fullHeightSide?mainWidth:available;
        int controlMinimum=Math.max(64,Math.max(text.create(),text.clear())+2*p.buttonPadding()+2*slotPadding);
        boolean footerColumns=footerWidth>=inventoryWidth+equipmentMinimum+controlMinimum+2*gap;
        int inventoryTitle=footerColumns?12:0;
        int inventoryHeight=74+2*slotPadding+inventoryTitle;
        int controlsHeight=(footerColumns?2:1)*p.buttonHeight()+gap+6+14+2*slotPadding;
        int equipmentHeight=16+2*slotPadding;
        int footerHeight=Math.max(inventoryHeight,footerColumns?controlsHeight:equipmentHeight+gap+controlsHeight);
        Rect header=new Rect(outer,outer,available,Math.max(24,p.headerHeight()));
        int top=header.bottom()+gap,footerY=height-outer-footerHeight;
        Rect inventory=new Rect(outer,footerY,footerWidth,footerHeight);
        Rect workspace=new Rect(outer,top,mainWidth,footerY-gap-top);
        Rect information=new Rect(workspace.right()+gap,top,sideWidth,
                (fullHeightSide?height-outer:footerY-gap)-top);
        Mode mode=footerColumns?Mode.WIDE:fullHeightSide?Mode.COMPACT:Mode.MINIMAL;
        Layout panels=new Layout(mode,header,header,workspace,information,inventory);
        Rect content=new Rect(workspace.x()+p.panelPadding(),workspace.y()+18,
                workspace.width()-2*p.panelPadding(),workspace.height()-18-p.panelPadding());

        int typeWidth=Math.min(Math.min(160,header.width()-156),Math.max(100,text.type()+12));
        Rect type=new Rect(header.x()+8,header.y()+2,typeWidth,header.height()-4);
        var chassis=new ArrayList<Point>();
        for(int i=0;i<4;i++)chassis.add(new Point(type.right()+12+i*18,header.y()+(header.height()-16)/2));
        Rect theme=new Rect(header.right()-48,header.y()+2,20,20);
        Rect effects=new Rect(header.right()-24,header.y()+2,20,20);
        Rect effectContent=new Rect(Math.max(outer,header.right()-254),header.bottom()+4,
                Math.min(248,available),100);

        Rect items=new Rect(outer,footerY,inventoryWidth,footerHeight);
        Rect equipment,controls;
        if(footerColumns) {
            int controlWidth=Math.min(Math.max(controlMinimum,160),footerWidth-inventoryWidth-equipmentMinimum-2*gap);
            controls=new Rect(inventory.right()-controlWidth,footerY,controlWidth,footerHeight);
            equipment=new Rect(items.right()+gap,footerY,controls.x()-items.right()-2*gap,footerHeight);
        } else {
            int supportX=items.right()+gap,supportWidth=inventory.right()-supportX;
            equipment=new Rect(supportX,footerY,supportWidth,equipmentHeight);
            controls=new Rect(supportX,equipment.bottom()+gap,supportWidth,footerHeight-equipmentHeight-gap);
        }
        var player=new ArrayList<Point>();
        for(int i=0;i<36;i++)player.add(new Point(items.x()+slotPadding+(i%9)*18,
                items.y()+slotPadding+inventoryTitle+(i/9)*18+(i>=27?4:0)));
        var operations=new ArrayList<Point>();
        int operationY=equipment.y()+slotPadding+(footerColumns?Math.min(26,footerHeight-16-2*slotPadding):0);
        int firstX=equipment.x()+slotPadding;
        if(footerColumns) {
            for(int i=0;i<4;i++)operations.add(new Point(firstX+i*18,operationY));
            int kitX=Math.max(firstX+72,equipment.x()+equipment.width()/2);
            kitX=Math.min(kitX,equipment.right()-slotPadding-52);
            for(int i=0;i<2;i++)operations.add(new Point(kitX+i*18,operationY));
            operations.add(new Point(equipment.right()-slotPadding-16,operationY));
        } else for(int i=0;i<7;i++)operations.add(new Point(firstX+i*18,operationY));
        Rect create,clear;
        if(footerColumns) {
            create=new Rect(controls.x()+slotPadding,controls.y()+slotPadding,controls.width()-2*slotPadding,p.buttonHeight());
            clear=new Rect(create.x(),create.bottom()+gap,create.width(),p.buttonHeight());
        } else {
            int buttonWidth=(controls.width()-2*slotPadding-gap)/2;
            create=new Rect(controls.x()+slotPadding,controls.y()+slotPadding,buttonWidth,p.buttonHeight());
            clear=new Rect(create.right()+gap,create.y(),controls.right()-slotPadding-create.right()-gap,p.buttonHeight());
        }
        Rect progress=new Rect(controls.x()+slotPadding,controls.bottom()-slotPadding-20,controls.width()-2*slotPadding,6);

        int padding=p.panelPadding(),sideHeight=information.height();
        int previewReserve=Math.min(Math.max(32,information.width()+18),Math.max(32,sideHeight*55/100));
        int propertiesMinimum=Math.min(sideHeight/2,18+3*p.rowHeight());
        int propertiesHeight=Math.max(propertiesMinimum,Math.min(18+12+text.informationLines()*p.rowHeight(),
                sideHeight-previewReserve));
        Rect properties=new Rect(information.x()+padding,information.y()+18,
                information.width()-2*padding,Math.max(12,propertiesHeight-18-gap));
        Rect preview=new Rect(information.x()+padding,information.y()+propertiesHeight+18,
                information.width()-2*padding,Math.max(12,sideHeight-propertiesHeight-18-padding));
        var tabs=new ArrayList<Rect>();
        for(int i=0;i<4;i++)tabs.add(new Rect(header.x(),header.y(),0,0));
        String reason=(fullHeightSide?"Full-height inspector fills lower-right corner":"Narrow window: footer spans full width")
                +"; "+(footerColumns?"three independent footer tracks":"equipment and controls stacked beside inventory")
                +"; preview reserved before allocating scrollable properties";
        return new LayoutBounds(width,height,panels,content,type,preview,preview,create,clear,progress,
                theme,effects,effectContent,tabs,player,operations,chassis,18,List.of(),properties,
                items,equipment,controls,reason,text);
    }

    private static LayoutBounds calculateInternal(int width,int height,TextMetrics text,UiDensityProfile density) {
        if(width<320 || height<240)throw new IllegalArgumentException("Minimum logical GUI is 320x240");
        int gap=density==null?6:density.panelGap();
        int outer=density==null?6:density.outerPadding();
        Mode mode=width>=900 && height>=500?Mode.WIDE:
                width>=560 && height>=330?Mode.COMPACT:Mode.MINIMAL;
        if(density!=null) {
            int wideWidth=Math.max(242+276+2*112+6+12+2*outer,
                    STRUCTURE.min()+WORKSPACE.min()+Math.max(INFORMATION.min(),text.informationMinimum())+2*outer+2*gap);
            int wideHeight=2*outer+2*gap+density.headerHeight()+INVENTORY.preferred()+284;
            int compactWidth=170+154+Math.max(100,Math.max(text.create(),text.clear())+12)+2*outer+24;
            int compactHeight=2*outer+2*gap+Math.max(24,density.headerHeight())+94+130;
            mode=width>=wideWidth && height>=wideHeight?Mode.WIDE:
                    width>=Math.max(480,compactWidth) && height>=compactHeight?Mode.COMPACT:Mode.MINIMAL;
        }
        int headerHeight=mode==Mode.WIDE?HEADER.preferred():mode==Mode.COMPACT?28:HEADER.min();
        int footerHeight=mode==Mode.WIDE?INVENTORY.preferred():INVENTORY.min();
        if(density!=null) {
            headerHeight=Math.max(24,density.headerHeight());
            footerHeight=mode==Mode.WIDE?118:94;
        }
        Rect header=new Rect(outer,outer,width-2*outer,headerHeight);
        Rect inventory=new Rect(outer,height-outer-footerHeight,
                density==null?width-2*outer:Math.min(width-2*outer,mode==Mode.WIDE?800:760),footerHeight);
        int top=header.bottom()+gap,bottom=inventory.y()-gap;
        Rect structure,workspace,information;
        if(mode==Mode.WIDE) {
            int available=width-2*outer-2*gap;
            PanelSpec info=density==null?INFORMATION:new PanelSpec(INFORMATION.min(),
                    Math.max(INFORMATION.min(),density.preferredPanelWidth()),330,0,1,density.panelPadding(),Anchor.TOP_RIGHT);
            PanelSpec chassis=density==null?STRUCTURE:new PanelSpec(STRUCTURE.min(),
                    Math.max(STRUCTURE.min(),Math.min(280,density.preferredPanelWidth())),280,0,1,density.panelPadding(),Anchor.TOP_LEFT);
            int[] tracks=flex(available,chassis,WORKSPACE,info);
            int left=tracks[0],right=tracks[2];
            structure=new Rect(outer,top,left,bottom-top);
            workspace=new Rect(structure.right()+gap,top,available-left-right,bottom-top);
            information=new Rect(workspace.right()+gap,top,right,bottom-top);
        } else if(mode==Mode.COMPACT) {
            // Structure is a group inside the header, not another horizontal band.
            structure=header;
            int right=Math.min(width-2*outer-gap-WORKSPACE.min(),
                    Math.max(density==null?text.informationMinimum():100,
                            Math.min(density==null?210:density.preferredPanelWidth(),(width-2*outer-gap)/3)));
            if(density==null)right=Math.min(width-3*gap-WORKSPACE.min(),
                    Math.max(text.informationMinimum(),Math.min(210,(width-3*gap)/4)));
            workspace=new Rect(outer,top,width-2*outer-gap-right,bottom-top);
            information=new Rect(workspace.right()+gap,top,right,bottom-top);
        } else {
            structure=workspace=information=new Rect(outer,top,width-2*outer,bottom-top);
            if(density!=null) {
                structure=header;
                int right=Math.min(140,Math.max(100,(width-2*outer-gap)/3));
                workspace=new Rect(outer,top,width-2*outer-gap-right,bottom-top);
                information=new Rect(workspace.right()+gap,top,right,bottom-top);
            }
        }
        Layout panels=new Layout(mode,header,structure,workspace,information,inventory);
        Rect content=new Rect(workspace.x()+8,workspace.y()+20,
                workspace.width()-16,Math.max(1,workspace.height()-36));
        if(density!=null)content=new Rect(workspace.x()+density.panelPadding(),workspace.y()+20,
                workspace.width()-2*density.panelPadding(),Math.max(1,workspace.height()-24-density.panelPadding()));
        Rect type,preview;
        var chassis=new ArrayList<Point>();
        if(mode==Mode.WIDE) {
            type=new Rect(structure.x()+8,structure.y()+22,structure.width()-16,20);
            for(int i=0;i<4;i++)chassis.add(new Point(structure.x()+16,structure.y()+76+i*32));
            preview=new Rect(structure.x()+8,structure.y()+212,structure.width()-16,
                    Math.max(PREVIEW.min(),structure.height()-220));
        } else if(mode==Mode.COMPACT || density!=null) {
            int typeWidth=Math.min(density==null?160:Math.min(160,header.width()-156),Math.max(100,text.type()+12));
            type=new Rect(structure.x()+8,structure.y()+2,typeWidth,Math.min(24,headerHeight-4));
            for(int i=0;i<4;i++)chassis.add(new Point(type.right()+12+i*18,structure.y()+(headerHeight-16)/2));
            preview=new Rect(information.x()+6,information.y()+24,information.width()-12,information.height()-30);
        } else {
            type=new Rect(structure.x()+8,structure.y()+18,structure.width()-16,20);
            for(int i=0;i<4;i++)chassis.add(new Point(structure.x()+12+i*70,structure.y()+48));
            preview=new Rect(structure.x()+8,structure.y()+70,structure.width()-16,
                    Math.max(1,structure.height()-78));
        }
        var player=new ArrayList<Point>();
        var operations=new ArrayList<Point>();
        int step=mode==Mode.WIDE && density==null?22:18;
        for(int i=0;i<36;i++)player.add(new Point(inventory.x()+12+(i%9)*step,
                inventory.y()+(mode==Mode.WIDE?26:6)+(i/9)*step+(i>=27?4:0)));
        int operationX=inventory.x()+(mode==Mode.WIDE?242:180);
        int operationStep=mode==Mode.WIDE?38:18;
        int operationY=inventory.y()+(mode==Mode.WIDE?48:6);
        for(int i=0;i<7;i++)operations.add(new Point(operationX+i*operationStep,operationY));
        int buttonX=mode==Mode.WIDE?Math.max(operationX+276,inventory.right()-244):operationX;
        int buttonY=inventory.y()+(mode==Mode.WIDE?48:30);
        int buttonWidth=mode==Mode.WIDE?112:58;
        Rect create=new Rect(buttonX,buttonY,buttonWidth,22);
        Rect clear=new Rect(create.right()+6,buttonY,buttonWidth,22);
        Rect progress=new Rect(operationX,inventory.y()+(mode==Mode.WIDE?88:60),
                mode==Mode.WIDE?Math.max(124,inventory.right()-operationX-12):124,6);
        Rect inventoryItems=new Rect(inventory.x()+6,inventory.y()+6,
                mode==Mode.WIDE?214:170,inventory.height()-12);
        Rect equipment=new Rect(operationX-4,inventory.y()+6,Math.max(132,7*operationStep),inventory.height()-12);
        Rect controls=new Rect(create.x()-4,inventory.y()+6,clear.right()-create.x()+8,inventory.height()-12);
        if(density!=null && mode==Mode.MINIMAL) {
            equipment=new Rect(operationX-2,inventory.y()+4,128,20);
            controls=new Rect(operationX-2,inventory.y()+28,128,44);
        }
        if(mode==Mode.COMPACT) {
            int controlWidth=Math.max(130,Math.max(text.create(),text.clear())+12);
            controls=new Rect(inventory.right()-6-controlWidth,inventory.y()+6,controlWidth,inventory.height()-12);
            equipment=new Rect(inventoryItems.right()+6,inventory.y()+6,
                    controls.x()-inventoryItems.right()-12,inventory.height()-12);
            operations.clear();
            // Three independently anchored groups retain 18px step within each group.
            for(int i=0;i<4;i++)operations.add(new Point(equipment.x()+6+i*18,equipment.y()+24));
            for(int i=0;i<2;i++)operations.add(new Point(equipment.x()+Math.max(78,equipment.width()/2)+i*18,equipment.y()+24));
            operations.add(new Point(equipment.right()-22,equipment.y()+24));
            create=new Rect(controls.x()+4,controls.y()+4,controls.width()-8,22);
            clear=new Rect(controls.x()+4,controls.y()+30,controls.width()-8,22);
            progress=new Rect(controls.x()+4,controls.y()+58,controls.width()-8,6);
        }
        if(density!=null) {
            create=new Rect(create.x(),create.y(),create.width(),density.buttonHeight());
            clear=new Rect(clear.x(),clear.y(),clear.width(),density.buttonHeight());
        }
        if(mode==Mode.WIDE) {
            // Progress belongs to the action group, not the combined footer.
            // The footer is painted as independent equipment/control backings.
            progress=new Rect(controls.x()+4,inventory.y()+88,controls.width()-8,6);
        }
        Rect theme=new Rect(header.right()-76,header.y()+4,70,header.height()-8);
        Rect effects=new Rect(theme.x()-30,header.y()+4,24,header.height()-8);
        if(density!=null) {
            theme=new Rect(header.right()-48,header.y()+2,20,20);
            effects=new Rect(header.right()-24,header.y()+2,20,20);
        }
        var tabs=new ArrayList<Rect>();
        int tabsWidth=mode==Mode.MINIMAL && density==null?(effects.x()-header.x()-8)/4:0;
        for(int i=0;i<4;i++)tabs.add(new Rect(header.x()+4+i*tabsWidth,header.y()+2,tabsWidth,header.height()-4));
        Rect effectContent=new Rect(Math.max(gap,header.right()-254),header.bottom()+4,
                Math.min(248,width-2*gap),100);
        Rect expandedPreview=new Rect(workspace.x()+8,workspace.y()+24,workspace.width()-16,workspace.height()-32);
        var rightTabs=new ArrayList<Rect>();
        int tabWidth=(information.width()-8)/2;
        rightTabs.add(new Rect(information.x()+4,information.y()+2,tabWidth,18));
        rightTabs.add(new Rect(information.x()+4+tabWidth,information.y()+2,information.width()-8-tabWidth,18));
        Rect informationContent=new Rect(information.x()+6,information.y()+24,information.width()-12,
                Math.max(1,information.height()-30));
        if(mode!=Mode.MINIMAL || density!=null)expandedPreview=preview=informationContent;
        if(density!=null) {
            // Content is never hidden behind a view selector. Wide uses the free
            // space below chassis slots; narrow layouts stack two live sections.
            rightTabs.clear();
            int padding=density.panelPadding();
            if(mode==Mode.WIDE) {
                informationContent=new Rect(information.x()+padding,information.y()+18,
                        information.width()-2*padding,information.height()-18-padding);
                preview=new Rect(structure.x()+8,structure.y()+212,structure.width()-16,
                        structure.height()-220);
            } else {
                int split=information.height()*3/5;
                informationContent=new Rect(information.x()+padding,information.y()+16,
                        information.width()-2*padding,Math.max(12,split-18));
                preview=new Rect(information.x()+padding,information.y()+split+16,
                        information.width()-2*padding,Math.max(12,information.height()-split-16-padding));
            }
            expandedPreview=preview;
        }
        String reason=switch(mode) {
            case WIDE -> "width >= 900 and height >= 500";
            case COMPACT -> "width >= 560 and height >= 330; structure fits header";
            case MINIMAL -> width<560?"width < 560; secondary views tabbed":"height < 330; secondary views tabbed";
        };
        if(density!=null)reason=switch(mode) {
            case WIDE -> "Structure + workspace + measured information fit horizontally and vertically";
            case COMPACT -> "Structure in header; properties and preview simultaneously visible in stacked sections";
            case MINIMAL -> "Dense footer and stacked properties/preview preserve all views; information scrolls independently";
        };
        return new LayoutBounds(width,height,panels,content,type,preview,expandedPreview,create,clear,progress,
                theme,effects,effectContent,tabs,player,operations,chassis,step,
                rightTabs,informationContent,inventoryItems,equipment,controls,reason,text);
    }
    private ResponsiveLayoutEngine(){ }
}
