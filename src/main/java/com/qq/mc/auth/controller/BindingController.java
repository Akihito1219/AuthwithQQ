package com.qq.mc.auth.controller;

import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.service.BindingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class BindingController {

    @Autowired
    private BindingService bindingService;

    /**
     * GET /api/getBindingStatus?mcid=X
     * MC 插件调用：检查永久绑定状态，如果未绑定则生成临时绑定码。
     */
    @GetMapping("/getBindingStatus")
    public ResponseEntity<BindingStatusResponse> getBindingStatus(@RequestParam("mcid") String mcId) {
        if (mcId == null || mcId.trim().isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        BindingStatusResponse response = bindingService.getBindingStatus(mcId);
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/verifyAndBind
     * QQ 机器人调用：验证绑定码并完成绑定。
     */
    @PostMapping("/verifyAndBind")
    public ResponseEntity<Map<String, Boolean>> verifyAndBind(@Valid @RequestBody VerifyRequest request) {
        boolean success = bindingService.verifyAndBind(request);

        if (success) {
            return ResponseEntity.ok(Collections.singletonMap("success", true));
        } else {
            // 绑定失败可能是因为 code 过期、不存在或 QQ ID 已绑定
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Collections.singletonMap("success", false));
        }
    }
}