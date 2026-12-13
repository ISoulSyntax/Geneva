package net.mcreator.cbcgc.menu;

import net.mcreator.cbcgc.block.entity.CbcGcBioWorkbenchBlockEntity;
import net.mcreator.cbcgc.init.CbcGcModMenus;
import net.mcreator.cbcgc.item.CbcGcChassisItem;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * Меню биоверстака: корпус, результат, пустая пробирка, наборы и инвентарь.
 *
 * <p>Physical module transfers use a separate button range; legacy level-changing requests are rejected.
 */
public class CbcGcBioWorkbenchMenu extends AbstractContainerMenu {

    public static final int BUTTON_CREATE = 0;
    public static final int BUTTON_CLEAR = 1;
    public static final int BUTTON_MODULE_BASE = 100;
    public static final int BUTTON_TYPE_BASE = 200;
    public static final int BUTTON_TRANSFER_BASE = 300;
    public static final int BUTTON_UPGRADE_BASE = 400;
    public static final int BUTTON_CARRIED_MODULE_BASE = 500;

    private static final int CHASSIS_X = 40;
    private static final int CHASSIS_Y = 140;
    private static final int CHASSIS_STEP = 38;

    private final Container container;
    private final ContainerData data;
    private final Player viewer;
    private long sentWorkspaceRevision=-1;
    private int workspaceSequence;
    private net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload clientWorkspace;
    @Nullable
    private final CbcGcBioWorkbenchBlockEntity blockEntity;

    public CbcGcBioWorkbenchMenu(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        this(containerId, inventory, resolve(inventory.player, buf.readBlockPos()));
    }

