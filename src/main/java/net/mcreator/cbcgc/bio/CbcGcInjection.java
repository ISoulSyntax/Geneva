package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.diagnostic.CbcGcExaminations;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.network.CbcGcSymptomActivePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** One sealed ampoule per injection. These are immediate effects, independent of tablet timers. */
public enum CbcGcInjection implements StringRepresentable {
    TRANEXAMIC(CbcGcTreatment.Aid.TRANEXAMIC,0xe56464),
    ONDANSETRON(CbcGcTreatment.Aid.ONDANSETRON,0xaf77dd),
    PARACETAMOL(CbcGcTreatment.Aid.PARACETAMOL,0xf0b741);

    public static final com.mojang.serialization.Codec<CbcGcInjection> CODEC=StringRepresentable.fromEnum(CbcGcInjection::values);
    public final String id;
    public final int color;
    private final CbcGcTreatment.Aid drug;
    CbcGcInjection(CbcGcTreatment.Aid medicine,int color) {
        this.drug=medicine;
        this.id=medicine.id;
        this.color=color;
    }
    @Override public String getSerializedName() { return id; }
    public static CbcGcInjection get(ItemStack syringe) {
        return syringe.get(CbcGcModDataComponents.INJECTION.get());
    }
    public static boolean loaded(ItemStack stack){return get(stack)!=null || CbcGcImmuneDose.get(stack)!=null;}
    public void apply(ServerPlayer patient) {
        CbcGcMedicationLoad.take(patient,drug);
        switch(this) {
            case TRANEXAMIC -> CbcGcThinSkin.shorten(patient);
            case ONDANSETRON -> {
                patient.removeEffect(MobEffects.CONFUSION);
                CbcGcAnimatedSymptoms.stopVomiting(patient);
            }
            case PARACETAMOL -> {
                CbcGcExaminations.reduceCurrentFever(patient);
                PacketDistributor.sendToPlayer(patient,new CbcGcSymptomActivePayload("headache",0,0));
            }
        }
    }
}
