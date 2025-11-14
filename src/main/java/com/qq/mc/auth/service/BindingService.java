package com.qq.mc.auth.service;

import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.entity.BindingCode;
import com.qq.mc.auth.entity.PlayerBinding;
import com.qq.mc.auth.repository.BindingCodeRepository;
import com.qq.mc.auth.repository.PlayerBindingRepository;
import jakarta.transaction.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;
import java.util.Random;

@Service
public class BindingService {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    @Value("${auth.binding.expiry-minutes:5}")
    private int codeExpiryMinutes;

    @Value("${auth.binding.code-length:6}")
    private int codeLength;

    @Autowired
    private PlayerBindingRepository playerBindingRepository;

    @Autowired
    private BindingCodeRepository bindingCodeRepository;

    /**
     * 检查玩家绑定状态，如果未绑定则生成新的绑定码。
     * @param mcName MC 玩家名称
     * @return 绑定状态响应
     */
    @Transactional
    public BindingStatusResponse getBindingStatus(String mcName) {
        // 1. 检查永久绑定表
        Optional<PlayerBinding> existingBinding = playerBindingRepository.findById(mcName);

        if (existingBinding.isPresent()) {
            return BindingStatusResponse.builder()
                    .isBound(true)
                    .build();
        }

        // 2. 如果未绑定，检查是否存在未过期的临时绑定码
        Optional<BindingCode> existingCodeOpt = bindingCodeRepository.findByMcName(mcName);
        
        if (existingCodeOpt.isPresent()) {
            BindingCode existingCode = existingCodeOpt.get();
            
            // 检查是否过期
            if (existingCode.getExpiresAt().isAfter(LocalDateTime.now())) {
                // 码未过期，直接返回
                return BindingStatusResponse.builder()
                        .isBound(false)
                        .bindingCode(existingCode.getCode())
                        .expiresAt(existingCode.getExpiresAt().format(FORMATTER))
                        .build();
            } else {
                // 码已过期，删除旧码
                bindingCodeRepository.delete(existingCode);
            }
        }

        // 3. 生成并存储新的 5 分钟有效的 code
        String code = generateUniqueCode();
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(codeExpiryMinutes);

        BindingCode newCode = new BindingCode(null, code, mcName, expiresAt);
        bindingCodeRepository.save(newCode);

        // 4. 返回 JSON 响应
        return BindingStatusResponse.builder()
                .isBound(false)
                .bindingCode(code)
                .expiresAt(expiresAt.format(FORMATTER))
                .build();
    }

    /**
     * 验证绑定码并完成绑定。
     * @param request 包含 code 和 qqId 的请求
     * @return 绑定是否成功
     */
    @Transactional
    public boolean verifyAndBind(VerifyRequest request) {
        Optional<BindingCode> codeOpt = bindingCodeRepository.findByCode(request.getCode());

        if (codeOpt.isEmpty()) {
            // 绑定码不存在
            return false;
        }

        BindingCode bindingCode = codeOpt.get();

        // 2. 验证 code 是否有效/过期
        if (bindingCode.getExpiresAt().isBefore(LocalDateTime.now())) {
            // 绑定码已过期，删除它
            bindingCodeRepository.delete(bindingCode);
            return false;
        }

        String mcName = bindingCode.getMcName();

        // 检查 QQ ID 是否已被绑定
        if (playerBindingRepository.findByQqId(request.getQqId()).isPresent()) {
            // QQ ID 已绑定，删除临时码并返回失败
            bindingCodeRepository.delete(bindingCode);
            return false;
        }

        // 3. 成功后，将 mcName 和 qqId 写入永久绑定表
        PlayerBinding newBinding = new PlayerBinding(mcName, request.getQqId(), LocalDateTime.now());
        playerBindingRepository.save(newBinding);

        // 清除临时绑定码
        bindingCodeRepository.delete(bindingCode);

        // 4. 移除服务器通知 (改为轮询模式)

        return true;
    }

    /**
     * 生成一个唯一的数字绑定码。
     * 考虑到 H2 是嵌入式数据库，且绑定码有效期短，简单生成即可。
     */
    private String generateUniqueCode() {
        Random random = new Random();
        String code;
        int min = (int) Math.pow(10, codeLength - 1);
        int max = (int) Math.pow(10, codeLength) - 1;

        // 确保 codeLength 至少为 1
        if (codeLength < 1) {
            throw new IllegalStateException("Binding code length must be at least 1.");
        }

        do {
            // 生成 min 到 max 之间的数字
            int randomInt = random.nextInt(max - min + 1) + min;
            code = String.format("%0" + codeLength + "d", randomInt);
        } while (bindingCodeRepository.findByCode(code).isPresent()); // 确保唯一性

        return code;
    }
}