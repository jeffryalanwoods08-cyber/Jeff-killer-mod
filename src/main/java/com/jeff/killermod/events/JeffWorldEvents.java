package com.jeff.killermod.events;

import com.jeff.killermod.JeffKillerMod;
import com.jeff.killermod.entity.JeffEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = JeffKillerMod.MODID)
public class JeffWorldEvents {

    // 1. Появление со 2-й ночи (dayTime >= 24000)
    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        if (level.getGameTime() % 400 != 0) return; // Проверка каждые 20 секунд

        long dayTime = level.getDayTime();
        if (dayTime < 24000L) return; // В 1-й день и 1-ю ночь не появляется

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

    // 2. Защита игрока от монстров, чтобы можно было еще "поиграть"
    @SubscribeEvent
    public static void onPlayerHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (!(event.getSource().getEntity() instanceof Monster attacker)) return;
        if (attacker instanceof JeffEntity) return;

        List<JeffEntity> jeffs = player.level().getEntitiesOfClass(JeffEntity.class, player.getBoundingBox().inflate(35.0D));
        for (JeffEntity jeff : jeffs) {
            jeff.setTarget(attacker);
        }
    }

    // 3. Появление над кроватью, когда игрок ложится спать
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
