package me.srrapero720.waterframes.common.item.data;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Where a remote control points: a block position in a named dimension, kept in the tag of its stack. */
public record RemoteData(String dimension, int x, int y, int z) {
    // TAG KEYS OF EVERY REMOTE EVER BOUND ON THIS MINECRAFT VERSION; THE POSITION IS AN INT ARRAY OF THREE
    private static final String DIMENSION = "dimension";
    private static final String POSITION = "position";

    public RemoteData(final Level level, final BlockPos pos) {
        this(level.dimension().location().toString(), pos.getX(), pos.getY(), pos.getZ());
    }

    /** Reads the binding a stack carries, null when it carries none. */
    public static RemoteData read(final ItemStack stack) {
        final CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(DIMENSION, Tag.TAG_STRING)) return null;
        final int[] position = tag.getIntArray(POSITION);
        return position.length == 3 ? new RemoteData(tag.getString(DIMENSION), position[0], position[1], position[2]) : null;
    }

    /** Removes the binding of a stack; a tag left empty goes away with it, so unbound remotes stack again. */
    public static void clear(final ItemStack stack) {
        stack.removeTagKey(DIMENSION);
        stack.removeTagKey(POSITION);
    }

    /** Writes this binding on a stack. */
    public void write(final ItemStack stack) {
        final CompoundTag tag = stack.getOrCreateTag();
        tag.putString(DIMENSION, this.dimension);
        tag.putIntArray(POSITION, new int[] { this.x, this.y, this.z });
    }

    public BlockPos pos() {
        return new BlockPos(this.x, this.y, this.z);
    }

    /** Whether this binding points at that very block of that very level. */
    public boolean matches(final Level level, final BlockPos pos) {
        return this.x == pos.getX() && this.y == pos.getY() && this.z == pos.getZ()
                && this.dimension.equals(level.dimension().location().toString());
    }
}
