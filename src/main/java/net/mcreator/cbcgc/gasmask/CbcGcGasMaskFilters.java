package net.mcreator.cbcgc.gasmask;

import com.simibubi.create.content.equipment.armor.BacktankUtil;
import com.simibubi.create.content.equipment.armor.DivingHelmetItem;
import net.mcreator.cbcgc.CbcGcMod;
import net.mcreator.cbcgc.compat.CbcGcCuriosCompat;
import net.mcreator.cbcgc.init.CbcGcModDataComponents;
import net.mcreator.cbcgc.item.CbcGcGasFilterItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.neoforged.fml.ModList;
import net.mcreator.cbcgc.fluid.CbcGcCwaFluids;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Защита противогаза: фильтры, curios и водолазный баллон.
 *
 * <h2>Почему своей проверкой, а не {@code GasMaskItem}</h2>
 * <p>{@code GasMaskItem.isWearingWorkingMask} — это OR по списку предикатов, и убрать из него
 * дефолтный «на голове маска» нельзя. Требование «без фильтра маска не спасает» через него не
 * выражается, поэтому защита считается здесь, а CBC-шный метод остаётся только для их
 * собственных газов.
 *
 * <h2>Где что лежит</h2>
 * <ul>
 *   <li>маска — в curios-слоте {@code head} (CBC сам кладёт туда противогазы); броня-шлем
 *       при этом остаётся на голове;</li>
 *   <li>фильтр — компонентом данных на самой маске, ставится ПКМ фильтром;</li>
 *   <li>прочность фильтра — обычный {@code DAMAGE} на стеке фильтра: 3600 тиков = три
 *       минуты носки.</li>
 * </ul>
 *
 * <h2>Расход прочности</h2>
 * <p>Ресурс тратится пассивно, пока маска с фильтром надета: один тик за тик, в газе и вне
 * газа одинаково. Так таймер идёт по реальным секундам, а несколько веществ в одной ячейке
 * не списывают его по разу каждое. Тики копятся в {@link #PENDING} и пишутся на маску раз в
 * секунду. Писать компонент каждый тик нельзя: curios синхронизирует стек, и двадцать
 * записей в секунду — это двадцать пакетов на игрока. Накопитель живёт в памяти сервера и
 * чистится при выходе игрока; потерять при падении сервера можно не больше секунды ресурса.
 */
public final class CbcGcGasMaskFilters {

    /** Тег CBC: всё, что считается противогазом. */
    public static final TagKey<Item> GAS_MASKS = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("createbigcannons", "gas_masks"));

    /** Сколько тиков живёт фильтр: три минуты непрерывной носки. */
    public static final int FILTER_LIFETIME_TICKS = 20 * 180;

    /** Максимальная прочность фильтра — она же время жизни. */
    public static final int FILTER_MAX_DAMAGE = FILTER_LIFETIME_TICKS;

    /** Через сколько накопленных тиков списывать прочность с фильтра. */
    private static final int PENDING_FLUSH_TICKS = 10;

    /** Сколько тиков ресурса тратится за один тик носки: ровно один. */
    private static final int PASSIVE_TICKS_PER_TICK = 1;

    private static final String CURIOS_MODID = "curios";

    private static final Map<UUID, Integer> PENDING = new HashMap<>();

    /** Когда фильтр в последний раз тратился пассивно — чтобы не списать дважды за тик. */
    private static final Map<UUID, Long> LAST_PASSIVE = new HashMap<>();

    /**
     * Какое вещество в какую группу входит. Вещества без записи закрывает только универсальный
     * фильтр — это безопасный по умолчанию вариант: новое вещество не станет внезапно
     * закрываться дешёвым фильтром, пока его сюда не добавили.
     */
    private static final Map<String, CbcGcFilterGroup> AGENT_GROUPS = Map.ofEntries(
        Map.entry("chlorine", CbcGcFilterGroup.BLOOD),
        Map.entry("phosgene", CbcGcFilterGroup.BLOOD),
        Map.entry("chlorine_cyanide", CbcGcFilterGroup.BLOOD),
        Map.entry("hydrogen_cyanide", CbcGcFilterGroup.BLOOD),

        Map.entry("peracetic_acid", CbcGcFilterGroup.ACID),
        Map.entry("sulfuric_acid", CbcGcFilterGroup.ACID),
        Map.entry("ammonium_acetate", CbcGcFilterGroup.ACID),
        Map.entry("ammonium_nitrate", CbcGcFilterGroup.ACID),

        Map.entry("chloroform", CbcGcFilterGroup.ORGANIC),
        Map.entry("crystal_blue", CbcGcFilterGroup.ORGANIC),
        Map.entry("mustard_gas", CbcGcFilterGroup.ORGANIC),

        Map.entry("carbon_monoxide", CbcGcFilterGroup.SIMPLE),
        Map.entry("methane", CbcGcFilterGroup.SIMPLE),
        Map.entry("oxygen", CbcGcFilterGroup.SIMPLE)
    );

    public static CbcGcFilterGroup groupOf(String agentKey) {
        return AGENT_GROUPS.getOrDefault(agentKey, CbcGcFilterGroup.UNIVERSAL);
    }

    /**
     * Защищена ли сущность от вещества.
     *
     * @param exposureTicks сколько тиков длилось это воздействие: пар проверяется раз в
     *                      {@code CbcGcAgentVapor.SCAN_PERIOD} тиков, облако — каждый тик
     * @return {@code true}, если эффект накладывать не нужно
     */
    public static boolean protects(LivingEntity entity, String agentKey, int exposureTicks) {
        ItemStack mask = findWornMask(entity);
        if (!mask.isEmpty()) {
            CbcGcInstalledFilter installed = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
            if (installed != null && covers(installed.filter(), agentKey)) {
                // Ресурс не тратится здесь: иначе несколько веществ в одной ячейке
                // списывали бы его по разу каждое, и секунда шла бы за три.
                // Расход идёт пассивно по тику в {@link #passiveTick}.
                return true;
            }
        }
        // Порядок дальше: замкнутый контур S.E.V.A., и только потом водолазный шлем.
        // Костюм дышит своим воздухом и закрывает любую группу вещества, а медному
        // шлему по-прежнему нужен баллон — у него фильтрации нет.
        if (CbcGcSevaSuit.protectsVapor(entity)) {
            return true;
        }
        return protectsByDivingGear(entity);
    }

    /** Маска в curios-слоте {@code head} либо в обычном слоте шлема. */
    public static ItemStack findWornMask(LivingEntity entity) {
        if (ModList.get().isLoaded(CURIOS_MODID)) {
            ItemStack curiosMask = CbcGcCuriosCompat.findInHead(entity, stack -> stack.is(GAS_MASKS));
            if (!curiosMask.isEmpty()) {
                return curiosMask;
            }
        }
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        return head.is(GAS_MASKS) ? head : ItemStack.EMPTY;
    }

    /**
     * Записывает изменённую маску обратно в curios.
     *
     * <p>Без этого клиент не увидит ни новый фильтр, ни убывшую прочность: curios
     * синхронизирует слот через {@code setStackInSlot}, а не по факту мутации стека.
     */
    private static void storeMask(LivingEntity entity, ItemStack mask) {
        if (!mask.isEmpty() && ModList.get().isLoaded(CURIOS_MODID)) {
            CbcGcCuriosCompat.storeHead(entity, mask);
        }
    }

    /** Ключ вещества по содержимому облака CBC — {@code null}, если облако не наше. */
    public static String agentOfCloud(PotionContents contents) {
        if (contents == null) {
            return null;
        }
        for (MobEffectInstance instance : contents.customEffects()) {
            String key = CbcGcCwaFluids.agentKeyOfEffect(instance.getEffect());
            if (key != null) {
                return key;
            }
        }
        if (contents.potion().isPresent()) {
            for (MobEffectInstance instance : contents.potion().get().value().getEffects()) {
                String key = CbcGcCwaFluids.agentKeyOfEffect(instance.getEffect());
                if (key != null) {
                    return key;
                }
            }
        }
        return null;
    }

    /**
     * Вставляет фильтр в надетую маску.
     *
     * @return ключ сообщения об ошибке либо {@code null}, если всё получилось
     */
    public static String install(Player player, ItemStack filterStack) {
        ItemStack mask = findWornMask(player);
        if (mask.isEmpty()) {
            return "message.cbc_gc.filter.no_mask";
        }

        CbcGcInstalledFilter previous = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (previous != null && !previous.filter().isEmpty()) {
            ItemStack returned = previous.filter().copy();
            if (!player.getInventory().add(returned)) {
                player.drop(returned, false);
            }
        }

        mask.set(CbcGcModDataComponents.INSTALLED_FILTER.get(),
            new CbcGcInstalledFilter(filterStack.copyWithCount(1)));
        storeMask(player, mask);
        filterStack.shrink(1);
        PENDING.remove(player.getUUID());
        LAST_PASSIVE.remove(player.getUUID());

        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
            SoundSource.PLAYERS, 1.0F, 1.0F);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(
                Component.translatable("message.cbc_gc.filter.installed"), true);
        }
        return null;
    }

    /** Чистит накопитель при выходе игрока, чтобы карта не росла. */
    public static void forget(UUID playerId) {
        PENDING.remove(playerId);
        LAST_PASSIVE.remove(playerId);
    }

    /**
     * Пассивный расход фильтра: пока маска с фильтром надета, ресурс идёт по реальному
     * времени — один тик за тик, независимо от газа и от того, сколько веществ вокруг.
     *
     * <p>Вызывается раз в тик на сервере. Разница игрового времени страхует от двойного
     * вызова в одном тике; длинный пропуск (лаг, сон) ограничен секундой, чтобы фильтр
     * не сгорал пачкой после паузы.
     */
    public static void passiveTick(LivingEntity entity) {
        UUID id = entity.getUUID();
        ItemStack mask = findWornMask(entity);
        if (mask.isEmpty()) {
            PENDING.remove(id);
            LAST_PASSIVE.remove(id);
            return;
        }
        CbcGcInstalledFilter installed = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (installed == null || installed.filter().isEmpty()) {
            PENDING.remove(id);
            LAST_PASSIVE.remove(id);
            return;
        }

        long now = entity.level().getGameTime();
        Long last = LAST_PASSIVE.put(id, now);
        if (last == null) {
            // Первый тик носки: только запоминаем время.
            return;
        }
        long elapsed = now - last;
        if (elapsed <= 0) {
            return;
        }
        int ticks = CbcGcFilterLifetime.passiveTicks(elapsed) * PASSIVE_TICKS_PER_TICK;
        consume(mask, entity, ticks);
    }

    /**
     * Надевает маску: сначала свободный curios-слот {@code head}, иначе слот шлема.
     *
     * <p>Приоритет именно такой, потому что curios-слот оставляет шлем на голове: игрок
     * получает и защиту головы, и противогаз. Если curios нет или оба его слота заняты,
     * маска уходит в обычный слот шлема.
     */
    public static void equipMask(Player player, ItemStack stack) {
        ItemStack one = stack.copyWithCount(1);

        if (ModList.get().isLoaded(CURIOS_MODID) && CbcGcCuriosCompat.putInHead(player, one)) {
            stack.shrink(1);
            playEquip(player);
            return;
        }

        if (player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) {
            player.setItemSlot(EquipmentSlot.HEAD, one);
            stack.shrink(1);
            playEquip(player);
            return;
        }

        player.displayClientMessage(Component.translatable("message.cbc_gc.mask.no_slot"), true);
    }

    /**
     * Снимает фильтр с маски в руке.
     *
     * <p>Прочность сохраняется: снимается та же стопка с тем же {@code DAMAGE}, поэтому
     * фильтр с тридцатью секундами остатка вернётся в инвентарь с тридцатью секундами.
     */
    public static void removeFilter(Player player, ItemStack mask) {
        CbcGcInstalledFilter installed = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (installed == null || installed.filter().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.cbc_gc.filter.none"), true);
            return;
        }

        mask.remove(CbcGcModDataComponents.INSTALLED_FILTER.get());
        ItemStack filter = installed.filter().copy();
        if (!player.getInventory().add(filter)) {
            player.drop(filter, false);
        }
        player.displayClientMessage(Component.translatable("message.cbc_gc.filter.removed"), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP,
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void playEquip(Player player) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
            SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static boolean covers(ItemStack filter, String agentKey) {
        if (filter.isEmpty() || !(filter.getItem() instanceof CbcGcGasFilterItem item)) {
            return false;
        }
        if (filter.getDamageValue() >= filter.getMaxDamage()) {
            return false;
        }
        return item.group() == CbcGcFilterGroup.UNIVERSAL || item.group() == groupOf(agentKey);
    }

    private static void consume(ItemStack mask, LivingEntity entity, int exposureTicks) {
        UUID id = entity.getUUID();
        int pending = PENDING.merge(id, exposureTicks, Integer::sum);
        if (pending < PENDING_FLUSH_TICKS) {
            return;
        }
        // Списываем только целые «пачки», остаток переносим на следующий раз: иначе
        // после лага накопитель обнулялся бы с потерей до девяти тиков и таймер
        // убегал бы вперёд реального времени.
        int spent = pending - pending % PENDING_FLUSH_TICKS;
        PENDING.put(id, pending - spent);

        CbcGcInstalledFilter installed = mask.get(CbcGcModDataComponents.INSTALLED_FILTER.get());
        if (installed == null) {
            return;
        }
        ItemStack filter = installed.filter();
        int max = filter.getMaxDamage();
        if (max <= 0) {
            mask.remove(CbcGcModDataComponents.INSTALLED_FILTER.get());
            storeMask(entity, mask);
            return;
        }

        int damage = filter.getDamageValue() + spent;
        if (damage >= max) {
            mask.remove(CbcGcModDataComponents.INSTALLED_FILTER.get());
            storeMask(entity, mask);
            notifySpent(entity);
            return;
        }

        // Не менять filter на месте: снимок слота в AbstractContainerMenu делит этот
        // вложенный стек с живым, и тогда ItemStack.matches не увидит изменения.
        mask.set(CbcGcModDataComponents.INSTALLED_FILTER.get(), installed.withDamage(damage));
        storeMask(entity, mask);
    }

    private static void notifySpent(LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            player.displayClientMessage(Component.translatable("message.cbc_gc.filter.spent"), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK,
                SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    /**
     * Водолазный шлем и баллон Create: полная изоляция дыхания, но воздух кончается.
     *
     * <p>Расход в пять раз больше обычного: полный баллон на 15 минут под водой здесь даёт
     * 3 минуты в облаке. Это не «имба» и не «читерство»: баллон один и тот же ресурс, и
     * тратится он быстрее именно потому, что фильтрации нет — дышишь запасом.
     *
     * <p>Списание идёт через {@link CbcGcBacktankAir}: раньше здесь стояло
     * {@code consumeAir(расход × тики)} одним куском, и за 10-тиковый скан облака
     * улетало 50 единиц — по сто в секунду, баллон за девять секунд. Аккумулятор
     * копит милли-единицы и отдаёт целые, поэтому 5 в секунду теперь честные.
     */
    private static boolean protectsByDivingGear(LivingEntity entity) {
        if (!DivingHelmetItem.isWornBy(entity)) {
            return false;
        }
        List<ItemStack> tanks = BacktankUtil.getAllWithAir(entity);
        if (tanks.isEmpty()) {
            return false;
        }
        CbcGcBacktankAir.consumePassive(entity, tanks.getFirst(),
            CbcGcBacktankAir.DIVING_MILLI_PER_TICK);
        return true;
    }

    private CbcGcGasMaskFilters() {
    }
}
