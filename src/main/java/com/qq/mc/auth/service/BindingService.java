package com.qq.mc.auth.service;

import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.PlayerInfoUpdateRequest;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.entity.BindingCode;
import com.qq.mc.auth.exception.BindingException;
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
     * @throws BindingException 如果绑定失败
     */
    @Transactional
    public void verifyAndBind(VerifyRequest request) throws BindingException {
        Optional<BindingCode> codeOpt = bindingCodeRepository.findByCode(request.getCode());

        if (codeOpt.isEmpty()) {
            // 绑定码不存在或已过期
            throw BindingException.invalidCode();
        }

        BindingCode bindingCode = codeOpt.get();

        // 2. 验证 code 是否有效/过期
        if (bindingCode.getExpiresAt().isBefore(LocalDateTime.now())) {
            // 绑定码已过期，删除它
            bindingCodeRepository.delete(bindingCode);
            throw BindingException.invalidCode();
        }

        String mcName = bindingCode.getMcName();

        // 检查 MC ID 是否已被永久绑定 (MCID_ALREADY_BOUND)
        if (playerBindingRepository.existsById(mcName)) {
            // MC ID 已绑定，删除临时码并抛出异常
            bindingCodeRepository.delete(bindingCode);
            throw BindingException.mcidAlreadyBound();
        }

        // 检查 QQ ID 是否已被永久绑定 (QQID_ALREADY_BOUND)
        if (playerBindingRepository.findByQqId(request.getQqId()).isPresent()) {
            // QQ ID 已绑定，删除临时码并抛出异常
            bindingCodeRepository.delete(bindingCode);
            throw BindingException.qqidAlreadyBound();
        }

        // 3. 成功后，将 mcName 和 qqId 写入永久绑定表
        PlayerBinding newBinding = new PlayerBinding(mcName, request.getQqId(), LocalDateTime.now());
        playerBindingRepository.save(newBinding);

        // 清除临时绑定码
        bindingCodeRepository.delete(bindingCode);

        // 4. 移除服务器通知 (改为轮询模式)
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

    /**
     * 管理功能：获取所有玩家绑定记录。
     * @return 所有 PlayerBinding 列表
     */
    public java.util.List<PlayerBinding> getAllBindings() {
        return playerBindingRepository.findAll();
    }

    /**
     * 管理功能：根据 MC 玩家名或 QQ ID 模糊搜索绑定记录。
     * @param query 搜索关键词
     * @return 匹配的 PlayerBinding 列表
     */
    public java.util.List<PlayerBinding> searchBindings(String query) {
        if (query == null || query.trim().isEmpty()) {
            return playerBindingRepository.findAll();
        }
        String searchParam = "%" + query.trim() + "%";
        return playerBindingRepository.searchAllStringFields(searchParam);
    }

    /**
     * 管理功能：添加单个绑定记录。
     * @param binding 包含所有字段的 PlayerBinding 对象
     * @return 添加是否成功
     */
    @Transactional
    public boolean addBinding(PlayerBinding binding) {
        String mcName = binding.getMcName();
        String qqId = binding.getQqId();

        if (playerBindingRepository.existsById(mcName) || playerBindingRepository.findByQqId(qqId).isPresent()) {
            return false; // MC Name 或 QQ ID 已存在
        }
        
        binding.setBindDate(LocalDateTime.now());
        playerBindingRepository.save(binding);
        return true;
    }

    /**
     * 管理功能：批量添加绑定记录。
     * @param bindings 待添加的 PlayerBinding 列表
     * @return 成功添加的数量
     */
    @Transactional
    public int batchAddBindings(java.util.List<PlayerBinding> bindings) {
        int successCount = 0;
        for (PlayerBinding binding : bindings) {
            // 检查冲突
            if (!playerBindingRepository.existsById(binding.getMcName()) && playerBindingRepository.findByQqId(binding.getQqId()).isEmpty()) {
                binding.setBindDate(LocalDateTime.now());
                playerBindingRepository.save(binding);
                successCount++;
            }
        }
        return successCount;
    }

    /**
     * 管理功能：根据 MC 玩家名称删除绑定记录（解绑）。
     * @param mcName MC 玩家名称
     */
    @Transactional
    public void deleteBinding(String mcName) {
        playerBindingRepository.deleteById(mcName);
    }

    /**
     * 管理功能：根据 MC 玩家名称获取绑定记录。
     * @param mcName MC 玩家名称
     * @return PlayerBinding 记录
     */
    public Optional<PlayerBinding> getBindingByMcName(String mcName) {
        return playerBindingRepository.findById(mcName);
    }

    /**
     * 管理功能：更新绑定记录，支持修改 MC 玩家名、QQ ID 和所有扩展字段。
     * 如果 oldMcName != newMcName，则删除旧记录并创建新记录。
     * @param oldMcName 旧的 MC 玩家名称 (主键)
     * @param updatedBinding 包含所有更新字段的 PlayerBinding 对象
     * @return 更新是否成功
     */
    @Transactional
    public boolean updateBindingFull(String oldMcName, PlayerBinding updatedBinding) {
        String newMcName = updatedBinding.getMcName();
        String newQqId = updatedBinding.getQqId();

        Optional<PlayerBinding> existingBindingOpt = playerBindingRepository.findById(oldMcName);
        
        if (existingBindingOpt.isEmpty()) {
            return false; // 旧记录不存在
        }
        
        PlayerBinding existingBinding = existingBindingOpt.get();

        // 1. 检查新的 QQ ID 是否已被其他玩家占用 (排除当前玩家)
        Optional<PlayerBinding> qqIdConflict = playerBindingRepository.findByQqId(newQqId);
        if (qqIdConflict.isPresent() && !qqIdConflict.get().getMcName().equals(oldMcName)) {
            return false; // QQ ID 冲突
        }

        // 2. 如果 MC Name 发生变化，检查新 MC Name 是否已被占用
        if (!oldMcName.equals(newMcName)) {
            if (playerBindingRepository.existsById(newMcName)) {
                return false; // 新 MC Name 冲突
            }
            // 删除旧记录
            playerBindingRepository.deleteById(oldMcName);
            
            // 插入新记录 (包含所有更新字段)
            updatedBinding.setBindDate(existingBinding.getBindDate()); // 保持原始绑定日期
            playerBindingRepository.save(updatedBinding);
        } else {
            // MC Name 没变，更新现有记录
            existingBinding.setQqId(newQqId);
            existingBinding.setQqNickname(updatedBinding.getQqNickname());
            existingBinding.setStudentId(updatedBinding.getStudentId());
            existingBinding.setName(updatedBinding.getName());
            existingBinding.setSchool(updatedBinding.getSchool());
            existingBinding.setGrade(updatedBinding.getGrade());
            existingBinding.setCollege(updatedBinding.getCollege());
            existingBinding.setMajor(updatedBinding.getMajor());
            existingBinding.setIsMember(updatedBinding.getIsMember());
            existingBinding.setPosition(updatedBinding.getPosition());
            
            playerBindingRepository.save(existingBinding);
        }
        
        return true;
    }

    /**
     * QQ Bot 专用：更新玩家扩展信息。
     * @param request 包含 qqId 和要更新的字段
     * @throws BindingException 如果 QQ ID 未绑定或数据无效
     */
    @Transactional
    public void updatePlayerInfo(PlayerInfoUpdateRequest request) throws BindingException {
        if (request.getQqId() == null || request.getQqId().isEmpty()) {
            throw BindingException.invalidData();
        }

        Optional<PlayerBinding> bindingOpt = playerBindingRepository.findByQqId(request.getQqId());
        PlayerBinding binding;

        if (bindingOpt.isPresent()) {
            // 1. 记录已存在，执行更新
            binding = bindingOpt.get();
        } else {
            // 2. 记录不存在，检查是否可以创建新记录 (需要 mcName)
            String mcName = request.getMcName();
            if (mcName == null || mcName.isEmpty()) {
                // 缺少 mcName，无法创建新记录，抛出未绑定异常
                throw BindingException.qqidNotBound();
            }

            // 3. 检查 mcName 是否已被占用 (防止冲突)
            if (playerBindingRepository.existsById(mcName)) {
                throw BindingException.mcidAlreadyBound();
            }

            // 4. 创建新记录
            binding = new PlayerBinding(mcName, request.getQqId(), LocalDateTime.now());
        }

        // 仅更新非空字段
        if (request.getQqNickname() != null) {
            binding.setQqNickname(request.getQqNickname());
        }
        if (request.getStudentId() != null) {
            binding.setStudentId(request.getStudentId());
        }
        if (request.getName() != null) {
            binding.setName(request.getName());
        }
        if (request.getSchool() != null) {
            binding.setSchool(request.getSchool());
        }
        if (request.getGrade() != null) {
            binding.setGrade(request.getGrade());
        }
        if (request.getCollege() != null) {
            binding.setCollege(request.getCollege());
        }
        if (request.getMajor() != null) {
            binding.setMajor(request.getMajor());
        }
        if (request.getIsMember() != null) {
            binding.setIsMember(request.getIsMember());
        }
        if (request.getPosition() != null) {
            binding.setPosition(request.getPosition());
        }

        playerBindingRepository.save(binding);
    }

    /**
     * QQ Bot 专用：查询玩家扩展信息。
     * @param qqId QQ ID
     * @param mcName MC 玩家名称
     * @param name 姓名
     * @param studentId 学号
     * @return PlayerBinding 记录
     * @throws BindingException 如果找不到记录
     */
    public PlayerBinding getPlayerInfo(String qqId, String mcName, String name, Integer studentId) throws BindingException {
        if (qqId != null && !qqId.isEmpty()) {
            return playerBindingRepository.findByQqId(qqId)
                    .orElseThrow(BindingException::qqidNotBound);
        }

        if (mcName != null && !mcName.isEmpty()) {
            return playerBindingRepository.findById(mcName)
                    .orElseThrow(BindingException::qqidNotBound); // 使用 qqidNotBound 统一表示找不到
        }

        if (name != null && !name.isEmpty()) {
            return playerBindingRepository.findByName(name)
                    .orElseThrow(BindingException::qqidNotBound);
        }

        if (studentId != null) {
            return playerBindingRepository.findByStudentId(studentId)
                    .orElseThrow(BindingException::qqidNotBound);
        }

        throw BindingException.invalidData();
    }
}