package com.qq.mc.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.context.annotation.ComponentScan;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SpringBootApplication
@EnableAsync
@ComponentScan("com.qq.mc.auth")
public class AuthwithQqApplication {

    private static final Logger log = LoggerFactory.getLogger(AuthwithQqApplication.class);
    private static final String CONFIG_PATH = "config/application.yml";
    private static final String DEFAULT_CONFIG_CONTENT = """
server:
  port: 8081

spring:
  datasource:
    url: jdbc:h2:file:./data/mc_qq_binding
  h2:
    console:
      enabled: true
      path: /h2-console
  security:
    user:
      name: admin
      password: adminpass
      roles: ADMIN

auth:
  binding:
    expiry-minutes: 5
    code-length: 6
""";

    public static void main(String[] args) {
        ensureExternalConfigFileExists();
        SpringApplication.run(AuthwithQqApplication.class, args);
    }

    /**
     * 检查外部配置文件 config/application.yml 是否存在，如果不存在则创建。
     */
    private static void ensureExternalConfigFileExists() {
        Path configFilePath = Paths.get(CONFIG_PATH);
        File configFile = configFilePath.toFile();

        if (!configFile.exists()) {
            log.warn("External configuration file {} not found. Creating default file.", CONFIG_PATH);
            try {
                // 确保 config 目录存在
                Files.createDirectories(configFilePath.getParent());
                
                // 写入默认内容
                Files.writeString(configFilePath, DEFAULT_CONFIG_CONTENT);
                log.info("Default external configuration file created at {}. Please review and modify.", CONFIG_PATH);
            } catch (IOException e) {
                log.error("Failed to create default external configuration file at {}: {}", CONFIG_PATH, e.getMessage());
                // 即使创建失败，应用仍会尝试使用内部配置启动
            }
        } else {
            log.info("External configuration file {} found. Using it to override defaults.", CONFIG_PATH);
        }
    }
}