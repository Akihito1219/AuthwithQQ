package com.qq.mc.auth.controller;

import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.PlayerInfoUpdateRequest;
import com.qq.mc.auth.dto.VerifyAndBindResponse;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.entity.PlayerBinding;
import com.qq.mc.auth.exception.BindingException;
import com.qq.mc.auth.service.BindingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
    public ResponseEntity<VerifyAndBindResponse> verifyAndBind(@Valid @RequestBody VerifyRequest request) {
        try {
            bindingService.verifyAndBind(request);
            
            // 绑定成功 (200 OK)
            VerifyAndBindResponse successResponse = VerifyAndBindResponse.builder()
                    .success(true)
                    .build();
            return ResponseEntity.ok(successResponse);
            
        } catch (BindingException e) {
            // 绑定失败，返回对应的 HTTP 状态码和错误信息
            VerifyAndBindResponse errorResponse = VerifyAndBindResponse.builder()
                    .success(false)
                    .errorCode(e.getErrorCode())
                    .errorMessage(e.getMessage())
                    .build();
            return ResponseEntity.status(e.getHttpStatus()).body(errorResponse);
        }
    }
    /**
     * POST /api/updatePlayerInfo
     * QQ 机器人调用：更新玩家扩展信息。
     */
    @PostMapping("/updatePlayerInfo")
    public ResponseEntity<Void> updatePlayerInfo(@RequestBody PlayerInfoUpdateRequest request) {
        try {
            bindingService.updatePlayerInfo(request);
            return ResponseEntity.ok().build();
        } catch (BindingException e) {
            // 绑定失败，返回对应的 HTTP 状态码和错误信息
            return ResponseEntity.status(e.getHttpStatus()).build();
        }
    }

    /**
     * GET /api/getPlayerInfo?qqId=X&mcName=Y&name=Z&studentId=W
     * QQ 机器人调用：查询玩家的完整绑定记录和所有扩展信息。
     * 至少需要提供一个查询参数。
     */
    @GetMapping("/getPlayerInfo")
    public ResponseEntity<PlayerBinding> getPlayerInfo(
            @RequestParam(value = "qqId", required = false) String qqId,
            @RequestParam(value = "mcName", required = false) String mcName,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "studentId", required = false) Integer studentId) {
        
        // 检查是否至少提供了一个查询参数
        if ((qqId == null || qqId.isEmpty()) &&
            (mcName == null || mcName.isEmpty()) &&
            (name == null || name.isEmpty()) &&
            studentId == null) {
            
            // 抛出 INVALID_DATA 异常，由全局异常处理器处理
            throw BindingException.invalidData();
        }

        try {
            PlayerBinding binding = bindingService.getPlayerInfo(qqId, mcName, name, studentId);
            return ResponseEntity.ok(binding);
        } catch (BindingException e) {
            // 找不到记录，返回对应的 HTTP 状态码和错误信息
            throw e; // 抛出异常，由全局异常处理器处理
        }
    }
}