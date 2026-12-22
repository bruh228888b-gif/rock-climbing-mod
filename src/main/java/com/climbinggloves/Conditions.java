package com.climbinggloves;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Насколько быстро устаёт рука на этой поверхности и в эту погоду. */
public class Conditions {
    public record Result(float multiplier, String label) { }

    public static Result check(Level level, BlockHitResult hit, GloveType glove) {
        BlockPos pos = hit.getBlockPos();
        BlockPos air = pos.relative(hit.getDirection());
        BlockState state = level.getBlockState(pos);
        float m = 1.0f;
        String label = "";

        if (state.is(ClimbingGloves.PITON.get())) return new Result(0.25f, "piton");
        if (state.is(BlockTags.ICE)) { m *= glove.ice; label = "ice"; }
        else if (state.is(BlockTags.SNOW)) { m *= 1.5f; label = "snow"; }
        else if (state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.MUD) || state.is(Blocks.SLIME_BLOCK)) { m *= 1.6f; label = "slippery"; }
        else if (state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL)) { m *= 1.8f; label = "loose"; }
        else if (state.is(BlockTags.LEAVES)) { m *= 1.4f; label = "leaves"; }
        else if (state.is(BlockTags.LOGS) || state.is(BlockTags.PLANKS)) { m *= 0.8f; label = "wood"; }

        Biome biome = level.getBiome(air).value();
        boolean cold = biome.coldEnoughToSnow(air);
        boolean snowfall = cold && level.isRaining() && level.canSeeSky(air);

        if (level.isRainingAt(air)) { m *= glove.rain; label = "rain"; }
        if (snowfall) { m *= 1.3f * glove.cold; label = "blizzard"; }
        else if (cold) { m *= glove.cold; if (label.isEmpty()) label = "cold"; }
        if (level.dimensionType().ultraWarm() || biome.getBaseTemperature() >= 1.5f) {
            m *= glove.heat;
            if (label.isEmpty()) label = "heat";
        }
        return new Result(m, label);
    }

    /** Сила ветра: на высоте и под открытым небом, в грозу сильнее. */
    public static double wind(Level level, BlockPos pos) {
        if (!level.canSeeSky(pos)) return 0;
        double w = 0;
        if (pos.getY() > 100) w += Math.min(0.04, (pos.getY() - 100) * 0.0004);
        if (level.isThundering()) w += 0.04;
        return w;
    }
}
