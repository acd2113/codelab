package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.pojo.User;

public interface UserService {
    public String register(String account, String password, String confirmPassword, String email, String phone, String code);
    User login(String account, String password, String ip);
    /**
     * 密码强度校验。返回null表示通过，否则返回错误提示信息。
     * 规则：至少8位，必须包含字母和数字。
     */
    public String validatePassword(String password);
}
