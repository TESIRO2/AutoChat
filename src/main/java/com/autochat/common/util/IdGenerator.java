package com.autochat.common.util;

import java.util.UUID;

/**
 * ID 生成器
 */
public final class IdGenerator {

    private IdGenerator() {}

    /** 生成 UUID（去除横线） */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 生成标准 UUID */
    public static String standardUuid() {
        return UUID.randomUUID().toString();
    }
}
