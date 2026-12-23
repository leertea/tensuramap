package com.tensuraworld.worldgen;

import com.tensuraworld.landmark.Blk;
import com.tensuraworld.landmark.Sink;
import com.tensuraworld.landmark.Stair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;

/** Writes landmark blocks into a world generation region, restricted to one chunk. */
final class McSink implements Sink {
    private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final WorldGenLevel level;
    private final int minX;
    private final int maxX;
    private final int minZ;
    private final int maxZ;
    private final int minY;
    private final int maxY;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    McSink(WorldGenLevel level, int minX, int maxX, int minZ, int maxZ) {
        this.level = level;
        this.minX = minX;
        this.maxX = maxX;
        this.minZ = minZ;
        this.maxZ = maxZ;
        this.minY = level.getMinBuildHeight();
        this.maxY = level.getMaxBuildHeight() - 1;
    }

    @Override
    public boolean inside(int x, int z) {
        return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
    }

    private void place(int x, int y, int z, BlockState state) {
        if (!inside(x, z) || y < minY || y > maxY) {
            return;
        }
        pos.set(x, y, z);
        if (state.isAir() && level.getBlockState(pos).isAir()) {
            return;
        }
        level.setBlock(pos, state, 2);
    }

    @Override
    public void set(int x, int y, int z, Blk b) {
        place(x, y, z, state(b));
    }

    @Override
    public void stairs(int x, int y, int z, Stair s, int facing, boolean top) {
        BlockState st;
        switch (s) {
            case OAK:
                st = Blocks.OAK_STAIRS.defaultBlockState();
                break;
            case SPRUCE:
                st = Blocks.SPRUCE_STAIRS.defaultBlockState();
                break;
            case DARK_OAK:
                st = Blocks.DARK_OAK_STAIRS.defaultBlockState();
                break;
            case COBBLESTONE:
                st = Blocks.COBBLESTONE_STAIRS.defaultBlockState();
                break;
            case STONE_BRICK:
                st = Blocks.STONE_BRICK_STAIRS.defaultBlockState();
                break;
            case DEEPSLATE_BRICK:
                st = Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState();
                break;
            default:
                st = Blocks.BRICK_STAIRS.defaultBlockState();
                break;
        }
        st = st.setValue(StairBlock.FACING, DIRS[facing & 3]).setValue(StairBlock.HALF, top ? Half.TOP : Half.BOTTOM);
        place(x, y, z, st);
    }

    @Override
    public void ladder(int x, int y, int z, int facing) {
        place(x, y, z, Blocks.LADDER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, DIRS[facing & 3]));
    }

    @Override
    public void hangingLantern(int x, int y, int z, boolean soul) {
        BlockState lantern = (soul ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState()
                .setValue(BlockStateProperties.HANGING, true);
        place(x, y, z, lantern);
        place(x, y + 1, z, Blocks.CHAIN.defaultBlockState());
    }

    private static BlockState state(Blk b) {
        switch (b) {
            case STONE:
                return Blocks.STONE.defaultBlockState();
            case COBBLESTONE:
                return Blocks.COBBLESTONE.defaultBlockState();
            case MOSSY_COBBLESTONE:
                return Blocks.MOSSY_COBBLESTONE.defaultBlockState();
            case STONE_BRICKS:
                return Blocks.STONE_BRICKS.defaultBlockState();
            case MOSSY_STONE_BRICKS:
                return Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
            case CRACKED_STONE_BRICKS:
                return Blocks.CRACKED_STONE_BRICKS.defaultBlockState();
            case CHISELED_STONE_BRICKS:
                return Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
            case SMOOTH_STONE:
                return Blocks.SMOOTH_STONE.defaultBlockState();
            case POLISHED_ANDESITE:
                return Blocks.POLISHED_ANDESITE.defaultBlockState();
            case DEEPSLATE_BRICKS:
                return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            case DEEPSLATE_TILES:
                return Blocks.DEEPSLATE_TILES.defaultBlockState();
            case POLISHED_DEEPSLATE:
                return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
            case COBBLED_DEEPSLATE:
                return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
            case BRICKS:
                return Blocks.BRICKS.defaultBlockState();
            case OAK_PLANKS:
                return Blocks.OAK_PLANKS.defaultBlockState();
            case OAK_LOG:
                return Blocks.OAK_LOG.defaultBlockState();
            case SPRUCE_PLANKS:
                return Blocks.SPRUCE_PLANKS.defaultBlockState();
            case SPRUCE_LOG:
                return Blocks.SPRUCE_LOG.defaultBlockState();
            case DARK_OAK_PLANKS:
                return Blocks.DARK_OAK_PLANKS.defaultBlockState();
            case DARK_OAK_LOG:
                return Blocks.DARK_OAK_LOG.defaultBlockState();
            case BIRCH_PLANKS:
                return Blocks.BIRCH_PLANKS.defaultBlockState();
            case OAK_LEAVES:
                return Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            case AZALEA_LEAVES:
                return Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            case GLASS:
                return Blocks.GLASS.defaultBlockState();
            case PURPLE_GLASS:
                return Blocks.PURPLE_STAINED_GLASS.defaultBlockState();
            case IRON_BARS:
                return Blocks.IRON_BARS.defaultBlockState();
            case LANTERN:
                return Blocks.LANTERN.defaultBlockState();
            case SOUL_LANTERN:
                return Blocks.SOUL_LANTERN.defaultBlockState();
            case TORCH:
                return Blocks.TORCH.defaultBlockState();
            case CHAIN:
                return Blocks.CHAIN.defaultBlockState();
            case OBSIDIAN:
                return Blocks.OBSIDIAN.defaultBlockState();
            case CRYING_OBSIDIAN:
                return Blocks.CRYING_OBSIDIAN.defaultBlockState();
            case GRAVEL:
                return Blocks.GRAVEL.defaultBlockState();
            case DIRT_PATH:
                return Blocks.DIRT_PATH.defaultBlockState();
            case COARSE_DIRT:
                return Blocks.COARSE_DIRT.defaultBlockState();
            case GLOWSTONE:
                return Blocks.GLOWSTONE.defaultBlockState();
            case SEA_LANTERN:
                return Blocks.SEA_LANTERN.defaultBlockState();
            case AMETHYST:
                return Blocks.AMETHYST_BLOCK.defaultBlockState();
            case FURNACE:
                return Blocks.FURNACE.defaultBlockState();
            case BLAST_FURNACE:
                return Blocks.BLAST_FURNACE.defaultBlockState();
            case ANVIL:
                return Blocks.ANVIL.defaultBlockState();
            case SMITHING_TABLE:
                return Blocks.SMITHING_TABLE.defaultBlockState();
            case GRINDSTONE:
                return Blocks.GRINDSTONE.defaultBlockState();
            case CRAFTING_TABLE:
                return Blocks.CRAFTING_TABLE.defaultBlockState();
            case BARREL:
                return Blocks.BARREL.defaultBlockState();
            default:
                return Blocks.AIR.defaultBlockState();
        }
    }
}
