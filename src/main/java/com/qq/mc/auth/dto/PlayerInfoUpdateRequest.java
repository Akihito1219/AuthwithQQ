package com.qq.mc.auth.dto;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * QQ Bot 更新玩家扩展信息请求体
 */
@Data
@NoArgsConstructor
public class PlayerInfoUpdateRequest {

    /**
     * QQ ID (用于定位玩家)
     */
    private String qqId;

    /**
     * MC 玩家名称 (用于在未绑定时创建记录)
     */
    private String mcName;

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