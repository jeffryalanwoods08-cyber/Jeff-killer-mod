            if (jeff.villagerKillCooldown <= 0) {
                List<Villager> villagers = jeff.level().getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(24.0D));
                if (!villagers.isEmpty()) {
                    player.displayClientMessage(Component.literal("Кто-то из жителей слишком громко дышит...").withStyle(ChatFormatting.RED), true);
                    jeff.setTarget(villagers.get(0));
                    return;
                }
            }

            if (jeff.daysWithoutKill >= 5 || jeff.getAgitationLevel() >= 4.0F) {
                player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 80, 0, false, false));
                player.displayClientMessage(Component.literal("ХВАТИТ ПРЯТАТЬСЯ! ПОРА СПАТЬ!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
                jeff.setTarget(player);
                return;
            }

            boolean playerInside = !jeff.level().canSeeSky(player.blockPosition());
            double dist = jeff.distanceTo(player);

            if (playerInside) {
                if (dist > 4.0D) {
                    jeff.getNavigation().moveTo(player, 0.9D);
                } else {
                    jeff.getNavigation().stop();
                }

                if (jeff.knockCooldown <= 0 && dist <= 12.0D) {
                    jeff.level().playSound(null, jeff.blockPosition(), SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, SoundSource.HOSTILE, 1.0F, 0.85F);
                    jeff.knockCooldown = 70 + jeff.random.nextInt(80);
                }

                if (jeff.whisperCooldown <= 0 && dist <= 16.0D) {
                    String phrase = HOUSE_WHISPERS[jeff.random.nextInt(HOUSE_WHISPERS.length)];
                    player.displayClientMessage(Component.literal(phrase).withStyle(ChatFormatting.RED, ChatFormatting.ITALIC), true);
                    jeff.level().playSound(null, player.blockPosition(), SoundEvents.AMBIENT_CAVE.value(), SoundSource.HOSTILE, 0.9F, 0.6F);
                    jeff.whisperCooldown = 140 + jeff.random.nextInt(120);
                }

                if (jeff.noteCooldown <= 0 && dist <= 8.0D) {
                    jeff.dropThreatNoteNear(player);
                    jeff.noteCooldown = 2400;
                }

                if (jeff.trapCooldown <= 0 && dist <= 7.0D) {
                    JeffWorldEvents.addTrap(jeff.blockPosition());
                    jeff.trapCooldown = 1200;
                }
            } else {
                if (dist > 17.0D) {
                    jeff.getNavigation().moveTo(player, 0.95D);
                } else if (dist < 12.0D) {
                    jeff.getNavigation().stop();
                }

                if (isPlayerLookingAtJeff(player) && player.isSprinting() && dist < 28.0D) {
                    String chaseMsg = CHASE_WHISPERS[jeff.random.nextInt(CHASE_WHISPERS.length)];
                    player.displayClientMessage(Component.literal(chaseMsg).withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD), true);
                    player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, false, false));
                    jeff.level().playSound(null, jeff.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6F, 1.6F);
                    jeff.setTarget(player);
                }
            }
        }

        private boolean isPlayerLookingAtJeff(Player player) {
            Vec3 viewVec = player.getViewVector(1.0F).normalize();
            Vec3 toJeff = new Vec3(jeff.getX() - player.getX(), jeff.getEyeY() - player.getEyeY(), jeff.getZ() - player.getZ()).normalize();
            return viewVec.dot(toJeff) > 0.82D;
        }
    }
}
