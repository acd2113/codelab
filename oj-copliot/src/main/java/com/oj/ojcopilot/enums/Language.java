package com.oj.ojcopilot.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Language {
    JAVA("java"),
    CPP("cpp"),
    PYTHON("python"),
    C("c"),
    GO("go");

    private final String dbValue;

    Language(String dbValue) {
        this.dbValue = dbValue;
    }

    @JsonValue
    public String getDbValue() {
        return dbValue;
    }

    @JsonCreator
    public static Language fromDbValue(String dbValue) {
        for (Language lang : values()) {
            if (lang.dbValue.equals(dbValue)) return lang;
        }
        throw new IllegalArgumentException("Unknown language: " + dbValue);
    }
}
