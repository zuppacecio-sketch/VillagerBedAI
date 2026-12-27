package it.openai.villagerbedai;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiTypeIds;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * Simple server-side behaviour: at night each villager returns to its HOME POI.
 * If the bed block disappears, the villager releases the old memory and claims
 * the nearest free bed POI in the current dimension.
 */
public final class VillagerBedAI implements ModInitializer {
    private static final int BED_SEARCH_RADIUS = 256;
    private static final int SEARCH_RETRY_TICKS = 40;
    private static final int HOME_CHECK_TICKS = 10;
    private static final int WALK_TARGET_REFRESH_TICKS = 20;
    private static final float WALK_SPEED = 0.75F;
    private static final int WALK_CLOSE_ENOUGH = 1;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_LEVEL_TICK.register(VillagerBedAI::onWorldTick);
    }

    private static void onWorldTick(ServerLevel level) {
        if (!isVillagerNight(level)) {
            return;
        }

        for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof Villager villager) || villager.isRemoved()) {
                continue;
            }

            tickVillager(level, villager);
        }
    }

    private static void tickVillager(ServerLevel level, Villager villager) {
        var brain = villager.getBrain();
        Optional<GlobalPos> homeMemory = brain.getMemory(MemoryModuleType.HOME);

        // Without a bed, the villager must not start a random stroll at night.
        if (homeMemory.isEmpty()) {
            stopNightWandering(villager);

            if (villager.tickCount % SEARCH_RETRY_TICKS == 0) {
                claimReplacementBed(level, villager);
            }
            return;
        }

        GlobalPos home = homeMemory.get();
        BlockPos bedPos = home.pos();

        // HOME is dimension-specific. A bed in another dimension cannot be reached.
        // If the chunk is not loaded, keep the target: do not mistake an unloaded
        // chunk for a destroyed bed or force-load chunks just for this mod.
        if (!home.dimension().equals(level.dimension()) || isLoadedBedMissing(level, bedPos)) {
            brain.eraseMemory(MemoryModuleType.HOME);
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            villager.getNavigation().stop();

            claimReplacementBed(level, villager);
            return;
        }

        // Let normal combat/panic AI take over when a real threat is present.
        // In ordinary night-time movement, the HOME target replaces wandering.
        if (villager.isSleeping() || villager.getTarget() != null) {
            return;
        }

        Optional<WalkTarget> currentWalkTarget = brain.getMemory(MemoryModuleType.WALK_TARGET);
        boolean alreadyHeadingHome = currentWalkTarget
                .map(target -> target.getTarget().currentBlockPosition().equals(bedPos))
                .orElse(false);

        // Replace a stray stroll target immediately. If pathfinding failed or
        // stopped, retry periodically instead of rebuilding the path every tick.
        if (!alreadyHeadingHome
                || (villager.getNavigation().isDone()
                && villager.tickCount % WALK_TARGET_REFRESH_TICKS == 0)) {
            brain.setMemory(
                    MemoryModuleType.WALK_TARGET,
                    new WalkTarget(bedPos, WALK_SPEED, WALK_CLOSE_ENOUGH)
            );
        }
    }

    private static boolean isVillagerNight(ServerLevel level) {
        long timeOfDay = Math.floorMod(level.getDayTime(), 24_000L);
        // Villagers' vanilla REST activity begins at 12,000 and ends at 23,000.
        return timeOfDay >= 12_000L && timeOfDay < 23_000L;
    }

    private static boolean isLoadedBedMissing(ServerLevel level, BlockPos bedPos) {
        if (!level.hasChunkAt(bedPos)) {
            return false;
        }

        BlockState state = level.getBlockState(bedPos);
        return !state.is(BlockTags.VILLAGERS_CAN_SLEEP_ON_BED);
    }

    private static void stopNightWandering(Villager villager) {
        villager.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villager.getNavigation().stop();
    }

    private static void claimReplacementBed(ServerLevel level, Villager villager) {
        Optional<BlockPos> replacement = level.getPoiManager().take(
                poiType -> poiType.is(PoiTypeIds.HOME),
                (poiType, pos) -> level.hasChunkAt(pos)
                        && level.getBlockState(pos).is(BlockTags.VILLAGERS_CAN_SLEEP_ON_BED),
                villager.blockPosition(),
                BED_SEARCH_RADIUS
        );

        if (replacement.isEmpty()) {
            stopNightWandering(villager);
            return;
        }

        BlockPos newBed = replacement.get();
        villager.getBrain().setMemory(
                MemoryModuleType.HOME,
                GlobalPos.of(level.dimension(), newBed)
        );
        villager.getBrain().setMemory(
                MemoryModuleType.WALK_TARGET,
                new WalkTarget(newBed, WALK_SPEED, WALK_CLOSE_ENOUGH)
        );
    }
}
