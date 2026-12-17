package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ShipBay {
    public final Entity ship;
    public final ShipFurnace furnace;
    public final SimpleContainer cargo;
    private BlockPos musicOrigin;
    public long nextShot;
    public final SimpleContainerData brewing = new SimpleContainerData(2);
    ItemStack brewingIngredient = ItemStack.EMPTY;
    private int note;
    private int openViewers;
    public boolean opened() { return openViewers > 0; }
    private boolean detached;
    public ItemStack fitting = ItemStack.EMPTY;
    public int facing;

    private static Item cannon() {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannon"));
    }

    public ShipBay(Entity ship) {
        this.ship = ship;
        this.furnace = new ShipFurnace(ship);
        this.cargo = new SimpleContainer(27) {
            public void startOpen(Player player) {
                if (ShipBay.this.openViewers++ == 0) {
                    ShipBay.this.playLidSound(true);
                }
            }

            public void stopOpen(Player player) {
                if (ShipBay.this.openViewers > 0 && --ShipBay.this.openViewers == 0) {
                    ShipBay.this.playLidSound(false);
                }
            }

            public boolean stillValid(Player player) {
                return !detached && ship.isAlive() && player.level() == ship.level() && player.distanceToSqr(ship) < (ship instanceof Brig ? 160 : 96);
            }
        };
    }

    private void playLidSound(boolean opening) {
        SoundEvent sound;
        if (this.fitting.is(Items.CHEST)) {
            sound = opening ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE;
        } else if (this.fitting.is(Items.BARREL)) {
            sound = opening ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE;
        } else if (this.fitting.is(Items.ENDER_CHEST)) {
            sound = opening ? SoundEvents.ENDER_CHEST_OPEN : SoundEvents.ENDER_CHEST_CLOSE;
        } else {
            if (!ShipFittings.isShulker(this.fitting)) {
                return;
            }

            sound = opening ? SoundEvents.SHULKER_BOX_OPEN : SoundEvents.SHULKER_BOX_CLOSE;
        }

        this.ship.level().playSound(null, this.ship.blockPosition(), sound, SoundSource.BLOCKS, 0.65F, 1.0F);
    }

    public boolean install(Player player, ItemStack held) {
        if (this.fitting.isEmpty() && (ShipFittings.supported(held) || held.is(cannon()))) {
            this.facing = Math.round((player.getYRot() - this.ship.getYRot()) / 90.0F) & 3;
            this.fitting = held.copyWithCount(1);
            if (ShipFittings.isShulker(this.fitting)) {
                // Move the vanilla 1.21 container component into the live inventory exactly once.
                var contents = this.fitting.remove(DataComponents.CONTAINER);
                // A fresh shulker already has an empty component, even if its cargo lives in old block data.
                if (ItemContainerContents.EMPTY.equals(contents)) contents = null;
                var metadata = this.fitting.get(DataComponents.BLOCK_ENTITY_DATA);
                if (metadata != null && metadata.contains("Items")) {
                    CompoundTag saved = metadata.copyTag();
                    if (contents == null) this.readCargo(saved);
                    saved.remove("Items");
                    BlockItem.setBlockEntityData(this.fitting, BlockEntityType.SHULKER_BOX, saved);
                }
                if (contents != null) {
                    NonNullList<ItemStack> slots = NonNullList.withSize(this.cargo.getContainerSize(), ItemStack.EMPTY);
                    contents.copyInto(slots);
                    for (int i = 0; i < slots.size(); i++) this.cargo.setItem(i, slots.get(i));
                }
            }

            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }

            return true;
        } else {
            return false;
        }
    }

    public boolean use(Player player, ItemStack held) {
        return this.use(player, held, false);
    }

    public boolean openStation(Player player, ItemStack held) {
        return this.use(player, held, true);
    }

    /** Level event 1010 carries a song registry ID, independent of the item holding it. */
    public int jukeboxSongId(ItemStack disc) {
        var registries = this.ship.registryAccess();
        return JukeboxSong.fromStack(registries, disc)
                .map(song -> registries.registryOrThrow(Registries.JUKEBOX_SONG).getId(song.value()))
                .orElse(-1);
    }

    private boolean use(Player player, ItemStack held, boolean targeted) {
        if (this.fitting.isEmpty() || this.fitting.is(cannon())) {
            return false;
        } else if (this.fitting.is(Items.JUKEBOX) && held.has(DataComponents.JUKEBOX_PLAYABLE) && this.cargo.getItem(0).isEmpty()) {
            int songId = jukeboxSongId(held);
            if (songId < 0) return false;
            this.cargo.setItem(0, held.copyWithCount(1));
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }

            this.musicOrigin = this.ship.blockPosition().immutable();
            this.ship.level().levelEvent(LevelEvent.SOUND_PLAY_JUKEBOX_SONG, this.musicOrigin, songId);
            return true;
        } else if (!targeted && !(this.ship instanceof WoodenShip) && !player.isShiftKeyDown()) {
            return false;
        } else if ((this.fitting.is(Items.JUKEBOX) || this.fitting.is(Items.NOTE_BLOCK)) && !held.isEmpty()) {
            return false;
        } else if (this.fitting.is(Items.NOTE_BLOCK)) {
            this.note = (this.note + 1) % 25;
            this.ship.playSound((SoundEvent)SoundEvents.NOTE_BLOCK_HARP.value(), 1.0F, (float)Math.pow(2.0, (this.note - 12) / 12.0));
            return true;
        } else {
            if (this.fitting.is(Items.JUKEBOX)) {
                ItemStack disc = this.cargo.removeItemNoUpdate(0);
                if (!disc.isEmpty()) {
                    this.stopRecord();
                    if (!player.getInventory().add(disc)) {
                        player.drop(disc, false);
                    }
                }
            } else {
                ShipFittings.open(this.ship, player, this.fitting, this.cargo, this.furnace, this.brewing);
            }

            return true;
        }
    }

    private void stopRecord() {
        if (this.musicOrigin != null) {
            this.ship.level().levelEvent(LevelEvent.SOUND_STOP_JUKEBOX_SONG, this.musicOrigin, 0);
            this.musicOrigin = null;
        }
    }

    private void readCargo(CompoundTag data) {
        NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);
        com.yab1oko.yblkships.ShipStacks.loadCargo(data, slots, ship.registryAccess());

        for (int i = 0; i < slots.size(); i++) {
            this.cargo.setItem(i, (ItemStack)slots.get(i));
        }
    }

    private void saveCargo(CompoundTag tag) {
        NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);

        for (int i = 0; i < slots.size(); i++) {
            slots.set(i, this.cargo.getItem(i));
        }

        ContainerHelper.saveAllItems(tag, slots, ship.registryAccess());
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put("fitting", this.fitting.saveOptional(ship.registryAccess()));
        this.saveCargo(tag);
        tag.putInt("note", this.note);
        tag.putInt("facing", this.facing);
        if (this.fitting.is(Items.BREWING_STAND)) {
            tag.putInt("brewTime", this.brewing.get(0));
            tag.putInt("brewFuel", this.brewing.get(1));
            tag.put("brewIngredient", this.brewingIngredient.saveOptional(ship.registryAccess()));
        }

        if (this.fitting.is(cannon())) {
            tag.putLong("nextShot", this.nextShot);
        }

        if (ShipFurnace.supported(this.fitting)) {
            tag.put("furnace", this.furnace.save());
        }

        return tag;
    }

    public void load(CompoundTag tag) {
        this.fitting = com.yab1oko.yblkships.ShipStacks.read(ship.registryAccess(), tag.getCompound("fitting"));
        this.facing = tag.getInt("facing") & 3;
        this.note = Mth.clamp(tag.getInt("note"), 0, 24);
        this.brewing.set(0, Mth.clamp(tag.getInt("brewTime"), 0, 400));
        this.brewing.set(1, Mth.clamp(tag.getInt("brewFuel"), 0, 20));
        this.brewingIngredient = com.yab1oko.yblkships.ShipStacks.read(ship.registryAccess(), tag.getCompound("brewIngredient"));
        this.nextShot = tag.getLong("nextShot");
        if (this.fitting.isEmpty() && tag.getBoolean("chest")) {
            this.fitting = new ItemStack(Items.CHEST);
        }

        if (tag.contains("cargo") && !tag.contains("Items")) {
            // Older bays stored a compact list without slot indices.
            this.cargo.clearContent();
            var legacy = tag.getList("cargo", 10);
            for (int i = 0; i < legacy.size(); i++) {
                var item = com.yab1oko.yblkships.ShipStacks.read(ship.registryAccess(), legacy.getCompound(i));
                if (!item.isEmpty()) this.cargo.addItem(item);
            }
        } else {
            this.readCargo(tag);
        }

        this.furnace.load(tag.getCompound("furnace"));
    }

    public void tickBrewing() {
        if (this.brewing.get(1) == 0 && this.cargo.getItem(4).is(Items.BLAZE_POWDER)) {
            this.cargo.removeItem(4, 1);
            this.brewing.set(1, 20);
        }

        ItemStack ingredient = this.cargo.getItem(3);
        boolean recipe = false;

        for (int i = 0; i < 3; i++) {
            recipe |= ship.level().potionBrewing().hasMix(this.cargo.getItem(i), ingredient);
        }

        int remaining = this.brewing.get(0);
        if (remaining > 0) {
            if (!recipe || !ingredient.is(this.brewingIngredient.getItem())) {
                this.brewing.set(0, 0);
                return;
            }

            this.brewing.set(0, --remaining);
            if (remaining == 0) {
                for (int i = 0; i < 3; i++) {
                    this.cargo.setItem(i, ship.level().potionBrewing().mix(ingredient, this.cargo.getItem(i)));
                }

                Item remainder = ingredient.getItem().getCraftingRemainingItem();
                this.cargo.removeItem(3, 1);
                if (remainder != null) {
                    if (this.cargo.getItem(3).isEmpty()) {
                        this.cargo.setItem(3, new ItemStack(remainder));
                    } else {
                        this.ship.spawnAtLocation(remainder);
                    }
                }

                this.ship.level().levelEvent(1035, this.ship.blockPosition(), 0);
            }
        } else if (recipe && this.brewing.get(1) > 0) {
            this.brewingIngredient = ingredient.copyWithCount(1);
            this.brewing.set(1, this.brewing.get(1) - 1);
            this.brewing.set(0, 400);
        }
    }

    boolean salvage() {
        if (detached || !WreckChest.salvage(ship, fitting, ShipFurnace.supported(fitting) ? furnace : cargo)) return false;
        fitting = ItemStack.EMPTY;
        return true;
    }

    public void wreck(boolean creative) {
        salvage();
        drop(creative);
    }

    public void drop(boolean creative) {
        if (detached) return;
        detached = true;
        furnace.invalidate();
        this.stopRecord();
        Containers.dropContents(this.ship.level(), this.ship, this.furnace);
        this.furnace.awardExperience();
        if (ShipFittings.isShulker(this.fitting)) {
            this.fitting.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(this.cargo.getItems()));
            this.cargo.clearContent();
            this.ship.spawnAtLocation(this.fitting);
        } else {
            Containers.dropContents(this.ship.level(), this.ship, this.cargo);
            if (!creative && !this.fitting.isEmpty()) {
                this.ship.spawnAtLocation(this.fitting);
            }
        }

        this.fitting = ItemStack.EMPTY;
    }
}
