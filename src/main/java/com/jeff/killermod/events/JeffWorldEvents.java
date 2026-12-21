package com.jeff.killermod.events;

import com.jeff.killermod.JeffKillerMod;
import com.jeff.killermod.entity.JeffEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

@Mod.EventBusSubscriber(modid = JeffKillerMod.MODID)
public class JeffWorldEvents {

    private static final Set<BlockPos> HIDDEN_TRAPS = new HashSet<>();

    public static void addTrap(BlockPos pos) {
        if (HIDDEN_TRAPS.size() > 30) {
            HIDDEN_TRAPS.clear();
        }
        HIDDEN_TRAPS.add(pos.immutable());
    }

    // Реакция на сообщения игрока в чате
    @SubscribeEvent
    public static void onPlayerChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        String message = event.getRawText();
        List<JeffEntity> jeffs = player.level().getEntitiesOfClass(JeffEntity.class, player.getBoundingBox().inflate(65.0D));
        for (JeffEntity jeff : jeffs) {
            jeff.onPlayerChat(player, message);
            break;
        }
    }

    // Проверка капканов у порога + выдача секретной ачивки при встрече
    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)) return;
        if (player.isCreative() || player.isSpectator()) return;

        // Срабатывание невидимого капкана
        if (!HIDDEN_TRAPS.isEmpty()) {
            BlockPos pPos = player.blockPosition();
            Iterator<BlockPos> it = HIDDEN_TRAPS.iterator();
            while (it.hasNext()) {
                BlockPos trap = it.next();
                if (trap.distSqr(pPos) <= 2.2D) {
                    it.remove();
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 4));
                    player.level().playSound(null, pPos, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.8F, 1.5F);
                    player.displayClientMessage(Component.literal("Попался в капкан! Куда так спешишь?").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
                    break;
                }
            }
        }

        // Выдача секретного достижения при первой встрече с Джеффом
        if (player.tickCount % 40 == 0) {
            List<JeffEntity> jeffs = player.level().getEntitiesOfClass(JeffEntity.class, player.getBoundingBox().inflate(25.0D));
            if (!jeffs.isEmpty()) {
                grantMeetAdvancement(player);
            }
        }
    }

    private static void grantMeetAdvancement(ServerPlayer player) {
        Advancement adv = player.server.getAdvancements().getAdvancement(new ResourceLocation(JeffKillerMod.MODID, "meet_jeff"));
        if (adv != null) {
            AdvancementProgress progress = player.getAdvancements().getOrStartProgress(adv);
            if (!progress.isDone()) {
                for (String criterion : progress.getRemainingCriteria()) {
                    player.getAdvancements().award(adv, criterion);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % 400 != 0) return;

        long dayTime = level.getDayTime();
        if (dayTime < 24000L) return;

        boolean isNight = (dayTime % 24000L) >= 13000L;
        if (!isNight) return;

        for (Player player : level.players()) {
            if (player.isCreative() || player.isSpectator()) continue;

            List<JeffEntity> existing = level.getEntitiesOfClass(JeffEntity.class, player.getBoundingBox().inflate(120.0D));
            if (existing.isEmpty() && level.random.nextFloat() < 0.35F) {
                BlockPos spawnPos = findSpawnPosNear(level, player.blockPosition());
                if (spawnPos != null) {
                    JeffEntity jeff = JeffKillerMod.JEFF.get().create(level);
                    if (jeff != null) {
                        jeff.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, 0, 0);
                        level.addFreshEntity(jeff);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(event.getSource().getEntity() instanceof Monster attacker)) return;

        List<JeffEntity> jeffs = player.level().getEntitiesOfClass(JeffEntity.class, player.getBoundingBox().inflate(35.0D));
        for (JeffEntity jeff : jeffs) {
            jeff.setTarget(attacker);
        }
    }

    @SubscribeEvent
    public static void onPlayerSleep(PlayerSleepInBedEvent event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level)) return;
        if (level.getDayTime() < 24000L) return;

        if (level.random.nextFloat() < 0.45F) {
            BlockPos bedPos = event.getPos();
            JeffEntity apparition = JeffKillerMod.JEFF.get().create(level);
            if (apparition != null) {
                apparition.moveTo(bedPos.getX() + 0.5, bedPos.getY() + 0.6, bedPos.getZ() + 0.5, player.getYRot() + 180.0F, 35.0F);
                apparition.setBedApparition(true);
                level.addFreshEntity(apparition);
                level.playSound(null, bedPos, SoundEvents.GHAST_AMBIENT, SoundSource.HOSTILE, 0.5F, 0.4F);
            }
        }
    }

    private static BlockPos findSpawnPosNear(ServerLevel level, BlockPos center) {
        for (int i = 0; i < 15; i++) {
            int dx = (level.random.nextBoolean() ? 1 : -1) * (18 + level.random.nextInt(15));
            int dz = (level.random.nextBoolean() ? 1 : -1) * (18 + level.random.nextInt(15));
            BlockPos candidate = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center.offset(dx, 0, dz));
            if (level.getBlockState(candidate).isAir()) {
                return candidate;
            }
        }
        return null;
    }
}
