package com.divinebeast.divinebeast.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** 第 6 批：世界纪元状态（0 大宇宙 / 1 后大宇宙 / 2 新大宇宙 / 3 毁灭），存于主世界。 */
public class EraData extends SavedData {

    public static final int MAX_ERA = 3;
    public static final String DATA_NAME = "divinebeast_era";

    private int era;
    private int progress;

    public static EraData get(ServerLevel anyLevel) {
        ServerLevel overworld = anyLevel.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(EraData::load, EraData::new, DATA_NAME);
    }

    private static EraData load(CompoundTag tag) {
        EraData data = new EraData();
        data.era = Math.max(0, Math.min(MAX_ERA, tag.getInt("era")));
        data.progress = Math.max(0, tag.getInt("progress"));
        return data;
    }

    public int era() {
        return this.era;
    }

    public int progress() {
        return this.progress;
    }

    /** 献祭一页纪元残页，返回是否因此进阶了纪元。 */
    public boolean advance() {
        if (this.era >= MAX_ERA) {
            return false;
        }
        this.progress++;
        if (this.progress >= 5) {
            this.progress = 0;
            this.era++;
            setDirty();
            return true;
        }
        setDirty();
        return false;
    }

    /** 时间跳跃：纪元进度回退一步（可从当前纪元退回上一纪元末尾）。 */
    public boolean regress() {
        if (this.progress > 0) {
            this.progress--;
            setDirty();
            return true;
        }
        if (this.era > 0) {
            this.era--;
            this.progress = 4;
            setDirty();
            return true;
        }
        return false;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("era", this.era);
        tag.putInt("progress", this.progress);
        return tag;
    }
}
