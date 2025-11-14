package com.qq.mc.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 临时绑定码 (5分钟有效期)
 */
@Entity
@Table(name = "binding_code")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BindingCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 6位数字绑定码
     */
    private String code;

    /**
     * MC 玩家名称
     */
    private String mcName;

    /**
     * 过期时间
     */
    private LocalDateTime expiresAt;
}