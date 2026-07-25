package com.oj.ojcopilot.pojo;

import java.util.HashMap;
import java.util.Map;

public class ApiResponse {

    private ApiResponse() {}

    public static Map<String, Object> success() {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", true);
        return r;
    }

    public static Map<String, Object> success(Object data) {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", true);
        r.put("data", data);
        return r;
    }

    public static Map<String, Object> success(String key, Object value) {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", true);
        r.put(key, value);
        return r;
    }

    public static Map<String, Object> error(String msg) {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", false);
        r.put("msg", msg);
        return r;
    }

    public static Map<String, Object> error(int code, String msg) {
        Map<String, Object> r = new HashMap<>();
        r.put("ok", false);
        r.put("code", code);
        r.put("msg", msg);
        return r;
    }

}
