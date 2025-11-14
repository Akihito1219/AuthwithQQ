package com.qq.mc.auth.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

@Service
public class ServerNotificationService {

    private static final Logger log = LoggerFactory.getLogger(ServerNotificationService.class);
    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${server.notification.url}")
    private String notificationUrl;

    /**
     * 异步通知 MC 服务器绑定成功，发送执行命令的指令。
     * @param mcName 绑定的 MC 玩家名称
     */
    @Async
    public void notifyBindingSuccess(String mcName) {
        log.info("Attempting to notify MC server for successful binding of MC: {}", mcName);

        // 构造发送给 MC 服务器的命令数据
        // 假设 MC 服务器的 WebHook 接收一个 JSON 对象，包含要执行的命令
        String command = String.format("/qqbindsuccess %s", mcName);
        Map<String, String> payload = new HashMap<>();
        payload.put("command", command);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<Map<String, String>> request = new HttpEntity<>(payload, headers);

        try {
            // 发送异步 POST 请求
            restTemplate.postForEntity(notificationUrl, request, String.class);
            log.info("Successfully sent notification to MC server for MC: {}", mcName);
        } catch (Exception e) {
            log.error("Failed to notify MC server at {}. Error: {}", notificationUrl, e.getMessage());
        }
    }
}