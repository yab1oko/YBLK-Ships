package com.yab1oko.yblkships.common.item;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class YblkShipsTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "yblk_ships");
    public static final RegistryObject<CreativeModeTab> YBLK_SHIPS_TAB = CREATIVE_MODE_TABS.register(
        "yblk_ships_tab",
        () -> CreativeModeTab.builder()
            .icon(() -> new ItemStack((ItemLike)YblkShipsItems.ANCHOR.get()))
            .title(Component.translatable("creativetab.yblk_ships_tab"))
            .displayItems((pParameters, pOutput) -> {
                pOutput.accept((ItemLike)YblkShipsItems.SHIPWRIGHT_HAMMER.get());
                pOutput.accept((ItemLike)YblkShipsItems.SHIPWRIGHT_BOOK.get());
                pOutput.accept((ItemLike)YblkShipsItems.SHIP_WHEEL.get());
                pOutput.accept((ItemLike)YblkShipsBlocks.BOAT_FRAME_FULL.get());
                pOutput.accept((ItemLike)YblkShipsItems.OAR.get());
                pOutput.accept((ItemLike)YblkShipsBlocks.OARLOCK.get());
                pOutput.accept((ItemLike)YblkShipsBlocks.CLEAT.get());
                pOutput.accept((ItemLike)YblkShipsItems.ANCHOR.get());
                pOutput.accept((ItemLike)YblkShipsItems.CANNON.get());
                pOutput.accept((ItemLike)YblkShipsItems.CANNONBALL.get());
                pOutput.accept((ItemLike)YblkShipsBlocks.BOAT_FRAME_ANGLED.get());
                pOutput.accept((ItemLike)YblkShipsBlocks.BOAT_FRAME_FLAT.get());
            })
            .build()
    );
}
