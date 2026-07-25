package com.oj.ojcopilot.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 判题模式枚举
 * STANDARD: 精确字符串比对（默认，向后兼容）
 * SPJ: Special Judge，自定义判题程序（支持多解/浮点容差等）
 */
public enum JudgeMode {
    STANDARD("standard"),
    SPJ("spj");

    private final String dbValue;

    JudgeMode(String dbValue) {
        this.dbValue = dbValue;
    }

    @JsonValue
    public String getDbValue() {
        return dbValue;
    }

    @JsonCreator
    public static JudgeMode fromDbValue(String dbValue) {
        for (JudgeMode mode : values()) {
            if (mode.dbValue.equals(dbValue)) return mode;
        }
        throw new IllegalArgumentException("Unknown judge mode: " + dbValue);
    }
}
