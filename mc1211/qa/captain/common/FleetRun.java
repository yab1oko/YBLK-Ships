package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.HireState;
import com.ksorgh.yblknpc.role.RoleTypes;
import com.ksorgh.yblknpc.role.ShipOrders;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

/** Only the player's course is scripted. Each follower is moved exclusively by its own captain. */
public final class FleetRun {
    public final ServerPlayer owner;
    public final Boat flag;
    public final Boat[] ships;
    public final NpcEntity[] captains;
    public final BlockPos origin;
    public final double x0,z0;

    public FleetRun(ServerPlayer owner, BlockPos origin) {
        this(owner,origin,false);
    }

    FleetRun(ServerPlayer owner, BlockPos origin, boolean mixed) {
        this.owner=owner;
        ships = new Boat[mixed?7:4];
        captains = new NpcEntity[ships.length];
        this.origin=origin;
        x0=origin.getX()+.5;
        z0=origin.getZ()+.5;
        ServerLevel sea=owner.serverLevel();
        var drakkar=Drakkar.create(sea);
        drakkar.finish();
        flag=drakkar;
        for(int i=0;i<ships.length;i++) {
            var id = i<2 ? YblkRowboat.SLOOP : i==2 ? FishingLaunch.ID : YblkRowboat.ID;
            var boat=(Boat)BuiltInRegistries.ENTITY_TYPE.get(id).create(sea);
            if (mixed) {
                if(i==0)boat=Brig.create(sea,false);
                if(i==1)boat=(Boat)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID).create(sea);
                if(i==4){var d=Drakkar.create(sea);d.finish();boat=d;}
                if(i==5)boat=(Boat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.SLOOP).create(sea);
                boat.moveTo(x0+(i%2==0?-1:1)*(i==6?39:15),origin.getY(),z0-16*(i==6?1:i/2+1),0,0);
            } else {
                int row=i/2+1;
                boat.moveTo(x0+(i%2==0?-1:1)*12.45*row,origin.getY(),z0-15*row,0,0);
            }
            if (boat instanceof YblkRowboat b) b.finishRig("spruce",i%2==0?11:14,0);
            sea.addFreshEntity(boat);
            ships[i]=boat;
            var npc=(NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
            npc.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
            npc.role().type=RoleTypes.FOLLOWER;
            npc.setHire(new HireState(owner.getUUID(),"QA",origin));
            npc.setPersistenceRequired();
            sea.addFreshEntity(npc);
            captains[i]=npc;
            owner.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
            if (!owner.startRiding(boat,true)) throw new IllegalStateException("mount "+i);
            command(i,"delegate");
            owner.stopRiding();
        }
        flag.moveTo(x0,origin.getY(),z0,0,0);
        sea.addFreshEntity(flag);
        owner.moveTo(x0,origin.getY()+1,z0);
        if (!owner.startRiding(flag,true)) throw new IllegalStateException("flag");
        for (int i=0;i<Math.min(6,ships.length);i++) command(i,"fleet_join");
    }

    public CompoundTag menu(int index) {
        CompoundTag tag=new CompoundTag();
        ShipOrders.menu(owner,captains[index],tag);
        return tag.getCompound("ShipOrders");
    }

    public void command(int i,String action) {
        String result=ShipOrders.command(owner,captains[i],action,menu(i));
        if (!result.equals("ok")) throw new IllegalStateException(action+" "+i+" "+result+" "+menu(i));
    }

    public void shape(String shape) {
        var tag=menu(0);
        tag.putString("Formation",shape);
        String result=ShipOrders.command(owner,captains[0],"fleet_shape",tag);
        if (!result.equals("ok")) throw new IllegalStateException(shape+" "+result);
    }

    public void pilot(double x, double z, float yaw) {
        flag.setDeltaMovement(Vec3.ZERO);
        flag.setYRot(yaw);
        flag.setPos(x0+x,flag.getY(),z0+z);
        owner.setPos(flag.getX(),flag.getY()+1,flag.getZ());
    }
    public double x(int slot) { return ships[slot].getX()-x0; }
    public double z(int slot) { return ships[slot].getZ()-z0; }
    public String phase() { return captains[0].hire().captainState; }
    public String report() {
        var line=new StringBuilder("Fleet "+phase()+" lead="+Math.round(flag.getZ()-z0));
        for (int i=0;i<ships.length;i++) line.append(" [").append(Math.round(x(i))).append(",").append(Math.round(z(i)))
            .append(" ").append(captains[i].hire().captainState).append("]");
        return line.toString();
    }
}
