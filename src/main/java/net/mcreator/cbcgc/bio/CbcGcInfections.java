package net.mcreator.cbcgc.bio;

import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.init.CbcGcModItems;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.*;

/** Server-owned bounded infection storage, using the same persistent-data infrastructure as syringe skill. */
@EventBusSubscriber(modid=CbcGcMod.MODID)
public final class CbcGcInfections {
    public static final String KEY = "cbc_gc_infections";
    public static final String DEATH_GRACE="cbc_gc_infection_death_grace";
    private static final String TRANSFERRED="cbc_gc_infection_clone_transferred";
    public static final int MAX_STRAINS = 8;
    public enum Assignment { ADDED, ALREADY_PRESENT, INVALID_SAMPLE, STRAIN_MISMATCH, FULL, WRONG_SIDE, DEAD }

    private static boolean serverThread(LivingEntity entity) {
        return entity.level() instanceof ServerLevel level && level.getServer().isSameThread();
    }

    /** Returns detached immutable records; invalid, duplicate and expired entries never become active. */
    public static List<CbcGcInfection> list(LivingEntity entity, long now) {
        if (!serverThread(entity)) return List.of();
        var tag = entity.getPersistentData().getList(KEY, Tag.TAG_COMPOUND);
        var infections = new LinkedHashMap<UUID, CbcGcInfection>();
        for (int i = 0; i < Math.min(tag.size(), MAX_STRAINS * 2); i++) {
            var entry = CbcGcInfection.load(tag.getCompound(i));
            if (entry.isEmpty()) continue;
            var state = entry.get();
            if (state.snapshot(now).phase() == CbcGcDiseaseCourse.Phase.FINISHED) continue;
            if (infections.size() >= MAX_STRAINS && !infections.containsKey(state.strainId())) continue;
            // A duplicate NBT record may not replace an earlier absolute deadline with a later one.
            infections.merge(state.strainId(), state,
                    (a, b) -> a.firstInfectedAt() <= b.firstInfectedAt() ? a : b);
        }
        return List.copyOf(infections.values());
    }

    private static void write(LivingEntity entity, List<CbcGcInfection> infections) {
        if (infections.isEmpty()) { entity.getPersistentData().remove(KEY); return; }
        var tag = new ListTag();
        for (var infection : infections) tag.add(infection.save());
        entity.getPersistentData().put(KEY, tag);
    }

    /** Debug assignment reads an actual assembled sample but neither consumes it nor grants items. */
    public static Assignment assign(LivingEntity entity, ItemStack sample, long now) {
        if (!serverThread(entity)) return Assignment.WRONG_SIDE;
        if (!entity.isAlive()) return Assignment.DEAD;
        if (sample.isEmpty() || (!sample.is(CbcGcModItems.TEST_TUBE.get()) && !sample.is(CbcGcModItems.PATHOGEN_SAMPLE.get())))
            return Assignment.INVALID_SAMPLE;
        var config = sample.get(CbcGcModDataComponents.PATHOGEN_CONFIG.get());
        var id = sample.get(CbcGcModDataComponents.STRAIN_ID.get());
        if (id == null || id.length() != 36 || now < 0 || now > Long.MAX_VALUE - CbcGcDiseaseCourse.MAX_MILLIS)
            return Assignment.INVALID_SAMPLE;
        UUID strain;
        try { strain = UUID.fromString(id); } catch (IllegalArgumentException ignored) { return Assignment.INVALID_SAMPLE; }
        var blueprint = CbcGcPathogenBlueprint.parse(config);
        if (blueprint.isEmpty()) return Assignment.INVALID_SAMPLE;
        var infections = new ArrayList<>(list(entity, now));
        for (var infection : infections) if (infection.strainId().equals(strain))
            return infection.blueprint().config().equals(blueprint.get().config()) ? Assignment.ALREADY_PRESENT : Assignment.STRAIN_MISMATCH;
        if (infections.size() >= MAX_STRAINS) return Assignment.FULL;
        infections.add(CbcGcInfection.create(strain, blueprint.get(), now));
        write(entity, infections);
        return Assignment.ADDED;
    }

    /** Server-side route copy: creates the same strain UUID/config without a fake item or timer refresh. */
    public static Assignment transmit(LivingEntity recipient,CbcGcInfection source,long now) {
        if(!serverThread(recipient)) return Assignment.WRONG_SIDE;
        if(!recipient.isAlive()) return Assignment.DEAD;
        if(now<0 || now>Long.MAX_VALUE-CbcGcDiseaseCourse.MAX_MILLIS) return Assignment.INVALID_SAMPLE;
        var infections=new ArrayList<>(list(recipient,now));
        for(var present:infections) if(present.strainId().equals(source.strainId()))
            return present.blueprint().config().equals(source.blueprint().config())
                    ? Assignment.ALREADY_PRESENT : Assignment.STRAIN_MISMATCH;
        if(infections.size()>=MAX_STRAINS) return Assignment.FULL;
        infections.add(CbcGcInfection.create(source.strainId(),source.blueprint(),now));
        write(recipient,infections);
        return Assignment.ADDED;
    }

    public static int clear(LivingEntity entity, UUID strain, long now) {
        if (!serverThread(entity)) return 0;
        var infections = new ArrayList<>(list(entity, now));
        int before = infections.size();
        infections.removeIf(infection -> strain == null || infection.strainId().equals(strain));
        write(entity, infections);
        return before - infections.size();
    }

