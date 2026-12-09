package com.divinebeast.divinebeast.client;

import java.util.HashMap;
import java.util.Map;

/**
 * 客户端：缓存三个 boss 的场地坐标（由 {@code ArenaInfoMessage} 更新），供罗盘 HUD 使用。
 *
 * <p>键是 {@code DivineBoss.Kind} 的序数（0 = 我 / 1 = 兽 / 2 = 祂）。
 */
public final class ClientArenaInfo {

    /** 一份场地信息：是否已选定、所在维度、坐标。 */
    public record Site(boolean chosen, String dimension, int x, int z) {
    }

    private static final Map<Integer, Site> SITES = new HashMap<>();

    private ClientArenaInfo() {
    }

    public static void accept(int kind, boolean chosen, String dimension, int x, int z) {
        SITES.put(kind, new Site(chosen, dimension, x, z));
    }

    /** 该 boss 的场地信息；服务端还没推送过则返回 null。 */
    public static Site site(int kind) {
        return SITES.get(kind);
    }

    public static void clear() {
        SITES.clear();
    }
}
