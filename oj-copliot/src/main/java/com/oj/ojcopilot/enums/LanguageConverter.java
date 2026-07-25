package com.oj.ojcopilot.enums;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = false)
public class LanguageConverter implements AttributeConverter<Language, String> {

    @Override
    public String convertToDatabaseColumn(Language language) {
        return language == null ? null : language.getDbValue();
    }

    @Override
    public Language convertToEntityAttribute(String dbValue) {
        if (dbValue == null) return null;
        return Language.fromDbValue(dbValue);
    }
}
