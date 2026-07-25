package com.oj.ojcopilot.Service;

import com.oj.ojcopilot.utils.LogSanitizer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 短信发送服务 —— 当前为模拟实现，验证码打印到控制台（脱敏）。
 * 接入真实短信服务（阿里云/腾讯云）时只需替换此类即可。
 */
@Service
public class SmsService {

    private static final Logger logger = LoggerFactory.getLogger(SmsService.class);

    /**
     * 发送短信验证码。当前模拟：脱敏后打印到日志。
     * @param phone 手机号
     * @param code  验证码
     */
    public void sendVerificationCode(String phone, String code) {
        logger.info("[SMS] 验证码发送到手机: {}  验证码: ******", LogSanitizer.maskPhone(phone));
    }
}
