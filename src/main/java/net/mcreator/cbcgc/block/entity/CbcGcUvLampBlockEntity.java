package net.mcreator.cbcgc.block.entity;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.mcreator.cbcgc.bio.CbcGcUvLight;
import net.mcreator.cbcgc.block.CbcGcUvLampBlock;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Persistent real-time charge and goggles data; visual flicker never changes the charge. */
public final class CbcGcUvLampBlockEntity extends BlockEntity implements IHaveGoggleInformation {
    public static final long CHARGE_MILLIS=30*60*1000L;
    private long expiresAt,clientDeadline;
    public CbcGcUvLampBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.UV_LAMP.get(),pos,state); }
    public long remainingMillis(long now) { return Math.max(0,Math.min(CHARGE_MILLIS,(level!=null && level.isClientSide?clientDeadline:expiresAt)-now)); }
    public boolean active(long now) { return !isRemoved() && remainingMillis(now)>0; }
    public boolean charge(long now) {
        if(!(level instanceof ServerLevel) || now<0 || now>Long.MAX_VALUE-CHARGE_MILLIS || active(now))return false;
        expiresAt=now+CHARGE_MILLIS;refreshCharge(now);setChanged();sync();return true;
    }
    public void refreshCharge(long now) {
        if(!(level instanceof ServerLevel server))return;
        boolean on=active(now);var state=getBlockState();
        if(state.getValue(CbcGcUvLampBlock.LIT)!=on)server.setBlock(worldPosition,state.setValue(CbcGcUvLampBlock.LIT,on),3);
        if(on) {
            CbcGcUvLight.register(this);
            server.scheduleTick(worldPosition,getBlockState().getBlock(),(int)Math.max(1,Math.min(20,(remainingMillis(now)+49)/50)));
        }else {CbcGcUvLight.unregister(this);if(expiresAt!=0){expiresAt=0;setChanged();sync();}}
    }
    @Override public void onLoad() {
        super.onLoad();if(level!=null && level.isClientSide)net.mcreator.cbcgc.client.CbcGcUvLampClient.register(this);
        if(level instanceof ServerLevel server) {
            if(active(System.currentTimeMillis()))CbcGcUvLight.register(this);
            if(expiresAt>0 || getBlockState().getValue(CbcGcUvLampBlock.LIT))server.scheduleTick(worldPosition,getBlockState().getBlock(),1);
        }
    }
    private void unregister() {
        CbcGcUvLight.unregister(this);
        if(level!=null && level.isClientSide)net.mcreator.cbcgc.client.CbcGcUvLampClient.unregister(this);
    }
    @Override public void setRemoved() { unregister();super.setRemoved(); }
    @Override public void onChunkUnloaded() { unregister();super.onChunkUnloaded(); }
    private void sync() { if(level!=null)level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),3); }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) { super.saveAdditional(tag,registries);tag.putLong("UvExpiresAt",expiresAt); }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);expiresAt=Math.max(0,tag.getLong("UvExpiresAt"));
        long serverNow=tag.contains("UvServerNow")?tag.getLong("UvServerNow"):System.currentTimeMillis();
        clientDeadline=System.currentTimeMillis()+Math.max(0,Math.min(CHARGE_MILLIS,expiresAt-serverNow));
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { var tag=saveWithoutMetadata(registries);tag.putLong("UvServerNow",System.currentTimeMillis());return tag; }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    public static String formatRemaining(long millis) { long seconds=(Math.max(0,millis)+999)/1000;return String.format(java.util.Locale.ROOT,"%02d:%02d",seconds/60,seconds%60); }
    private static void gogglesLine(java.util.List<Component> tooltip,Component text,int indent) {
        // forGoggles measures the current client font. Server-side diagnostics have no font/Minecraft.
        if(net.neoforged.fml.loading.FMLEnvironment.dist==net.neoforged.api.distmarker.Dist.CLIENT)
            com.simibubi.create.foundation.utility.CreateLang.builder().add(text).forGoggles(tooltip,indent);
        else tooltip.add(Component.literal(" ".repeat(4+indent)).append(text));
    }
    @Override public boolean addToGoggleTooltip(java.util.List<Component> tooltip,boolean sneaking) {
        long remaining=remainingMillis(System.currentTimeMillis());
        gogglesLine(tooltip,Component.translatable("block.cbc_gc.uv_lamp").withStyle(ChatFormatting.GRAY),0);
        Component status=remaining>0?Component.translatable("goggles.cbc_gc.uv_lamp.remaining",formatRemaining(remaining)).withStyle(ChatFormatting.AQUA)
                :Component.translatable("goggles.cbc_gc.uv_lamp.required",new net.minecraft.world.item.ItemStack(com.simibubi.create.AllItems.ELECTRON_TUBE.get()).getHoverName()).withStyle(ChatFormatting.GOLD);
        gogglesLine(tooltip,status,1);
        return true;
    }
}
