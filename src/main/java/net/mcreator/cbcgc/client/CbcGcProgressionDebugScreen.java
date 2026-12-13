package net.mcreator.cbcgc.client;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.mcreator.cbcgc.bio.CbcGcImmuneCodes;
import net.mcreator.cbcgc.bio.CbcGcOrganEffectRules;
import net.mcreator.cbcgc.network.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** Non-pausing inspector: server snapshots, no client-side simulation or global GUI-scale changes. */
public final class CbcGcProgressionDebugScreen extends Screen {
    private static final int TEXT=0xE2EAF3,MUTED=0x9EADC0,CYAN=0x53D8EA,GOLD=0xEDBC65,GREEN=0x7FE0AD;
    private static final String[] TABS={"overview","symptoms","modules","organs","treatment"};
    private static final DateTimeFormatter UTC=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss 'UTC'").withZone(ZoneOffset.UTC);
    private CompoundTag data;
    private UUID selected;
    private int tab,scroll,contentHeight,refreshTicks;
    private long receivedAt;
    private int left,panelWidth,bodyTop,bodyBottom,columns,tabWidth;
    private Button previous,nextStrain;
    private record Meter(String name,double value,int color) {}
    private record Card(String title,int accent,List<String> lines,List<Meter> meters,String organ) {
        Card(String title,int accent,List<String> lines,List<Meter> meters){this(title,accent,lines,meters,"");}
    }
    private record TestButton(int x,int y,int width,String organ,int preset) {
        boolean contains(double mx,double my){return mx>=x && mx<x+width && my>=y && my<y+18;}
    }
    private final List<TestButton> tests=new ArrayList<>();
    private long lastTestClick;
    private CbcGcProgressionDebugScreen(CompoundTag data) {
        super(tr("title"));update(data);
    }
    private static Component tr(String key,Object... args){return Component.translatable("debug.cbc_gc.progression."+key,args);}
    private static String text(String key,Object... args){return tr(key,args).getString();}
    private static String pct(double n){return String.format(Locale.ROOT,"%.1f%%",n*100);}
    private static String number(double n){return String.format(Locale.ROOT,"%.3f",n);}
    private static String duration(long millis) {
        if(millis<0)return text("unscheduled");
        long seconds=(millis+999)/1000;
        return String.format(Locale.ROOT,"%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    private static String code(int[] code) {
        return Arrays.stream(code).mapToObj(CbcGcImmuneCodes::pairName).collect(java.util.stream.Collectors.joining(" · "));
    }
    private static String field(String key,Object value){return text(key)+": "+value;}
    public static void accept(CbcGcProgressionDebugSnapshot payload) {
        var mc=Minecraft.getInstance();if(mc.player==null)return;
        if(payload.open())mc.setScreen(new CbcGcProgressionDebugScreen(payload.data()));
        else if(mc.screen instanceof CbcGcProgressionDebugScreen screen
                && screen.data.getUUID("Target").equals(payload.data().getUUID("Target")))screen.update(payload.data());
    }
    private void update(CompoundTag next) {
        data=next.copy();receivedAt=System.currentTimeMillis();
        var rows=data.getList("Infections",Tag.TAG_COMPOUND);
        boolean found=false;for(int i=0;i<rows.size();i++)if(rows.getCompound(i).getUUID("Strain").equals(selected))found=true;
        if(!found)selected=rows.isEmpty()?null:rows.getCompound(0).getUUID("Strain");
    }
    private CompoundTag infection() {
        var rows=data.getList("Infections",Tag.TAG_COMPOUND);
        for(int i=0;i<rows.size();i++)if(rows.getCompound(i).getUUID("Strain").equals(selected))return rows.getCompound(i);
        return new CompoundTag();
    }
    @Override protected void init() {
        tests.clear();
        panelWidth=Math.min(750,width-20);left=(width-panelWidth)/2;
        columns=panelWidth<510?3:TABS.length;
        tabWidth=(panelWidth-(columns-1)*4)/columns;
        bodyTop=columns<TABS.length?118:94;bodyBottom=height-28;
        int navWidth=25,closeWidth=60;
        previous=addRenderableWidget(Button.builder(Component.literal("‹"),b->select(-1)).bounds(left,42,navWidth,20).build());
        nextStrain=addRenderableWidget(Button.builder(Component.literal("›"),b->select(1)).bounds(left+panelWidth-closeWidth-29,42,navWidth,20).build());
        addRenderableWidget(Button.builder(tr("close"),b->onClose()).bounds(left+panelWidth-closeWidth,42,closeWidth,20).build());
        for(int i=0;i<TABS.length;i++) {
            final int choice=i;
            addRenderableWidget(Button.builder(tr(TABS[i]),b->{tab=choice;scroll=0;tests.clear();})
                    .bounds(left+(i%columns)*(tabWidth+4),67+(i/columns)*24,tabWidth,20).build());
        }
    }
    private void select(int direction) {
        if(tab>=3)return;
        var rows=data.getList("Infections",Tag.TAG_COMPOUND);if(rows.isEmpty())return;
        int current=0;for(int i=0;i<rows.size();i++)if(rows.getCompound(i).getUUID("Strain").equals(selected))current=i;
        selected=rows.getCompound(Math.floorMod(current+direction,rows.size())).getUUID("Strain");scroll=0;tests.clear();
    }
    @Override public void tick() {
        if(++refreshTicks>=20){refreshTicks=0;PacketDistributor.sendToServer(new CbcGcProgressionDebugRequest(data.getInt("TargetId")));}
    }
    private static String factor(CompoundTag row,String key) { return "×"+number(row.getDouble(key)); }
    private List<Card> treatmentCards() {
        var t=data.getCompound("Treatment");
        if(t.isEmpty())return List.of(new Card(text("treatment"),MUTED,List.of(text("player_only")),List.of()));
        var cards=new ArrayList<Card>();
        int severity=t.getInt("Severity");
        var lines=new ArrayList<String>();
        lines.add(field("total_load",number(t.getDouble("Total"))));
        lines.add(field("overload",number(t.getDouble("Excess"))+" · "+text("severity."+severity)));
        if(t.getDouble("Overlap")>0)lines.add(field("overlap","+"+number(t.getDouble("Overlap"))));
        if(severity>0)lines.add(field("next_pulse",duration(t.getInt("Pulse")*50L)));
        lines.add(field("temperature",String.format(Locale.ROOT,"%.1f °C",t.getInt("Temperature")/10.0)));
        lines.add(field("bleed",duration(t.getLong("BleedTicks")*50)));
        cards.add(new Card(text("drug_load"),severity>0?GOLD:GREEN,lines,List.of(
                new Meter(text("liver_load"),t.getDouble("LiverStress"),GOLD),
                new Meter(text("kidney_load"),t.getDouble("KidneyStress"),GOLD))));
        var care=new ArrayList<String>();
        care.add(field("care",text("care."+t.getString("Care"))+" · "+factor(t,"CareRate")));
        if(t.getInt("BagTicks")>=0)care.add(field("bag_time",duration(t.getInt("BagTicks")*50L)));
        care.add(field("food_rate",t.getInt("Food")+"/20 · "+factor(t,"FoodRate")));
        care.add(field("strain",duration(t.getInt("StrainTicks")*50L)+" · "+factor(t,"StrainRate")));
        care.add(field("repair_rate",factor(t,"Recovery")));
        care.add(text("repair_hint"));
        var crises=data.getCompound("Organs").getCompound("Effects").getCompound("Crises");
        for(var id:List.of("liver","kidneys")) {
            var crisis=crises.getCompound(id);
            if(crisis.contains("Progress"))care.add(text("organ."+id)+" · "+support(crisis));
        }
        cards.add(new Card(text("rehab"),CYAN,care,List.of()));
        cards.add(new Card(text("metabolism"),GREEN,List.of(
                field("liver_rate",factor(t,"LiverRate")),field("kidney_rate",factor(t,"KidneyRate")),
                field("bleed_extra","+"+duration(t.getInt("BleedExtra")*1000L)),text("drug_hint")),List.of()));
        var drugs=t.getList("Drugs",Tag.TAG_COMPOUND);
        if(drugs.isEmpty())cards.add(new Card(text("no_drugs"),MUTED,List.of(),List.of()));
        for(int i=0;i<drugs.size();i++) {
            var drug=drugs.getCompound(i);
            cards.add(new Card(Component.translatable("item.cbc_gc."+drug.getString("Id")).getString(),
                    drug.getDouble("Load")>2?GOLD:CYAN,List.of(
                    field("therapy_timer",duration(drug.getInt("Seconds")*1000L)),
                    field("remaining_load",number(drug.getDouble("Load"))),
                    field("elimination",number(drug.getDouble("PerMinute")))),List.of()));
        }
        return cards;
    }
    private static String support(CompoundTag crisis) {
        return field("support",pct(crisis.getDouble("Progress")))+" · "+(crisis.getBoolean("Resting")
                ?text("pulse_paused"):field("next_damage",duration(crisis.getInt("PulseTicks")*50L)));
    }
    private List<Card> cards() {
        if(tab==4)return treatmentCards();
        var cards=new ArrayList<Card>();var state=infection();
        if(tab==3) {
            cards.add(new Card(text("organs"),CYAN,List.of(data.getString("Name"),text("organ_hint"),text("organ_balance"),
                    text("organ_test_warning"),text("organ_test_hint")),List.of()));
            var effects=data.getCompound("Organs").getCompound("Effects");
            cards.add(new Card(text("organ_effects"),CYAN,List.of(
                    field("sprint_limit",effects.getInt("SprintSeconds")==0?text("no_limit"):effects.getInt("SprintSeconds")+" s"),
                    field("rest_limit",effects.getInt("RestSeconds")==0?text("no_limit"):effects.getInt("RestSeconds")+" s / "+effects.getInt("RestSeconds")*2+" s"),
                    field("recovery_delay",number(effects.getInt("RecoveryDelay")*.05)+" s")),
                    List.of()));
            cards.add(new Card(text("organ_effects"),CYAN,List.of(
                    field("jump_cost",pct(effects.getDouble("JumpCost"))),
                    field("unlock_at",pct(effects.getDouble("UnlockAt"))),
                    field("exhaustion_slowdown",pct(effects.getDouble("Slowdown"))),
                    field("inertia",number(effects.getDouble("InertiaSeconds"))+" s"),
                    field("max_health_factor","×"+number(effects.getDouble("MaxHealthMultiplier"))),
                    field("regen_factor","×"+number(effects.getDouble("Regeneration"))),
                    field("food_factor","×"+number(effects.getDouble("Nutrition"))),
                    effects.getBoolean("Locked")?tr("stamina_locked",Math.round(100*effects.getDouble("UnlockAt"))).getString():text("stamina_ready")),
                    List.of(new Meter(text("stamina"),effects.getDouble("Stamina"),CYAN))));
            var systems=data.getCompound("Organs").getList("Systems",Tag.TAG_COMPOUND);
            for(int i=0;i<systems.size();i++) {
                var row=systems.getCompound(i);
                var crisis=effects.getCompound("Crises").getCompound(row.getString("Id"));
                int accent=crisis.getBoolean("Active")?0xFF786D:row.getDouble("DamagePressure")>0?GOLD:GREEN;
                var lines=new ArrayList<>(List.of(text("organ_trend."+row.getString("Trend")),field("effect_tier",row.getInt("Tier"))));
                if(row.getString("Id").equals("liver")) {
                    lines.add(text("liver_effect"));
                    lines.add(field("trauma_bleed",pct(effects.getDouble("TraumaBleed"))));
                    if(data.getBoolean("PlayerImmunity"))lines.add(field("mining_speed",pct(effects.getDouble("MiningSpeed"))));
                }
                if(row.getString("Id").equals("kidneys")) {
                    lines.add(text("kidneys_effect"));
                    lines.add(field("movement_speed",pct(effects.getDouble("MovementSpeed"))));
                }
                if(row.getBoolean("CanCrisis")) {
                    lines.add(field("crisis",text(crisis.getBoolean("Active")?"crisis_active":"crisis_inactive")));
                    if(crisis.contains("Progress"))lines.add(support(crisis));
                    lines.add(field("crisis_cooldown",duration(crisis.getInt("Cooldown")*50L)));
                }
                cards.add(new Card(text("organ."+row.getString("Id")),accent,lines,
                        List.of(new Meter(text("organ_function"),row.getDouble("Function"),GREEN),
                                new Meter(text("organ_disruption"),row.getDouble("Disruption"),GOLD),
                                new Meter(text("organ_damage"),row.getDouble("Damage"),GOLD),
                                new Meter(text("organ_pressure"),row.getDouble("Pressure"),CYAN),
                                new Meter(text("organ_damage_pressure"),row.getDouble("DamagePressure"),CYAN)),row.getString("Id")));
            }
            return cards;
        }
        if(tab==0) {
            cards.add(new Card(text("host"),CYAN,List.of(data.getString("Name"),data.getUUID("Target").toString(),
                    field("health",number(data.getFloat("Health"))+" / "+number(data.getFloat("MaxHealth"))),
                    field("grace",duration(data.getInt("GraceTicks")*50L)),text("online_hint")),List.of()));
            if(data.getBoolean("PlayerImmunity")) {
                var lines=new ArrayList<String>();lines.add(field("innate",code(data.getIntArray("Innate"))));
                var memory=data.getCompound("Memory");var pairs=memory.getList("Pairs",Tag.TAG_COMPOUND);
                var meters=new ArrayList<Meter>();
                for(int i=0;i<pairs.size();i++){var pair=pairs.getCompound(i);meters.add(new Meter(CbcGcImmuneCodes.pairName(pair.getInt("Pair")),pair.getDouble("Strength"),GREEN));}
                if(pairs.isEmpty())lines.add(text("no_pairs"));
                if(memory.hasUUID("LearningStrain")) {
                    lines.add(field("learning_pair",CbcGcImmuneCodes.pairName(memory.getInt("LearningPair"))));
                    lines.add(field("learning_target",memory.getUUID("LearningStrain")));
                }else lines.add(text("no_learning"));
                lines.add(text("memory_hint"));
                cards.add(new Card(text("immunity"),GREEN,lines,meters));
            }else cards.add(new Card(text("immunity"),MUTED,List.of(text("nonplayer")),List.of()));
        }
        if(selected==null){cards.add(new Card(text("empty"),MUTED,List.of(text("empty_hint")),List.of()));return cards;}
        String phase=Component.translatable("bio.cbc_gc.phase."+state.getString("Phase")).getString();
        if(state.getString("Phase").equals("recovery"))phase=text("recovery");
        int accent=state.getBoolean("Resting")?GOLD:CYAN;
        cards.add(new Card(phase.toUpperCase(Locale.ROOT),accent,List.of(selected.toString(),
                field("phase_remaining",duration(state.getLong("PhaseRemaining"))),
                field("immune_rate","×"+number(state.getDouble("ImmuneRate"))),
                state.getBoolean("Contagious")?text("contagious"):text("not_contagious")),List.of()));
        if(tab==0) {
            cards.add(new Card(text("clocks"),CYAN,List.of(
                    field("online_age",duration(state.getLong("OnlineAgeMillis"))),
                    field("symptom_age",duration(state.getLong("SymptomAgeMillis"))),
                    field("incubation",duration(state.getLong("IncubationMillis"))),
                    field("latency",duration(state.getLong("LatencyMillis"))),
                    field("initial_rest",duration(state.getLong("InitialRest"))),
                    field("cycle",duration(state.getLong("CyclePhase"))),
                    field("check",duration(state.getInt("OnlineTicksUntilCheck")*50L)),
                    state.getBoolean("Resting")?text("paused"):text("check_hint")),List.of()));
            cards.add(new Card(text("response"),GREEN,List.of(
                    field("load_units",state.getInt("MolecularUnits")),
                    field("innate_protection",state.getInt("InnatePercent")+"%"),
                    field("response_value",number(state.getDouble("Response"))),
                    field("resistance",number(state.getDouble("Resistance"))+" → "+number(state.getDouble("EffectiveResistance"))),
                    text("clearance_trend."+state.getString("ClearanceTrend")),
                    field("learning_rate","×"+number(state.getDouble("LearningRate"))),
                    text("response_hint")),List.of(new Meter(text("burden"),state.getDouble("Burden"),GOLD),
                    new Meter(text("clearance"),state.getDouble("Clearance"),GREEN),
                    new Meter(text("protection"),state.getDouble("Protection"),CYAN))));
        }else if(tab==1) {
            var symptoms=state.getList("Symptoms",Tag.TAG_COMPOUND);
            cards.add(new Card(text("symptoms"),accent,List.of(text("symptom_hint")),List.of()));
            for(int i=0;i<symptoms.size();i++) {
                var row=symptoms.getCompound(i);String id=row.getString("Id");
                cards.add(new Card(Component.translatable("module.cbc_gc."+id).getString(),accent,List.of(
                        id,field("levels",row.getInt("Level")+" / "+row.getInt("StoredLevel")+" / "+row.getInt("Maximum")),
                        field("treated_level",row.getInt("TreatedLevel")),
                        field("delay",duration(row.getLong("Delay"))),
                        field("delay_remaining",duration(row.getLong("DelayRemaining"))),
                        field("rise",duration(row.getLong("Rise")))),
                        List.of(new Meter(text("growth"),row.getDouble("Growth"),CYAN),
                                new Meter(text("frequency"),row.getDouble("Frequency"),GREEN))));
            }
        }else {
            cards.add(new Card(text("identity"),CYAN,List.of(
                    field("code",state.getIntArray("Code").length==0?text("unknown"):code(state.getIntArray("Code"))),
                    field("seed",state.getLong("SymptomSeed")),
                    field("world_seed",data.contains("WorldSeed",Tag.TAG_LONG)?Long.toString(data.getLong("WorldSeed")):"—"),
                    field("version",state.getInt("Version")),
                    field("deaths",state.getInt("DeathsWhileInfected")),
                    field("schedule_origin",duration(state.getLong("ScheduleStartedAtAge"))),
                    field("infected_at",UTC.format(Instant.ofEpochMilli(state.getLong("FirstInfectedAt")))),
                    field("observed_at",UTC.format(Instant.ofEpochMilli(state.getLong("LastObservedAt"))))),List.of()));
            var lines=new ArrayList<String>();
            String config=state.getString("Config");String[] parts=config.split(";modules=",2);
            lines.add(parts[0]);
            if(parts.length==2)for(String module:parts[1].split(",")) {
                String[] pair=module.split(":");
                lines.add(Component.translatable("module.cbc_gc."+pair[0]).getString()+" ["+module+"]");
            }
            cards.add(new Card(text("modules"),GOLD,lines,List.of()));
        }
        return cards;
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partial){g.fill(0,0,width,height,0xF0101722);}
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
        previous.active=nextStrain.active=tab<3 && data.getList("Infections",Tag.TAG_COMPOUND).size()>1;
        // Screen.render invokes renderBackground: call it once, BEFORE custom cards/text.
        // Calling it at the end paints the almost-opaque background over the inspector.
        super.render(g,mouseX,mouseY,partial);
        g.drawCenteredString(font,title,width/2,9,TEXT);
        g.drawCenteredString(font,font.plainSubstrByWidth(text(System.currentTimeMillis()-receivedAt>3500?"stale":"live"),panelWidth),width/2,25,
                System.currentTimeMillis()-receivedAt>3500?GOLD:GREEN);
        String selector=tab>=3?data.getString("Name"):selected==null?text("empty"):selected.toString();
        g.drawString(font,font.plainSubstrByWidth(selector,panelWidth-130),left+32,48,TEXT,false);
        g.fill(left,bodyTop-3,left+panelWidth,bodyTop-2,0xFF34445B);
        int tabLeft=left+(tab%columns)*(tabWidth+4),tabY=88+(tab/columns)*24;
        g.fill(tabLeft,tabY,tabLeft+tabWidth,tabY+2,0xFF53D8EA);
        g.enableScissor(left,bodyTop,left+panelWidth,bodyBottom);
        int y=bodyTop-scroll;tests.clear();TestButton hovered=null;
        for(var card:cards()) {
            var wrapped=new ArrayList<net.minecraft.util.FormattedCharSequence>();
            for(String line:card.lines())wrapped.addAll(font.split(Component.literal(line),panelWidth-26));
            var headings=font.split(Component.literal(card.title()),panelWidth-26);
            int headingHeight=Math.max(1,headings.size())*12;
            int h=19+headingHeight+wrapped.size()*12+card.meters().size()*26+(card.organ().isEmpty()?0:26);
            g.fill(left,y,left+panelWidth,y+h,0xFF1C2838);
            g.fill(left,y,left+3,y+h,0xFF000000|card.accent());
            int headingY=y+9;
            for(var heading:headings){g.drawString(font,heading,left+12,headingY,card.accent(),false);headingY+=12;}
            int lineY=y+14+headingHeight;
            for(var line:wrapped){g.drawString(font,line,left+12,lineY,TEXT,false);lineY+=12;}
            for(var meter:card.meters()) {
                var value=pct(meter.value());
                g.drawString(font,font.plainSubstrByWidth(meter.name(),panelWidth-32-font.width(value)),left+12,lineY,MUTED,false);
                g.drawString(font,value,left+panelWidth-12-font.width(value),lineY,MUTED,false);
                g.fill(left+12,lineY+12,left+panelWidth-12,lineY+17,0xFF0D1520);
                g.fill(left+12,lineY+12,left+12+(int)((panelWidth-24)*Math.max(0,Math.min(1,meter.value()))),lineY+17,0xFF000000|meter.color());
                lineY+=26;
            }
            if(!card.organ().isEmpty()) {
                int buttonWidth=(panelWidth-24-16)/5;
                for(int preset=0;preset<5;preset++) {
                    var button=new TestButton(left+12+preset*(buttonWidth+4),lineY,buttonWidth,card.organ(),preset);
                    if(lineY>=bodyTop && lineY+18<=bodyBottom) {
                        tests.add(button);
                        boolean over=button.contains(mouseX,mouseY);
                        g.fill(button.x(),button.y(),button.x()+button.width(),button.y()+18,over?0xFF425772:0xFF2C3D54);
                        g.drawCenteredString(font,tr("test_preset."+preset),button.x()+button.width()/2,button.y()+5,TEXT);
                        if(over)hovered=button;
                    }
                }
            }
            y+=h+7;
        }
        contentHeight=y+scroll-bodyTop;g.disableScissor();
        scroll=Math.min(scroll,Math.max(0,contentHeight-(bodyBottom-bodyTop)));
        int viewport=bodyBottom-bodyTop;
        if(contentHeight>viewport) {
            int thumb=Math.max(12,viewport*viewport/contentHeight);
            int pos=bodyTop+(int)((viewport-thumb)*(scroll/(double)(contentHeight-viewport)));
            g.fill(left+panelWidth-3,pos,left+panelWidth,pos+thumb,0xFF53D8EA);
        }
        g.drawCenteredString(font,font.plainSubstrByWidth(text("footer"),panelWidth),width/2,height-17,MUTED);
        if(hovered!=null) {
            var preset=CbcGcOrganEffectRules.preset(hovered.preset());
            g.renderTooltip(font,tr("organ_preset_tooltip",pct(preset.damage()),pct(preset.function())),mouseX,mouseY);
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(tab==3 && button==0 && y>=bodyTop && y<bodyBottom)for(var test:tests)if(test.contains(x,y)) {
            long now=System.currentTimeMillis();
            if(now-lastTestClick>=250) {
                lastTestClick=now;
                PacketDistributor.sendToServer(new CbcGcOrganDebugAction(data.getInt("TargetId"),test.organ(),test.preset()));
            }
            return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        scroll=Math.max(0,Math.min(Math.max(0,contentHeight-(bodyBottom-bodyTop)),scroll-(int)(vertical*32)));tests.clear();return true;
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers) {
        if(key==264 || key==267){scroll=Math.min(Math.max(0,contentHeight-(bodyBottom-bodyTop)),scroll+(key==267?bodyBottom-bodyTop:24));tests.clear();return true;}
        if(key==265 || key==266){scroll=Math.max(0,scroll-(key==266?bodyBottom-bodyTop:24));tests.clear();return true;}
        return super.keyPressed(key,scan,modifiers);
    }
}
