package net.mcreator.cbcgc.bio;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;

/** Vaccine: one public pair. Serum: public genome and opaque, single-use world ticket. */
public record CbcGcImmuneDose(int pair,UUID target,UUID ticket) {
    public static final Codec<CbcGcImmuneDose> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.intRange(-1,24).fieldOf("pair").forGetter(CbcGcImmuneDose::pair),
            UUIDUtil.CODEC.fieldOf("target").forGetter(CbcGcImmuneDose::target),
            UUIDUtil.CODEC.fieldOf("ticket").forGetter(CbcGcImmuneDose::ticket)).apply(i,CbcGcImmuneDose::new));
    public static CbcGcImmuneDose get(ItemStack stack){return stack.get(CbcGcModDataComponents.IMMUNE_DOSE);}
    public boolean vaccine(){return pair>=0;}
    public Component label(){
        return vaccine()?Component.translatable("lab.cbc_gc.vaccine_pair",CbcGcImmuneCodes.pairName(pair))
                :Component.translatable("lab.cbc_gc.serum_target",target.toString());
    }
    public void apply(ServerPlayer patient) {
        var data=CbcGcImmuneData.get(patient.serverLevel());
        if(vaccine())data.vaccinate(patient.getUUID(),pair);
        else data.useSerum(patient.getUUID(),target,ticket);
    }
}
