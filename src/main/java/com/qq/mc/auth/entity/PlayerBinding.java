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
    public PlayerBinding(String mcName, String qqId, LocalDateTime bindDate) {
        this.mcName = mcName;
        this.qqId = qqId;
        this.bindDate = bindDate;
    }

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

    /**
     * QQ 昵称
     */
    private String qqNickname;

    /**
     * 学号 (整数型)
     */
    private Integer studentId;

    /**
     * 姓名
     */
    private String name;

    /**
     * 学校
     */
    private String school;

    /**
     * 年级
     */
    private String grade;

    /**
     * 学院
     */
    private String college;

    /**
     * 专业
     */
    private String major;

    /**
     * 是否是成员 (布尔值)
     */
    private Boolean isMember;

    /**
     * 职位
     */
    private String position;
}