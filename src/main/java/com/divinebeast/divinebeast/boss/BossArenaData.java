package com.divinebeast.divinebeast.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * 每个维度一份的 boss 竞技场记录：选址坐标、是否已召唤过。
 *
 * <p>用 {@link SavedData}（存进存档的 {@code data/divinebeast_boss_arena.dat}），
 * 因此"每个维度只自动生成一次、被击杀后不再重生"这条能跨存档重载保持。
 */
public class BossArenaData extends SavedData {

    private static final String DATA_NAME = "divinebeast_boss_arena";

    private boolean chosen;
    private int siteX;
    private int siteZ;
    private boolean spawned;
    /** boss 落地的脚部 Y（施工时记录，重生时复用） */
    private double arenaY = Double.NaN;
    /** 被击败后"重新凝聚"的游戏刻（-1 = 当前没有待重生） */
    private long respawnAt = -1L;
    /** 累积的觉醒层数（跨重生保留，越打越强） */
    private int awakenings;
    /** 是否已经"首次被击败"→ 之后重生出来的 boss 进入交易形态（免疫伤害、不攻击、只能交易） */
    private boolean pacified;
    /**
     * 召唤流程阶段：
     * <pre>
     *   0 = 还没选场地
     *   1 = 已选场地（玩家靠近时投放末影水晶）
     *   2 = 末影水晶已投放（等玩家打碎）
     *   3 = 仪式进行中（法阵 / 清场 / 浇注 / 光柱 / 消散）
     *   4 = 完成（竞技场与 boss 就位，进入常规维护）
     * </pre>
     */
    private int phase;
    /** 末影水晶的 UUID（区块卸载 / 存档重载后靠它找回；空 = 没有水晶） */
    private java.util.UUID crystalUuid;
    /** 末影水晶的 Y（法阵与光柱的基准高度） */
    private double crystalY = Double.NaN;
    /** 本世界是否显式设置过竞技场自动逻辑开关（false = 跟随配置文件默认值） */
    private boolean autoSet;
    /** 显式设置时：是否启用竞技场自动逻辑（默认关闭，使用传送器时自动开启） */
    private boolean autoEnabled;
    /** 本世界是否已经完成"开局初始化"：选址 + 基岩平台 + 末影水晶（每个维度一次） */
    private boolean bootstrapped;

    public BossArenaData() {
    }

    public static BossArenaData load(CompoundTag tag) {
        BossArenaData data = new BossArenaData();
        data.chosen = tag.getBoolean("Chosen");
        data.siteX = tag.getInt("SiteX");
        data.siteZ = tag.getInt("SiteZ");
        data.spawned = tag.getBoolean("Spawned");
        data.arenaY = tag.contains("ArenaY") ? tag.getDouble("ArenaY") : Double.NaN;
        data.respawnAt = tag.contains("RespawnAt") ? tag.getLong("RespawnAt") : -1L;
        data.awakenings = tag.getInt("Awakenings");
        data.pacified = tag.getBoolean("Pacified");
        data.phase = tag.getInt("Phase");
        data.autoSet = tag.getBoolean("AutoSet");
        data.autoEnabled = tag.getBoolean("AutoEnabled");
        data.bootstrapped = tag.getBoolean("Bootstrapped");
        if (tag.hasUUID("Crystal")) {
            data.crystalUuid = tag.getUUID("Crystal");
        }
        if (tag.contains("CrystalY")) {
            data.crystalY = tag.getDouble("CrystalY");
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Chosen", this.chosen);
        tag.putInt("SiteX", this.siteX);
        tag.putInt("SiteZ", this.siteZ);
        tag.putBoolean("Spawned", this.spawned);
        if (!Double.isNaN(this.arenaY)) {
            tag.putDouble("ArenaY", this.arenaY);
        }
        tag.putLong("RespawnAt", this.respawnAt);
        tag.putInt("Awakenings", this.awakenings);
        tag.putBoolean("Pacified", this.pacified);
        tag.putInt("Phase", this.phase);
        tag.putBoolean("AutoSet", this.autoSet);
        tag.putBoolean("AutoEnabled", this.autoEnabled);
        tag.putBoolean("Bootstrapped", this.bootstrapped);
        if (this.crystalUuid != null) {
            tag.putUUID("Crystal", this.crystalUuid);
        }
        if (!Double.isNaN(this.crystalY)) {
            tag.putDouble("CrystalY", this.crystalY);
        }
        return tag;
    }

    public static BossArenaData of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(BossArenaData::load, BossArenaData::new, DATA_NAME);
    }

    public boolean isChosen() {
        return chosen;
    }

    public int siteX() {
        return siteX;
    }

    public int siteZ() {
        return siteZ;
    }

    public boolean isSpawned() {
        return spawned;
    }

    public void choose(int x, int z) {
        this.chosen = true;
        this.siteX = x;
        this.siteZ = z;
        this.setDirty();
    }

    public void setSpawned(boolean value) {
        this.spawned = value;
        this.setDirty();
    }

    public double arenaY() {
        return arenaY;
    }

    public void setArenaY(double value) {
        this.arenaY = value;
        this.setDirty();
    }

    public long respawnAt() {
        return respawnAt;
    }

    public void setRespawnAt(long value) {
        this.respawnAt = value;
        this.setDirty();
    }

    public int awakenings() {
        return awakenings;
    }

    public void setAwakenings(int value) {
        this.awakenings = value;
        this.setDirty();
    }

    /** 是否已进入"首次被击败后"的交易形态。 */
    public boolean pacified() {
        return pacified;
    }

    public void setPacified(boolean value) {
        this.pacified = value;
        this.setDirty();
    }

    /** 召唤流程阶段（见字段注释）。 */
    public int phase() {
        return phase;
    }

    public void setPhase(int value) {
        this.phase = value;
        this.setDirty();
    }

    /** 末影水晶的 UUID；没有水晶时为 null。 */
    public java.util.UUID crystalUuid() {
        return crystalUuid;
    }

    public double crystalY() {
        return crystalY;
    }

    public void setCrystal(java.util.UUID uuid, double y) {
        this.crystalUuid = uuid;
        this.crystalY = y;
        this.setDirty();
    }

    public void clearCrystal() {
        this.crystalUuid = null;
        this.setDirty();
    }

    /** 本世界是否显式设置过竞技场自动开关。 */
    public boolean hasAutoSetting() {
        return this.autoSet;
    }

    /** 显式设置的竞技场自动开关值（仅在 {@link #hasAutoSetting()} 为真时有意义）。 */
    public boolean isAutoEnabled() {
        return this.autoEnabled;
    }

    /** 显式设置竞技场自动开关（存入存档，跨重启保留）。 */
    public void setAutoEnabled(boolean value) {
        this.autoSet = true;
        this.autoEnabled = value;
        this.setDirty();
    }

    /** 本维度是否已完成开局初始化（选址 + 基岩平台 + 末影水晶）。 */
    public boolean bootstrapped() {
        return this.bootstrapped;
    }

    public void setBootstrapped(boolean value) {
        this.bootstrapped = value;
        this.setDirty();
    }
}
