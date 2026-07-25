package com.oj.ojcopilot.Controller;

import com.oj.ojcopilot.pojo.Tag;
import com.oj.ojcopilot.repository.TagRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/tag")
public class TagController {
    @Autowired
    private TagRepository tagRepository;

    @GetMapping("/list")
    public List<Map<String, Object>> listAll() {
        List<Tag> tags = tagRepository.findAllByOrderByCategoryAscNameAsc();
        // 按分类分组
        Map<String, List<Tag>> grouped = new LinkedHashMap<>();
        for (Tag tag : tags) {
            grouped.computeIfAbsent(tag.getCategory(), k -> new ArrayList<>()).add(tag);
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, List<Tag>> entry : grouped.entrySet()) {
            Map<String, Object> group = new HashMap<>();
            group.put("category", entry.getKey());
            group.put("tags", entry.getValue().stream().map(t -> {
                Map<String, Object> m = new HashMap<>();
                m.put("id", t.getId());
                m.put("name", t.getName());
                m.put("color", t.getColor());
                m.put("description", t.getDescription());
                return m;
            }).collect(Collectors.toList()));
            result.add(group);
        }
        return result;
    }

    @GetMapping("/all")
    public List<Map<String, Object>> allTagsFlat() {
        return tagRepository.findAllByOrderByCategoryAscNameAsc().stream().map(t -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", t.getId());
            m.put("name", t.getName());
            m.put("category", t.getCategory());
            m.put("color", t.getColor());
            m.put("description", t.getDescription());
            return m;
        }).collect(Collectors.toList());
    }
}
