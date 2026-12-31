package com.glagworld.glaggleland.entity.custom;

import com.glagworld.glaggleland.entity.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;

import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;


import net.minecraft.network.chat.Component;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

import java.util.random.RandomGenerator;


public class GlaggleCannonEntity extends Mob {

    private int glaggleCount = 0; // Amount of times the cannon has been clicked on
    private int glaggleThreshold = 10; // Number of clicks/count needed to activate the cannon

    private int timer = -1;

    private Player sittingPlayer = null;

    private static final int LAUNCH_LENGTH = 120;


    private double turnSpeed = 1.0;
    private float targetAngle = 50.0f;

    private boolean waitingToLaunch = false;
    private boolean waitingToCheck = false;
    private ArmorStand launchCarrier = null;
    private int carrierLaunchTicks = 0;

    private Vec3 launch_direction;

    public GlaggleCannonEntity(EntityType<?> entityType, Level level) {
        super((EntityType<? extends Mob>) entityType, level);
        setPersistenceRequired();
    }


    private static final EntityDataAccessor<Boolean> FACING_UP =
            SynchedEntityData.defineId(GlaggleCannonEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Float> TURNING_PROGRESS =
            SynchedEntityData.defineId(GlaggleCannonEntity.class, EntityDataSerializers.FLOAT);

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FACING_UP, false);
        builder.define(TURNING_PROGRESS, 0.0f);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        if (sittingPlayer == null) super.removeWhenFarAway(distance);
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putBoolean("FacingUp", getFacingUp());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);

        setFacingUp(compound.getBoolean("FacingUp"));

        if (getFacingUp()) {
            setTurningProgress(targetAngle);
            glaggleCount = glaggleThreshold;
        }
    }

    @Override
    public void tick() {
        super.tick();

        // Client side animation
        if (this.level().isClientSide) {


            if (getFacingUp() && getTurningProgress() <= targetAngle) {
                setTurningProgress((float) (Math.min((getTurningProgress()+.5)* turnSpeed,targetAngle)));
            }

        }

        if (this.level().isClientSide()) {
            return;
        }

        if (timer > 0) {
            timer--;
        }


        if (timer == 0 && waitingToLaunch) {
            timer = -1;
            waitingToLaunch = false;
            launchPlayer();
        }
    }





    private void launchPlayer() {
        if (isVehicle()) {
            Entity passenger = getFirstPassenger();

            launch_direction = this.getLookAngle().normalize().yRot((float) Math.toRadians(90)); //offsets facing direction because I messed it up lol

            Vec3 currentMotion = passenger.getDeltaMovement();
            Vec3 appliedForce = new Vec3(launch_direction.x * 2.0, 10000.0, launch_direction.z * 2.0);

            sittingPlayer.displayClientMessage(Component.literal("Ohhhh I'm launching it"), true);

            passenger.stopRiding();
            startCarrierLaunch(passenger);

        }
    }

    private void startCarrierLaunch(Entity passenger) {
        CannonLauncherEntity carrier = new CannonLauncherEntity(ModEntities.CANNON_LAUNCHER_ENTITY.get(), this.level());

        Vec3 forward = this.getLookAngle().normalize().yRot((float) Math.toRadians(90)).scale(8.0);
        carrier.absRotateTo((float)forward.x,(float)forward.y);

        carrier.moveTo(passenger.getX(), passenger.getY(), passenger.getZ(), passenger.getYRot(), passenger.getXRot());
        carrier.setInvisible(true);
        carrier.setNoGravity(true);
        carrier.setInvulnerable(true);
        carrier.setSilent(true);

        this.level().addFreshEntity(carrier);
        boolean startedRiding = passenger.startRiding(carrier, true);

        if (!startedRiding) {
            carrier.discard();
            return;
        }

        launchCarrier = carrier;
        carrierLaunchTicks = LAUNCH_LENGTH;
        waitingToCheck = true;
        timer = 60;

        carrier.startLaunching(passenger);
    }


    private void clearLaunchCarrier() {
        if (launchCarrier != null) {
            launchCarrier.discard();
            launchCarrier = null;
        }

        carrierLaunchTicks = 0;
    }


    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {

        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }

        if (!this.level().isClientSide) {

            if (glaggleCount >= glaggleThreshold) {
                player.displayClientMessage(Component.literal("Welcome to Glaggleland!"), false);



                player.startRiding(this);
                sittingPlayer = player;

                waitingToLaunch = true;
                timer = 60;


                return InteractionResult.SUCCESS;
            }

            glaggleCount++;

            player.displayClientMessage(Component.literal("Glaggle power charged: " + (float) glaggleCount * 100 / glaggleThreshold+ "%!!"), false);

            if (glaggleCount >= glaggleThreshold) setFacingUp(true);

            return InteractionResult.SUCCESS;

        }

        return super.mobInteract(player, hand);
    }


    public boolean getFacingUp() { return this.entityData.get(FACING_UP); }

    public void setFacingUp(boolean value) { this.entityData.set(FACING_UP, value); }

    public void setTurningProgress(float value) { this.entityData.set(TURNING_PROGRESS,value); }

    public float getTurningProgress() { return this.entityData.get(TURNING_PROGRESS); }
}
