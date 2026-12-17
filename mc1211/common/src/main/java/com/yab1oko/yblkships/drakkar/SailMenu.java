package com.yab1oko.yblkships.drakkar;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;

public final class SailMenu extends AbstractContainerMenu {
    public static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("yblk_ships","sail_table");
    public static MenuType<SailMenu> type;
    public final CabinEntrance desk;
    private final SimpleContainer dyes=new SimpleContainer(2);

    public SailMenu(int id,Inventory inventory,net.minecraft.network.FriendlyByteBuf data) {
        this(id,inventory,inventory.player.level().getEntity(data.readVarInt()) instanceof CabinEntrance c ? c:null);
    }

    public SailMenu(int id,Inventory inventory,CabinEntrance desk) {
        super(type,id);
        this.desk=desk;
        for(int i=0;i<2;i++) {
            addSlot(new Slot(dyes,i,268,80+i*38) {
                @Override public boolean mayPlace(ItemStack stack) { return stack.getItem() instanceof DyeItem; }
            });
        }
        for(int i=0;i<36;i++) {
            addSlot(new Slot(inventory,(i+9)%36,11+18*(i%9),151+18*(i/9)+(i>=27?4:0)));
        }
    }

    public int color(int slot) {
        return dyes.getItem(slot).getItem() instanceof DyeItem dye ? dye.getDyeColor().getId():-1;
    }

    public boolean ready(SailDesign style) {
        return color(0)==style.base() && (style.motif()==0 || (color(1)==style.ink() && style.base()!=style.ink()));
    }

    void consume(SailDesign style) {
        dyes.removeItem(0,1);
        if(style.motif()!=0) dyes.removeItem(1,1);
        broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return desk!=null && ChartCourse.accessible(player,desk);
    }

    @Override public void removed(Player player) {
        super.removed(player);
        if(!player.level().isClientSide) clearContainer(player,dyes);
    }

    @Override public ItemStack quickMoveStack(Player player,int index) {
        Slot slot=slots.get(index);
        ItemStack stack=slot.getItem();
        if(stack.isEmpty()) return ItemStack.EMPTY;
        ItemStack before=stack.copy();
        if(index<2) {
            if(!moveItemStackTo(stack,2,slots.size(),true)) return ItemStack.EMPTY;
        } else {
            if(!(stack.getItem() instanceof DyeItem)) return ItemStack.EMPTY;
            int dest=dyes.getItem(0).isEmpty()?0:1;
            if(!dyes.getItem(dest).isEmpty() || !moveItemStackTo(stack,dest,dest+1,false)) return ItemStack.EMPTY;
        }
        if(stack.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        slot.onTake(player,stack);
        return before;
    }
}
