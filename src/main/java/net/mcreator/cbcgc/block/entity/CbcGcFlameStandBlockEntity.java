package net.mcreator.cbcgc.block.entity;

import com.mojang.authlib.GameProfile;
import net.mcreator.cbcgc.block.CbcGcFlameStandBlock;
import net.mcreator.cbcgc.create.CbcGcBlockEntities;
import net.mcreator.cbcgc.init.*;
import net.mcreator.cbcgc.item.CbcGcFlamethrowerItem;
import net.mcreator.cbcgc.network.CbcGcFlameStandPayload;
import net.mcreator.cbcgc.weapon.CbcGcFlamethrower;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.UUID;

/** An inventory-mounted weapon, not a creative dispenser. One server tick is one firing tick. */
public final class CbcGcFlameStandBlockEntity extends BlockEntity {
    private ItemStack weapon=ItemStack.EMPTY;
    private UUID owner;
    private String ownerName="[Flamethrower]";
    private FakePlayer actor;
    private int warmup,cooldown;
    private boolean firing;
    public CbcGcFlameStandBlockEntity(BlockPos pos,BlockState state) { super(CbcGcBlockEntities.FLAME_STAND.get(),pos,state); }
    public ItemStack weapon() { return weapon; }
    public int cooldown() { return cooldown; }
    public boolean firing() { return firing; }
    // The block and its redstone neighbours live in the plot. A visual path and its
    // audience always live in world space, including when the plot turns or moves.
    private Vec3 localRoot() { return Vec3.atBottomCenterOf(worldPosition).add(0,1.15,0); }
    private Vec3 localTip() {
        return localRoot().relative(getBlockState().getValue(CbcGcFlameStandBlock.FACING),.95);
    }
    public Vec3 root() { return net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,localRoot()); }
    public Vec3 muzzle() { return net.mcreator.cbcgc.bio.CbcGcBioSpace.world(level,localTip()); }
    public Vec3 direction() { return muzzle().subtract(root()).normalize(); }
    public boolean install(Player player,ItemStack held) {
        if(!weapon.isEmpty() || !held.is(CbcGcModItems.FLAMETHROWER.get())) return false;
        weapon=held.split(1); owner=player.getUUID(); ownerName=player.getGameProfile().getName(); actor=null;
        warmup=0; sync(); return true;
    }
    public ItemStack removeWeapon() {
        stop(); var result=weapon; weapon=ItemStack.EMPTY; actor=null; warmup=0; cooldown=0; sync(); return result;
    }
    public ItemInteractionResult interact(Player player,InteractionHand hand) {
        ItemStack held=player.getItemInHand(hand);
        boolean handled=held.isEmpty() || held.is(CbcGcModItems.FLAMETHROWER.get()) || held.is(CbcGcModItems.NAPALM_BUCKET.get());
        if(!handled) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(level==null || level.isClientSide) return ItemInteractionResult.SUCCESS;
        if(held.is(CbcGcModItems.FLAMETHROWER.get())) install(player,held);
        else if(held.isEmpty() && player.isShiftKeyDown() && !weapon.isEmpty()) player.setItemInHand(hand,removeWeapon());
        else if(held.is(CbcGcModItems.NAPALM_BUCKET.get()) && !weapon.isEmpty()
                && CbcGcFlamethrowerItem.CAPACITY-CbcGcFlamethrowerItem.fuel(weapon)>=1000) {
            CbcGcFlamethrowerItem.handler(weapon).fill(new FluidStack(CbcGcModFluids.NAPALM.get(),1000),FluidAction.EXECUTE);
            player.setItemInHand(hand,ItemUtils.createFilledResult(held,player,new ItemStack(Items.BUCKET)));
            sound(CbcGcModSounds.FT_RELOAD.get()); sync();
        } else player.displayClientMessage(Component.translatable("message.cbc_gc.flame_stand.status",
                weapon.isEmpty() ? 0 : CbcGcFlamethrowerItem.fuel(weapon),weapon.isEmpty() ? 0 : CbcGcFlamethrowerItem.heat(weapon)),true);
        return ItemInteractionResult.SUCCESS;
    }
    private FakePlayer actor(ServerLevel world) {
        if(actor==null) {
            actor=new net.mcreator.cbcgc.weapon.CbcGcFlameStandActor(world,new GameProfile(owner,ownerName));
            actor.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        }
        Vec3 at=muzzle(); actor.setPos(at.x,at.y-actor.getEyeHeight(),at.z);
        actor.setYRot(getBlockState().getValue(CbcGcFlameStandBlock.FACING).toYRot()); actor.setXRot(0);
        actor.tickCount=(int)world.getGameTime(); actor.setItemInHand(InteractionHand.MAIN_HAND,weapon);
        return actor;
    }
    public void tick() {
        if(!(level instanceof ServerLevel world)) return;
        if(cooldown>0) cooldown--;
        if(weapon.isEmpty()) { stop(); return; }
        int heat=CbcGcFlamethrowerItem.heat(weapon);
        if(heat>=CbcGcFlamethrowerItem.MAX_HEAT && cooldown==0) { cooldown=60; sound(CbcGcModSounds.FT_OVERHEAT.get()); }
        boolean powered=world.hasNeighborSignal(worldPosition);
        boolean blocked=!world.getFluidState(BlockPos.containing(localRoot())).isEmpty()
                || !world.getFluidState(BlockPos.containing(localTip())).isEmpty();
        if(owner==null || !powered || cooldown>0 || CbcGcFlamethrowerItem.fuel(weapon)<CbcGcFlamethrowerItem.COST_PER_TICK
                || blocked || warmup==0 && heat>120) { idle(heat); return; }
        var actor=actor(world);
        if(world.clip(new ClipContext(root(),muzzle(),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,actor)).getType()!=HitResult.Type.MISS) { idle(heat); return; }
        if(++warmup==1) sound(CbcGcModSounds.FT_VALVE.get());
        if(warmup<CbcGcFlamethrowerItem.WARMUP) return;
        if(warmup==CbcGcFlamethrowerItem.WARMUP) sound(CbcGcModSounds.FT_IGNITE.get());
        float pressure=Math.min(1,(warmup-CbcGcFlamethrowerItem.WARMUP+1)/12F);
        Vec3 start=muzzle(),end=start.add(direction().scale(2+(CbcGcFlamethrower.RANGE-2)*pressure));
        var hit=world.clip(new ClipContext(start,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,actor));
        Vec3 contact=net.mcreator.cbcgc.weapon.CbcGcFlameServerFlow.worldHit(actor,hit);
        if(!(start.distanceToSqr(contact)<=CbcGcFlamethrower.RANGE*CbcGcFlamethrower.RANGE+.1)) { idle(heat); return; }
        CbcGcFlamethrowerItem.handler(weapon).drain(CbcGcFlamethrowerItem.COST_PER_TICK,FluidAction.EXECUTE);
        weapon.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,Math.min(CbcGcFlamethrowerItem.MAX_HEAT,heat+1));
        CbcGcFlamethrower.firePath(actor,weapon,pressure,CbcGcFlamethrower.straightPath(start,contact,hit));
        if(!firing || world.getGameTime()%2==0) packet(start,contact,pressure,true);
        firing=true; setChanged();
        if(world.getGameTime()%10==0) sync();
    }
    private void idle(int heat) {
        stop(); warmup=0;
        if(heat>0) { weapon.set(CbcGcModDataComponents.FLAMETHROWER_HEAT,Math.max(0,heat-2)); setChanged(); }
        if(level!=null && level.getGameTime()%10==0) sync();
    }
    private void stop() {
        if(firing) { packet(muzzle(),muzzle(),0,false); sound(CbcGcModSounds.FT_STOP.get()); }
        firing=false; warmup=0;
    }
    private void sound(SoundEvent sound) { if(level!=null && !level.isClientSide) level.playSound(null,worldPosition,sound,SoundSource.BLOCKS,.8F,1); }
    private void packet(Vec3 start,Vec3 end,float pressure,boolean active) {
        if(level instanceof ServerLevel world) PacketDistributor.sendToPlayersNear(world,null,start.x,start.y,start.z,40,
                new CbcGcFlameStandPayload(worldPosition,start,end,pressure,active));
    }
    private void sync() {
        setChanged(); if(level!=null && !level.isClientSide) level.sendBlockUpdated(worldPosition,getBlockState(),getBlockState(),2);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider provider) {
        super.saveAdditional(tag,provider);
        if(!weapon.isEmpty()) tag.put("Weapon",weapon.save(provider));
        if(owner!=null) { tag.putUUID("Owner",owner); tag.putString("OwnerName",ownerName); }
        tag.putInt("Cooldown",cooldown);
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider provider) {
        super.loadAdditional(tag,provider);
        weapon=tag.contains("Weapon") ? ItemStack.parseOptional(provider,tag.getCompound("Weapon")) : ItemStack.EMPTY;
        if(!weapon.isEmpty() && !weapon.is(CbcGcModItems.FLAMETHROWER.get())) weapon=ItemStack.EMPTY;
        weapon.setCount(Math.min(1,weapon.getCount()));
        owner=tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName=tag.getString("OwnerName"); if(ownerName.isBlank()) ownerName="[Flamethrower]";
        cooldown=Math.max(0,Math.min(60,tag.getInt("Cooldown"))); actor=null; warmup=0; firing=false;
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider provider) { return saveWithoutMetadata(provider); }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