    public CbcGcBioWorkbenchMenu(int containerId, Inventory inventory,
                                 @Nullable CbcGcBioWorkbenchBlockEntity blockEntity) {
        super(CbcGcModMenus.BIO_WORKBENCH.get(), containerId);
        this.viewer=inventory.player;
        this.blockEntity = blockEntity;
        // Slot packets must not be rejected by the client BE's active-operation locks.
        boolean serverContainer = blockEntity != null && !inventory.player.level().isClientSide;
        this.container = serverContainer ? blockEntity : new SimpleContainer(CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE);
        this.data = serverContainer
                ? blockEntity.getData()
                : new net.minecraft.world.inventory.SimpleContainerData(
                        CbcGcBioWorkbenchBlockEntity.DATA_SIZE);

        for (int i = 0; i < 4; i++) {
            final int slotIndex = i;
            addSlot(new Slot(container, i, CHASSIS_X, CHASSIS_Y + CHASSIS_STEP * i) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    if (working()) return false;
                    if (!(stack.getItem() instanceof CbcGcChassisItem chassis)) {
                        return false;
                    }
                    return chassis.getSlotType().ordinal() == slotIndex;
                }

                @Override
                public boolean mayPickup(Player player) { return !working(); }

                @Override
                public int getMaxStackSize() { return 1; }

                @Override
                public boolean isActive() {
                    // Строение есть только у реализованного типа (сейчас — вирус).
                    return isVirus();
                }
            });
        }

        addSlot(new Slot(container, CbcGcBioWorkbenchBlockEntity.OUTPUT_SLOT, 660, 452) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }

            @Override
            public boolean mayPickup(Player player) { return !working(); }

            @Override
            public boolean isActive() {
                return isVirus();
            }
        });

        for(int i=0;i<CbcGcBioWorkbenchBlockEntity.REAGENT_COUNT;i++) {
            int arm=i;
            addSlot(new Slot(container,CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+i,330+i*42,452) {
                @Override public boolean mayPlace(ItemStack stack) {
                    return !working() && reagents().get(arm).accepts(stack);
                }
                @Override public boolean mayPickup(Player player) {return !working();}
                @Override public int getMaxStackSize() {return 1;}
            });
        }
        for(var supply:WorkbenchSupply.values()) {
            addSlot(new Slot(container,supply.slot,456+supply.ordinal()*62,452) {
                @Override public boolean mayPlace(ItemStack stack) {return !working() && supply.accepts(stack);}
                @Override public boolean mayPickup(Player player) {return !working();}
                @Override public int getMaxStackSize() {return supply==WorkbenchSupply.TUBE?1:64;}
            });
        }
        for (int i = CbcGcBioWorkbenchBlockEntity.MODULE_FIRST; i < CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE; i++) {
            // Synced item storage; the card buttons transfer items, never manufacture/change levels.
            addSlot(new Slot(container,i,-10000,-10000) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
                @Override public boolean isActive() { return false; }
            });
        }

        int inventoryX = 48;
        int inventoryY = 424;
        int inventoryStep = 22;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9,
                        inventoryX + col * inventoryStep, inventoryY + row * inventoryStep));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col,
                    inventoryX + col * inventoryStep, inventoryY + 3 * inventoryStep + 6));
        }

        addDataSlots(data);
    }

    private static CbcGcBioWorkbenchBlockEntity resolve(Player player, BlockPos pos) {
        BlockEntity blockEntity = player.level().getBlockEntity(pos);
        return blockEntity instanceof CbcGcBioWorkbenchBlockEntity workbench ? workbench : null;
    }

    @Nullable
    public CbcGcBioWorkbenchBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public int data(int index) {
        return index >= 0 && index < data.getCount() ? data.get(index) : 0;
    }

    public int required(WorkbenchSupply supply) {return supply.required(data);}
    public java.util.List<WorkbenchReagent> reagents() {
        return WorkbenchReagent.forType(net.mcreator.cbcgc.bio.CbcGcPathogenType.byIndex(data(CbcGcBioWorkbenchBlockEntity.DATA_TYPE)));
    }
    public boolean armReady(int arm) {
        return reagents().get(arm).accepts(getSlot(CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST+arm).getItem());
    }
    public boolean supplied(WorkbenchSupply supply) {return supply.satisfied(getSlot(supply.slot).getItem(),data);}
    public boolean working() {
        return data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL) > 0
                && data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS) < data(CbcGcBioWorkbenchBlockEntity.DATA_PROGRESS_TOTAL);
    }

    /** Реализованный тип патогена — сейчас только вирус. */
    public boolean isVirus() {
        return data.get(CbcGcBioWorkbenchBlockEntity.DATA_TYPE)
                == net.mcreator.cbcgc.bio.CbcGcPathogenType.VIRUS.index();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (blockEntity == null || player.level().isClientSide || !stillValid(player) || working()
                || player.containerMenu != this) {
            return false;
        }
        if (id == BUTTON_CREATE) {
            // Legacy button requests contain no graph; never trust a client-side enabled button.
            return createConnected(player,new int[0]);
        }
        if (id == BUTTON_CLEAR) {
            if(blockEntity.workspace().busy())return false;
            blockEntity.clearModules(player);
            return true;
        }
        if (id >= BUTTON_CARRIED_MODULE_BASE && id < BUTTON_CARRIED_MODULE_BASE
                + net.mcreator.cbcgc.bio.CbcGcPathogenModules.MVP.size()) {
            return blockEntity.installCarriedModule(player,id-BUTTON_CARRIED_MODULE_BASE);
        }
        // Keep the paid physical-item action for the legacy card UI.
        if (id >= BUTTON_UPGRADE_BASE && id < BUTTON_UPGRADE_BASE + net.mcreator.cbcgc.bio.CbcGcPathogenModules.MVP.size()) {
            if(blockEntity.workspace().owner(id-BUTTON_UPGRADE_BASE)!=null || player.isSpectator())return false;
            if (player instanceof ServerPlayer serverPlayer) blockEntity.startUpgrade(serverPlayer,id-BUTTON_UPGRADE_BASE);
            return blockEntity.isCrafting();
        }
        if (id >= BUTTON_TYPE_BASE && id < BUTTON_TYPE_BASE + net.mcreator.cbcgc.bio.CbcGcPathogenType.values().length) {
            blockEntity.setPathogenType(id - BUTTON_TYPE_BASE);
            return true;
        }
        if (id >= BUTTON_TRANSFER_BASE && id < BUTTON_TRANSFER_BASE + net.mcreator.cbcgc.bio.CbcGcPathogenModules.MVP.size()*2) {
            int packed = id - BUTTON_TRANSFER_BASE;
            int index = packed / 2;
            if(blockEntity.workspace().owner(index)!=null)return false;
            return packed % 2 == 0 ? blockEntity.extractModule(player,index) : blockEntity.installModule(player,index);
        }
        return false;
    }
    public boolean createConnected(Player player,int[] edges) {
        if(blockEntity==null || player.level().isClientSide || !stillValid(player) || working()
                || player.containerMenu!=this || player.isSpectator() || !isVirus())return false;
        boolean[] present=new boolean[ModuleConnectionRules.COUNT];
        for(int i=0;i<present.length;i++)present[i]=getSlot(CbcGcBioWorkbenchBlockEntity.MODULE_FIRST+i).hasItem();
        var result=ModuleConnectionRules.validate(present,edges);
        if(result!=ModuleConnectionRules.Result.READY) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "screen.cbc_gc.bio_workbench.network."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
            return false;
        }
        if(player instanceof ServerPlayer server)blockEntity.startCreate(server);
        return true;
    }
    /** Live network requests always use the server's graph, not the supplied legacy snapshot. */
    public boolean createShared(Player player) {
        if(blockEntity==null)return false;
        blockEntity.tickWorkspace();
        if(blockEntity.workspace().busy())return false;
        return createConnected(player,blockEntity.workspace().graph.activeEdges());
    }
    public void workspaceAction(Player player,net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload p) {
        if(blockEntity==null || player.level().isClientSide || !stillValid(player) || player.containerMenu!=this
                || player.isSpectator())return;
        if(p.sequence()<=workspaceSequence)return;
        workspaceSequence=p.sequence();
        var state=blockEntity.workspace();
        if(p.action()==net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.END) {
            state.release(player.getUUID());sentWorkspaceRevision=-1;broadcastChanges();return;
        }
        if(working() || !isVirus())return;
        blockEntity.tickWorkspace();
        long tick=player.level().getGameTime();
        switch(p.action()) {
            case net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.PLACE -> {
                if(p.module()<0 || p.module()>=ModuleConnectionRules.COUNT || !Double.isFinite(p.x()) || !Double.isFinite(p.y()))return;
                if(blockEntity.installCarriedModule(player,p.module())) {
                    blockEntity.tickWorkspace();
                    if(state.begin(player.getUUID(),p.module(),tick)) {
                        state.move(player.getUUID(),p.module(),p.x(),p.y(),tick);
                        state.release(player.getUUID());
                    }
                }
            }
            case net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.BEGIN -> state.begin(player.getUUID(),p.module(),tick);
            case net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.MOVE -> state.move(player.getUUID(),p.module(),p.x(),p.y(),tick);
            case net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.DISCONNECT -> state.disconnect(player.getUUID(),p.module(),p.slot());
            case net.mcreator.cbcgc.network.CbcGcWorkspaceActionPayload.CONNECT -> {
                var result=state.connect(player.getUUID(),p.module(),p.slot(),p.target(),p.targetSlot());
                if(result!=WorkspaceConnectionGraph.EditResult.CONNECTED && result!=WorkspaceConnectionGraph.EditResult.ALREADY_CONNECTED)
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                            "screen.cbc_gc.bio_workbench.network.edit."+result.name().toLowerCase(java.util.Locale.ROOT)),true);
            }
            default -> {return;}
        }
        blockEntity.setChanged();
        // Send even after rejection so optimistic input cannot leave a client with stale authority.
        sentWorkspaceRevision=-1;
        broadcastChanges();
    }
    @Override public void broadcastChanges() {
        super.broadcastChanges();
        if(blockEntity==null || !(viewer instanceof ServerPlayer player))return;
        blockEntity.tickWorkspace();
        var state=blockEntity.workspace();
        if(sentWorkspaceRevision==state.revision())return;
        int[] locks=new int[ModuleConnectionRules.COUNT];
        for(int i=0;i<locks.length;i++)locks[i]=state.owner(i)==null?0:player.getUUID().equals(state.owner(i))?1:2;
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload(containerId,state.revision(),workspaceSequence,
                        state.positions(),locks,state.graph.saveState()));
        sentWorkspaceRevision=state.revision();
    }
    public void acceptWorkspace(net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload p) {
        if(p.containerId()==containerId && (clientWorkspace==null || p.revision()>=clientWorkspace.revision()))clientWorkspace=p;
    }
    public net.mcreator.cbcgc.network.CbcGcWorkspaceSnapshotPayload clientWorkspace(){return clientWorkspace;}
    @Override public void removed(Player player) {
        if(blockEntity!=null && !player.level().isClientSide)blockEntity.workspace().release(player.getUUID());
        super.removed(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (working() || index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        ItemStack result = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (!slot.mayPickup(player)) return ItemStack.EMPTY;
            if (index < CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE) {
                if (!moveItemStackTo(stack, CbcGcBioWorkbenchBlockEntity.CONTAINER_SIZE, slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else {
                if (stack.is(net.mcreator.cbcgc.init.CbcGcModItems.TEST_TUBE.get())) {
                    int receiver=CbcGcBioWorkbenchBlockEntity.PATHOGEN_TUBE_SLOT;
                    // Reserve the first empty tube for the result. Filled tubes only fit the arms.
                    if(!moveItemStackTo(stack,receiver,receiver+1,false)
                            && !moveItemStackTo(stack,CbcGcBioWorkbenchBlockEntity.REAGENT_FIRST,receiver,false))
                        return ItemStack.EMPTY;
                } else if (stack.getItem() instanceof net.mcreator.cbcgc.item.CbcGcBioKitItem) {
                    if (!moveItemStackTo(stack,CbcGcBioWorkbenchBlockEntity.AMINO_SLOT,
                            CbcGcBioWorkbenchBlockEntity.NUCLEOTIDE_SLOT+1,false)) return ItemStack.EMPTY;
                } else if (!isVirus() || !(stack.getItem() instanceof CbcGcChassisItem)) {
                    return ItemStack.EMPTY;
                } else if (!moveItemStackTo(stack, 0, 4, false)) {
                    return ItemStack.EMPTY;
                }
            }
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }
        return result;
    }

    @Override
    public boolean stillValid(Player player) {
        return blockEntity == null || blockEntity.stillValid(player);
    }

    @Override
    public MenuType<?> getType() {
        return CbcGcModMenus.BIO_WORKBENCH.get();
    }
}
