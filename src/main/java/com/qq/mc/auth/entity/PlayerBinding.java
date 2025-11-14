package com.qq.mc.auth.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.time.LocalDateTime;

/**
 * 永久绑定记录
 */
@Entity
@Table(name = "player_binding")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlayerBinding {

    /**
     * MC 玩家名称 (主键)
     */
    @Id
    private String mcName;

    /**
     * QQ ID
     */
    private String qqId;

    /**
     * 绑定日期
     */
    private LocalDateTime bindDate;
}