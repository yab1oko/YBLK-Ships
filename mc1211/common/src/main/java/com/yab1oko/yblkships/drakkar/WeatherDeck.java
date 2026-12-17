package com.yab1oko.yblkships.drakkar;

import java.util.List;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class WeatherDeck {
    private final WoodenShip owner;
    private final List<EntityDataAccessor<ItemStack>> keys;
    private final CabinEntrance[] targets;
    private final SimpleContainer[] bins;

    public WoodenShip ship() {
        return this.owner;
    }

    public WeatherDeck(WoodenShip owner, List<EntityDataAccessor<ItemStack>> keys) {
        this.owner = owner;
        this.keys = keys;
        this.targets = new CabinEntrance[this.size()];
        this.bins = new SimpleContainer[this.size()];

        for (int i = 0; i < this.size(); i++) {
            this.bins[i] = owner.container(i);
        }
    }

    public boolean passengerPlace(int slot) {
        return slot < 4 && (this.owner instanceof Coaster || this.owner instanceof Brig brig && !brig.raider() && this.fitting(slot).isEmpty());
    }

    void unloadFormerStation(int slot) {
        if (this.passengerPlace(slot) && (!this.fitting(slot).isEmpty() || !this.bins[slot].isEmpty())) {
            this.drop(slot);
        }
    }

    void repairPlanks(DamageControl.Stock stock) {
        // Slots 0–3 are deck posts. Slots 19 and above are cabin furniture.
        for(int i=4;i<Math.min(19,bins.length);i++)stock.scan(bins[i],fitting(i));
    }

    boolean takeRound(net.minecraft.world.item.Item round) {
        for (SimpleContainer bin:bins) for(int i=0;i<bin.getContainerSize();i++) {
            if(bin.getItem(i).is(round))return !bin.removeItem(i,1).isEmpty();
        }
        return false;
    }

    public int size() {
        return this.keys.size();
    }

    public Vec3 point(int slot) {
        if (slot >= 20) return new Vec3(1.44, 1.755, -8.56 + (slot - 20) * .96);
        if (slot == 19) {
            return ((Brig)this.owner).raider() ? new Vec3(1.05, 1.75, -8.25) : Brig.BERTH;
        } else if (slot >= 4 && this.owner instanceof Coaster) {
            int cell = slot - 4;
            return new Vec3(cell % 2 - 0.5, 0.92499995F, cell / 2 - 1);
        } else if (slot >= 4) {
            int cell = switch (slot) {
                case 4 -> 4;
                case 5 -> 7;
                default -> {
                    int next = slot - 6;
                    if (next >= 4) {
                        next++;
                    }

                    if (next >= 7) {
                        next++;
                    }

                    yield next;
                }
            };
            return new Vec3(cell % 3 - 1, 0.25, cell / 3 - 1.75);
        } else {
            boolean brig = this.owner instanceof Brig;
            double x = (slot % 2 == 0 ? -1 : 1) * (brig ? 2.12 : 1.02);
            double z = slot < 2 ? (brig ? -2.15 : -0.9) : (brig ? 2.45 : 1.55);
            return new Vec3(x, brig ? ((Brig)this.owner).deckHeight(z) : ((Coaster)this.owner).floorHeight(z), z);
        }
    }

    public ItemStack fitting(int i) {
        return (ItemStack)this.owner.getEntityData().get(this.keys.get(i));
    }

    void restoreCoasterHold(CompoundTag saved) {
        loadContainer(owner.registryAccess(),this.bins[4], saved);
        if (!this.bins[4].isEmpty()) {
            this.owner.getEntityData().set(this.keys.get(4), new ItemStack(Items.CHEST));
        }
    }

    void inheritCargo(SimpleContainer legacy) {
        if (!legacy.isEmpty()) {
            this.bins[4].clearContent();

            for (int i = 0; i < legacy.getContainerSize(); i++) {
                this.bins[4].setItem(i, legacy.removeItemNoUpdate(i));
            }
        }
    }

    public void stockRaid(ServerLevel sea) {
        for (int slot : new int[]{0, 1, 4, 5, 6, 19}) {
            boolean barrel = slot <= 1 || slot == 6;
            this.owner.getEntityData().set(this.keys.get(slot), new ItemStack(barrel ? Items.BARREL : Items.CHEST));
            String table = slot < 2
                ? "yblk_ships:chests/brig_powder"
                : (slot == 19 ? "yblk_ships:chests/brig_officer" : (slot == 5 ? "minecraft:chests/woodland_mansion" : "minecraft:chests/pillager_outpost"));
            LootParams params = new Builder(sea).withParameter(LootContextParams.ORIGIN, this.owner.position()).create(LootContextParamSets.CHEST);
            sea.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, ResourceLocation.parse(table))).fill(this.bins[slot], params, sea.random.nextLong());
            if (this.bins[slot].isEmpty()) {
                this.bins[slot].setItem(0, new ItemStack(Items.BREAD, 2));
            }
        }
    }

    public void tick(ServerLevel sea) {
        for (int i = 0; i < this.size(); i++) {
            if (!this.passengerPlace(i)) {
                if (!(this.owner instanceof Brig b && b.raider() && this.fitting(i).isEmpty())) {
                    CabinEntrance t = this.targets[i];
                    if (t != null && !t.isRemoved()) {
                        t.followDeck(this.owner, this, i);
                    } else if (((EntityType)BuiltInRegistries.ENTITY_TYPE.get(CabinEntrance.ID)).create(sea) instanceof CabinEntrance created) {
                        created.followDeck(this.owner, this, i);
                        if (sea.addFreshEntity(created)) {
                            this.targets[i] = created;
                        }
                    }
                }
            } else if (this.targets[i] != null) {
                this.targets[i].discard();
                this.targets[i] = null;
            }
        }
    }

    int pickThroughGrating(Vec3 eye, Vec3 direction) {
        if (!(direction.y >= 0.0) && !(eye.y < 1.28)) {
            double distance = (1.28 - eye.y) / direction.y;
            if (distance > 5.0) {
                return -1;
            } else {
                Vec3 grate = eye.add(direction.scale(distance));
                if (!(Math.abs(grate.x) > 1.5) && !(grate.z < -2.25) && !(grate.z > 2.75)) {
                    int closest = -1;
                    double best = 25.0;
                    Vec3 end = eye.add(direction.scale(5.0));

                    for (int slot = 4; slot < 19; slot++) {
                        if (!(this.owner instanceof Brig b && b.raider() && this.fitting(slot).isEmpty())) {
                            Vec3 at = this.point(slot);
                            AABB box = new AABB(at.x - 0.45, at.y, at.z - 0.45, at.x + 0.45, at.y + 0.9, at.z + 0.45);
                            Optional<Vec3> hit = box.clip(eye, end);
                            if (hit.isPresent() && hit.get().distanceToSqr(eye) < best) {
                                best = hit.get().distanceToSqr(eye);
                                closest = slot;
                            }
                        }
                    }

                    return closest;
                } else {
                    return -1;
                }
            }
        } else {
            return -1;
        }
    }

    public InteractionResult use(int i, Player player, InteractionHand hand) {
        if (!this.passengerPlace(i)) {
            ItemStack held = player.getItemInHand(hand);
            ItemStack block = this.fitting(i);
            boolean berth = i == 19 && this.owner instanceof Brig brig && !brig.raider();
            if (berth && block.getItem() instanceof BedItem && held.isEmpty() && !player.isShiftKeyDown() && player instanceof ServerPlayer visitor) {
                return this.owner.restInBerth(visitor);
            } else if (berth && (Integer)this.owner.getEntityData().get(WoodenShip.SLEEPER) >= 0) {
                return InteractionResult.FAIL;
            } else {
                if (!block.isEmpty() || !player.mayBuild() || (berth ? !(held.getItem() instanceof BedItem) : !ShipStations.accepts(held))) {
                    if (!berth && !block.isEmpty() && this.owner.rotateStation(i, player, hand)) {
                        return InteractionResult.sidedSuccess(this.owner.level().isClientSide);
                    }

                    if (!block.isEmpty() && player.mayBuild() && ((held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)) || berth && held.isEmpty() && player.isShiftKeyDown())) {
                        this.drop(i);
                    } else {
                        if (this.owner.useSpecialist(i, player, hand)) {
                            return InteractionResult.CONSUME;
                        }

                        if (berth || block.isEmpty() || player.isSecondaryUseActive()) {
                            return InteractionResult.PASS;
                        }

                        ShipStations.open(
                            this.owner,
                            i,
                            player,
                            this.bins[i],
                            block,
                            p -> this.owner.isAlive() && p.distanceToSqr(this.owner) < 160.0 && this.fitting(i) == block
                        );
                    }
                } else {
                    if (ShipFurnace.supported(held)) {
                        this.owner.oven(i, held);
                    }

                    this.owner.faceStation(i, player);
                    this.owner.getEntityData().set(this.keys.get(i), this.owner.installStation(i, player, held));
                }

                return InteractionResult.CONSUME;
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    void liftStation(int i) {
        if (passengerPlace(i) || fitting(i).isEmpty()) return;
        if (i==19 && owner.getEntityData().get(WoodenShip.SLEEPER)>=0) return;
        drop(i);
    }

    private void drop(int i) {
        this.owner.dropStation(i, this.fitting(i));
        Containers.dropContents(this.owner.level(), this.owner, this.bins[i]);
        this.bins[i].clearContent();
        this.owner.getEntityData().set(this.keys.get(i), ItemStack.EMPTY);
    }

    public void spill() {
        for (int i = 0; i < this.size(); i++) {
            if (owner.salvageStation(i, fitting(i), bins[i])) owner.getEntityData().set(keys.get(i), ItemStack.EMPTY);
            else this.drop(i);
        }
    }

    static CompoundTag saveContainer(net.minecraft.core.HolderLookup.Provider registries,SimpleContainer bin) {
        NonNullList<ItemStack> items = NonNullList.withSize(bin.getContainerSize(), ItemStack.EMPTY);

        for (int i = 0; i < items.size(); i++) {
            items.set(i, bin.getItem(i));
        }

        return ContainerHelper.saveAllItems(new CompoundTag(), items, registries);
    }

    static void loadContainer(net.minecraft.core.HolderLookup.Provider registries,SimpleContainer bin, CompoundTag saved) {
        NonNullList<ItemStack> items = NonNullList.withSize(bin.getContainerSize(), ItemStack.EMPTY);
        com.yab1oko.yblkships.ShipStacks.loadCargo(saved,items,registries);

        for (int i = 0; i < items.size(); i++) {
            bin.setItem(i, (ItemStack)items.get(i));
        }
    }

    public void save(CompoundTag t) {
        for (int i = 0; i < this.size(); i++) {
            t.put("DeckFitting" + i, this.fitting(i).saveOptional(owner.registryAccess()));
            t.put("DeckHold" + i, saveContainer(owner.registryAccess(),this.bins[i]));
        }
    }

    public void load(CompoundTag t) {
        for (int i = 0; i < this.size(); i++) {
            this.owner.getEntityData().set(this.keys.get(i), com.yab1oko.yblkships.ShipStacks.read(owner.registryAccess(), t.getCompound("DeckFitting" + i)));
            loadContainer(owner.registryAccess(),this.bins[i], t.getCompound("DeckHold" + i));
        }
    }

    public interface Owner {
        WeatherDeck weatherDeck();
    }
}
