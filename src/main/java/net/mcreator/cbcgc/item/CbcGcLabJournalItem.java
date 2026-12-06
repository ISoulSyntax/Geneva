package net.mcreator.cbcgc.item;

import net.mcreator.cbcgc.network.CbcGcJournalOpenPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import java.util.UUID;

/** The journal is a shared physical object; ownership is attribution, not access control. */
public final class CbcGcLabJournalItem extends Item {
    public static final int MAX_ENTRIES = 64;
    public CbcGcLabJournalItem() { super(new Properties().stacksTo(1)); }
    @Override public boolean shouldCauseReequipAnimation(ItemStack oldStack,ItemStack newStack,boolean slotChanged) {
        if(slotChanged || !ItemStack.isSameItem(oldStack,newStack))return true;
        var old=data(oldStack);var next=data(newStack);
        return !old.hasUUID("Id") || !next.hasUUID("Id") || !old.getUUID("Id").equals(next.getUUID("Id"));
    }

    public static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound("cbc_gc_journal").copy();
    }

    public static void initialize(ItemStack stack, Player owner) {
        if (data(stack).hasUUID("Id")) return;
        var tag = new CompoundTag();
        tag.putUUID("Id", UUID.randomUUID());
        tag.putUUID("Owner", owner.getUUID());
        tag.putString("OwnerName", owner.getGameProfile().getName());
        tag.put("Entries", new CompoundTag());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.put("cbc_gc_journal", tag));
    }

    /** Validate the currently held journal and the identifier supplied with the opened screen. */
    public static boolean rename(Player player, InteractionHand hand, UUID journalId, String genomeText, String name) {
        var stack = player.getItemInHand(hand);
        if (!stack.is(net.mcreator.cbcgc.init.CbcGcModItems.LAB_JOURNAL) || player.isSpectator() || name.length() > 64) return false;
        UUID genome;
        try {
            genome = UUID.fromString(genomeText);
            if (!genome.toString().equals(genomeText.toLowerCase(java.util.Locale.ROOT))) return false;
        } catch (IllegalArgumentException e) { return false; }
        var tag = data(stack);
        if (!tag.hasUUID("Id") || !tag.getUUID("Id").equals(journalId)) return false;
        var entries = tag.getCompound("Entries").copy();
        String key = genome.toString();
        String value = name.strip();
        if (value.isEmpty()) entries.remove(key);
        else {
            if (!entries.contains(key) && entries.size() >= MAX_ENTRIES) return false;
            if (value.codePoints().anyMatch(Character::isISOControl)) return false;
            entries.putString(key, value);
        }
        tag.put("Entries", entries);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> root.put("cbc_gc_journal", tag));
        player.getInventory().setChanged();
        return true;
    }

    /** Copies only a bounded, printed report into the physical journal; the sheet remains with the player. */
    public static boolean importReport(Player player, InteractionHand hand, UUID journalId, ItemStack sheet) {
        var stack=player.getItemInHand(hand);
        if(!stack.is(net.mcreator.cbcgc.init.CbcGcModItems.LAB_JOURNAL) || player.isSpectator() || !sheet.is(net.minecraft.world.item.Items.PAPER))return false;
        var tag=data(stack);
        if(!tag.hasUUID("Id") || !tag.getUUID("Id").equals(journalId))return false;
        var report=validatedReport(player,sheet);
        if(report==null)return false;
        var reports=tag.getCompound("Reports").copy();String key=report.getUUID("Snapshot").toString();
        if(!reports.contains(key) && reports.size()>=MAX_ENTRIES)return false;
        reports.put(key,report);tag.put("Reports",reports);
        CustomData.update(DataComponents.CUSTOM_DATA,stack,root->root.put("cbc_gc_journal",tag));
        player.getInventory().setChanged();return true;
    }
    /** Reconstruct the authorized result on the server rather than trusting item NBT. */
    public static CompoundTag validatedReport(Player player,ItemStack sheet) {
        if(!sheet.is(net.minecraft.world.item.Items.PAPER))return null;
        var report=net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(sheet);
        if(net.mcreator.cbcgc.diagnostic.CbcGcMolecularAnalysis.isReport(report)) {
            return player.level() instanceof net.minecraft.server.level.ServerLevel level
                    && net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.get(level).validMolecular(report)?report:null;
        }
        if(net.mcreator.cbcgc.diagnostic.CbcGcRapidTests.isReport(report)) {
            return player.level() instanceof net.minecraft.server.level.ServerLevel level
                    && net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.get(level).validRapid(report)?report:null;
        }
        if(net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.isDiagnostic(report)) {
            return player.level() instanceof net.minecraft.server.level.ServerLevel level
                    && net.mcreator.cbcgc.diagnostic.CbcGcDiagnosticReports.get(level).valid(report)?report:null;
        }
        if(!report.hasUUID("Snapshot") || report.getString("Donor").length()>256 || report.getString("Immune").length()>32
                || report.getList("Strains",net.minecraft.nbt.Tag.TAG_COMPOUND).size()>8)return null;
        if(!(player.level() instanceof net.minecraft.server.level.ServerLevel level))return null;
        var storage=net.mcreator.cbcgc.bio.CbcGcImmuneData.get(level);
        var snapshot=storage.snapshot(report.getUUID("Snapshot"));
        if(snapshot.isEmpty())return null;
        var blood=new net.mcreator.cbcgc.bio.CbcGcBloodSample(net.minecraft.resources.ResourceLocation.withDefaultNamespace("player"),
                snapshot.get().donor(),report.getString("Donor"),0,0,java.util.Optional.of(report.getUUID("Snapshot")));
        var expected=net.mcreator.cbcgc.bio.CbcGcMedicalReport.get(net.mcreator.cbcgc.bio.CbcGcMedicalReport.create(blood,storage.analyze(blood).orElseThrow()));
        if(!report.getString("Immune").equals(expected.getString("Immune"))
                || !report.getList("Strains",net.minecraft.nbt.Tag.TAG_COMPOUND).equals(expected.getList("Strains",net.minecraft.nbt.Tag.TAG_COMPOUND))
                || report.getLong("CollectedAtMillis")!=expected.getLong("CollectedAtMillis"))return null;
        return report;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer && !player.isSpectator()) {
            initialize(stack, player);
            var tag=data(stack);
            player.openMenu(new SimpleMenuProvider((id,inv,p)->new net.mcreator.cbcgc.menu.CbcGcLabJournalMenu(id,inv,hand,tag.getUUID("Id"),tag),
                    Component.translatable("screen.cbc_gc.journal.title")),
                     buf->{buf.writeBoolean(hand==InteractionHand.OFF_HAND);
                         var opening=tag.copy();opening.remove("Drawings");
                         var notes=opening.getList("PhysicalSheets",net.minecraft.nbt.Tag.TAG_COMPOUND);
                         for(int i=0;i<notes.size();i++)notes.getCompound(i).remove("Ink");
                         buf.writeNbt(opening);});
            // Drawing canvases may exceed the menu-opening extra-data limit.
            PacketDistributor.sendToPlayer(serverPlayer,new CbcGcJournalOpenPayload(hand==InteractionHand.OFF_HAND,tag));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String owner = data(stack).getString("OwnerName");
        if (!owner.isEmpty()) tooltip.add(Component.translatable("tooltip.cbc_gc.lab_journal.owner", owner).withStyle(ChatFormatting.GRAY));
    }
}
