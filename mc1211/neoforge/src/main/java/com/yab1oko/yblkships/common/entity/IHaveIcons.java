package com.yab1oko.yblkships.common.entity;

import com.yab1oko.yblkships.client.IngameOverlays;
import java.util.ArrayList;
import net.minecraft.world.entity.player.Player;

public interface IHaveIcons {
    ArrayList<IngameOverlays.IconState> getIconStates(Player var1);
}
