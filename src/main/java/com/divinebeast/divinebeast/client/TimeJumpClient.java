package com.divinebeast.divinebeast.client;

import net.minecraft.client.Minecraft;

/** 时间核心的客户端入口：打开时间跳跃界面。 */
public final class TimeJumpClient {

    private TimeJumpClient() {
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.setScreen(new TimeJumpScreen());
        }
    }
}