    public static int debugElapse(LivingEntity entity, long millis, long now) {
        if (!serverThread(entity)) return 0;
        if (millis < 0 || millis > CbcGcDiseaseCourse.MAX_MILLIS) throw new IllegalArgumentException("Invalid debug age step");
        var infections = list(entity, now).stream().map(i -> i.debugElapse(millis)).toList();
        write(entity, infections);
        tick(entity, now, 0);
        return infections.size();
    }

    /** Developer tool: finish only the remaining incubation of each strain, never latency or active time. */
    public static int debugFinishIncubation(LivingEntity entity,long now) {
        if(!serverThread(entity) || !entity.isAlive())return 0;
        var updated=new ArrayList<CbcGcInfection>();int changed=0;
        for(var infection:list(entity,now)) {
            if(infection.snapshot(now).phase()==CbcGcDiseaseCourse.Phase.INCUBATION) {
                long remaining=Math.max(0,infection.incubationMillis()-infection.onlineAgeMillis());
                infection=infection.debugElapse(remaining);changed++;
            }
            updated.add(infection);
        }
        write(entity,updated);tick(entity,now,0);return changed;
    }

    /** At most one due check per strain/step. Real elapsed time never creates catch-up attacks. */
    public static void tick(LivingEntity entity, long now, int onlineTicks) {
        if (!serverThread(entity) || !entity.isAlive()) return;
        if (onlineTicks < 0 || onlineTicks > 20) throw new IllegalArgumentException("Invalid server tick step");
        var current=list(entity,now);
        if(entity instanceof net.minecraft.server.level.ServerPlayer player && onlineTicks>0) {
            var cured=CbcGcImmuneData.get(player.serverLevel()).tickImmunity(player.getUUID(),current,onlineTicks*50L);
            if(!cured.isEmpty())current=current.stream().filter(i->!cured.contains(i.strainId())).toList();
            int grace=player.getPersistentData().getInt(DEATH_GRACE);
            if(grace>0)player.getPersistentData().putInt(DEATH_GRACE,Math.max(0,grace-onlineTicks));
        }
        CbcGcOrgans.tick(entity,current,onlineTicks);
        if(current.isEmpty()){entity.getPersistentData().remove(KEY);return;}
        var updated = new ArrayList<CbcGcInfection>();
        var checks = new ArrayList<CbcGcSymptomCheckEvent>();
        for (var infection : current) {
            var step = infection.advance(now,onlineTicks,CbcGcImmuneData.protection(entity,infection.strainId()),
                    CbcGcTreatment.suppressed(entity,infection));
            if(step.snapshot().phase()!=CbcGcDiseaseCourse.Phase.FINISHED)updated.add(step.state());
            if (step.checkDue() && !CbcGcImmuneData.symptomsSuppressed(entity,infection.strainId()))
                checks.add(new CbcGcSymptomCheckEvent(entity, step.state(), step.snapshot()));
        }
        // Commit the next deadline BEFORE notifying handlers, so reentrant calls cannot replay this check.
        write(entity, updated);
        for (var check : checks) {
            if (!entity.isAlive()) break;
            if (list(entity, now).stream().anyMatch(i -> i.strainId().equals(check.infection().strainId())))
                NeoForge.EVENT_BUS.post(check);
        }
    }

    /** One transfer only: source is removed before rollback so repeated clone events cannot count extra deaths. */
    public static void transferOnClone(LivingEntity original, LivingEntity replacement, boolean death, long now) {
        if (original == replacement || !serverThread(original) || !serverThread(replacement)
                || original.getPersistentData().getBoolean(TRANSFERRED)) return;
        original.getPersistentData().putBoolean(TRANSFERRED,true);
        CbcGcOrgans.transfer(original,replacement);
        CbcGcOrganCrises.transfer(original,replacement,death);
        if(death) {
            replacement.getPersistentData().putInt(DEATH_GRACE,CbcGcProgressionRules.DEATH_GRACE_TICKS);
            if(replacement instanceof net.minecraft.server.level.ServerPlayer player)
                CbcGcImmuneData.get(player.serverLevel()).death(player.getUUID());
        } else replacement.getPersistentData().putInt(DEATH_GRACE,Math.max(0,original.getPersistentData().getInt(DEATH_GRACE)));
        var infections = list(original, now);
        original.getPersistentData().remove(KEY);
        var survivors = new ArrayList<CbcGcInfection>();
        for (var infection : infections) {
            if (!death) survivors.add(infection.advance(now, 0).state());
            else survivors.add(infection.recurAfterDeath(now));
        }
        write(replacement, survivors);
    }

    @SubscribeEvent public static void entityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof LivingEntity living && living.tickCount % 20 == 0)
            tick(living, System.currentTimeMillis(), 20);
    }
    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity().level() instanceof ServerLevel level)
            CbcGcImmuneData.get(level).playerCode(event.getEntity().getUUID());
        tick(event.getEntity(), System.currentTimeMillis(), 0);
    }
    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) { tick(event.getEntity(), System.currentTimeMillis(), 0); }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent event) { tick(event.getEntity(), System.currentTimeMillis(), 0); }
    @SubscribeEvent public static void clone(PlayerEvent.Clone event) {
        transferOnClone(event.getOriginal(), event.getEntity(), event.isWasDeath(), System.currentTimeMillis());
    }

    private CbcGcInfections() { }
}
