package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.Resource;
import java.util.List;
import java.util.Map;

public interface ResourceService {
    Resource createResource(Resource resource);
    Resource updateResource(Integer id, Resource updated);
    void deleteResource(Integer id);
    Resource findById(Integer id);
    Map<String, Object> listResources(Integer page, Integer size, List<Integer> categoryIds, String sort, String tag);
    Map<String, Object> searchResources(String keyword, Integer page, Integer size);
    List<String> getTagCloud();
}
