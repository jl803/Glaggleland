package com.glagworld.glaggleland.entity.custom;

import com.glagworld.glaggleland.entity.ModEntities;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;

import java.util.random.RandomGenerator;


@EventBusSubscriber(
        modid = "glaggleland",
        bus =  EventBusSubscriber.Bus.MOD
)

public class CannonLauncherEntity extends ArmorStand {

    private Entity sitter;
    private boolean launching;

    private int timer = -1;


    public CannonLauncherEntity(EntityType<? extends ArmorStand> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public void tick() {
        super.tick();

        if (timer > 0) {
            timer--;
        }

        if (launching) {
            applyLaunchVelocity();
        }

        if (timer == 0){
            ejectPassengers();
            sendPlayer();
            discard();
        }
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(
                ModEntities.CANNON_LAUNCHER_ENTITY.get(),
                ArmorStand.createLivingAttributes().build()
        );
    }

    public void startLaunching(Entity sitter) {



        this.sitter = sitter;
        timer = 120;
        launching = true;
        applyLaunchVelocity();
    }


    private void launchedCollision() {

        if (sitter instanceof Player) {
            Player player = (Player) sitter;
            player.displayClientMessage(Component.literal("You collided!"), false);
        }

        double posX = this.getX();
        double posY = this.getY();
        double posZ = this.getZ();

        sitter.stopRiding();
        sitter.teleportTo(posX, posY, posZ);

        this.level().explode(
                this,
                posX,posY,posZ,
                100,
                Level.ExplosionInteraction.TNT
        );


        launching = false;
        timer = -1;
        sitter = null;

        this.discard();

    }

    private void sendPlayer() {
        Vec3 playerPos = sitter.getPosition(1);

        if (sitter instanceof Player) {
            Player player = (Player) sitter;
            player.displayClientMessage(Component.literal("You sent"), false);
        }
        if (playerPos.y < 100) {
            this.discard();
        }

        launching = false;
        timer = -1;

        ResourceKey<Level> dimension = ResourceKey.create(
                Registries.DIMENSION,
                ResourceLocation.fromNamespaceAndPath("glaggleland","glaggleland")
        );

        Vec3 cannonPosition = new Vec3(self().position().toVector3f());

        RandomGenerator randomGenerator = RandomGenerator.getDefault();

        Vec3 newPosition = new Vec3(
                cannonPosition.x + randomGenerator.nextFloat(30,200),
                randomGenerator.nextFloat(200,300),
                cannonPosition.z + randomGenerator.nextFloat(30,200));

        DimensionTransition transition = new DimensionTransition(
                getServer().getLevel(dimension),
                newPosition,
                Vec3.ZERO,
                sitter.getYRot(),
                sitter.getXRot(),
                DimensionTransition.PLAY_PORTAL_SOUND
        );

        MobEffectInstance effectInstance = new MobEffectInstance(
                MobEffects.SLOW_FALLING,
                600,
                -1,
                false,
                false
        );

        if (sitter instanceof Player) {
            Player player = (Player) sitter;

            player.changeDimension(transition);
            player.addEffect(effectInstance);
        }

        }

    public void applyLaunchVelocity() {
        Vec3 forward = this.getLookAngle().normalize().yRot((float) Math.toRadians(0)).scale(8.0);
        Vec3 launchVelocity = new Vec3(forward.x, 6.0, forward.z);

        this.setDeltaMovement(launchVelocity);
        this.move(MoverType.SELF, launchVelocity);

        if (this.horizontalCollision || this.verticalCollision) {
            launchedCollision();
            return;
        }

        this.fallDistance = 0.0F;
        this.hurtMarked = true;
        this.hasImpulse = true;
    }

}


