package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.SysConfig;
import com.oj.ojcopilot.repository.SysConfigRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ContentFilterService {

    @Autowired
    private SysConfigRepository sysConfigRepository;

    /**
     * 检查文本中是否包含屏蔽词（大小写不敏感）。
     * @param texts 待检查的文本（title, content 等）
     * @return 命中的第一个屏蔽词原文，无命中返回 null
     */
    public String findBannedWord(String... texts) {
        List<String> words = loadBannedWords();
        if (words.isEmpty()) return null;
        for (String text : texts) {
            if (text == null || text.isEmpty()) continue;
            String lower = text.toLowerCase();
            for (String word : words) {
                if (lower.contains(word.toLowerCase())) {
                    return word;
                }
            }
        }
        return null;
    }

    @Cacheable(value = "bannedWords", key = "'list'")
    public List<String> loadBannedWords() {
        Optional<SysConfig> config = sysConfigRepository.findByConfigKey("bannedWords");
        if (config.isPresent() && config.get().getConfigValue() != null) {
            String raw = config.get().getConfigValue().trim();
            if (!raw.isEmpty()) {
                return Arrays.stream(raw.split("[,\n]"))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList());
            }
        }
        return Collections.emptyList();
    }

    @CacheEvict(value = "bannedWords", allEntries = true)
    public void clearCache() {}
}
