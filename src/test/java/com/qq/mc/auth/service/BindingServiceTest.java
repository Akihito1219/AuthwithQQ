package com.qq.mc.auth.service;

import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.entity.BindingCode;
import com.qq.mc.auth.entity.PlayerBinding;
import com.qq.mc.auth.exception.BindingException;
import com.qq.mc.auth.repository.BindingCodeRepository;
import com.qq.mc.auth.repository.PlayerBindingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class BindingServiceTest {

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String MC_NAME = "TestPlayer";
    private static final String QQ_ID = "123456789";
    private static final String TEST_CODE = "123456";

    @Mock
    private PlayerBindingRepository playerBindingRepository;

    @Mock
    private BindingCodeRepository bindingCodeRepository;

    @InjectMocks
    private BindingService bindingService;

    @BeforeEach
    void setUp() {
        // 使用反射设置 @Value 字段
        ReflectionTestUtils.setField(bindingService, "codeExpiryMinutes", 5);
        ReflectionTestUtils.setField(bindingService, "codeLength", 6);

        // 确保 generateUniqueCode 总是返回 TEST_CODE，除非我们明确模拟 findByCode
        // 第一次调用 findByCode(TEST_CODE) 返回 Optional.empty()
        lenient().when(bindingCodeRepository.findByCode(anyString())).thenReturn(Optional.empty());
    }

    // --- getBindingStatus Tests ---

    @Test
    void getBindingStatus_PlayerAlreadyBound() {
        // 模拟玩家已绑定
        PlayerBinding existingBinding = new PlayerBinding(MC_NAME, QQ_ID, LocalDateTime.now());
        when(playerBindingRepository.findById(MC_NAME)).thenReturn(Optional.of(existingBinding));

        BindingStatusResponse response = bindingService.getBindingStatus(MC_NAME);

        // 验证结果
        assertTrue(response.isBound());
        assertNull(response.getBindingCode());
        verify(playerBindingRepository, times(1)).findById(MC_NAME);
        verify(bindingCodeRepository, never()).deleteByMcName(anyString());
        verify(bindingCodeRepository, never()).save(any(BindingCode.class));
    }

    @Test
    void getBindingStatus_PlayerNotBound_NewCodeGenerated() {
        // 模拟玩家未绑定
        when(playerBindingRepository.findById(MC_NAME)).thenReturn(Optional.empty());
        // 模拟没有现有的临时码
        when(bindingCodeRepository.findByMcName(MC_NAME)).thenReturn(Optional.empty());

        BindingStatusResponse response = bindingService.getBindingStatus(MC_NAME);

        // 验证结果
        assertFalse(response.isBound());
        assertNotNull(response.getBindingCode());
        assertNotNull(response.getExpiresAt());

        // 验证存储库操作：应该只调用 save，不调用 deleteByMcName
        verify(bindingCodeRepository, never()).deleteByMcName(anyString());
        verify(bindingCodeRepository, times(1)).save(any(BindingCode.class));

        // 验证过期时间格式
        try {
            LocalDateTime.parse(response.getExpiresAt(), FORMATTER);
        } catch (Exception e) {
            fail("ExpiresAt format is incorrect: " + response.getExpiresAt());
        }
    }

    // --- verifyAndBind Tests ---

    @Test
    void verifyAndBind_CodeNotFound() {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        // 模拟绑定码不存在
        when(bindingCodeRepository.findByCode(TEST_CODE)).thenReturn(Optional.empty());

        // 验证结果：应抛出 INVALID_CODE 异常
        BindingException exception = assertThrows(BindingException.class, () -> bindingService.verifyAndBind(request));
        assertEquals("INVALID_CODE", exception.getErrorCode());
        verify(playerBindingRepository, never()).save(any(PlayerBinding.class));
    }

    @Test
    void verifyAndBind_CodeExpired() {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        // 模拟绑定码已过期
        BindingCode expiredCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().minusMinutes(1));
        when(bindingCodeRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(expiredCode));

        // 验证结果：应抛出 INVALID_CODE 异常
        BindingException exception = assertThrows(BindingException.class, () -> bindingService.verifyAndBind(request));
        assertEquals("INVALID_CODE", exception.getErrorCode());
        // 验证过期码被删除
        verify(bindingCodeRepository, times(1)).delete(expiredCode);
        verify(playerBindingRepository, never()).save(any(PlayerBinding.class));
    }

    @Test
    void verifyAndBind_QqIdAlreadyBound() {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        // 模拟绑定码有效
        BindingCode validCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().plusMinutes(1));
        when(bindingCodeRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(validCode));

        // 模拟 QQ ID 已被绑定
        PlayerBinding existingBinding = new PlayerBinding("OtherMC", QQ_ID, LocalDateTime.now());
        when(playerBindingRepository.findByQqId(QQ_ID)).thenReturn(Optional.of(existingBinding));

        // 验证结果：应抛出 QQID_ALREADY_BOUND 异常
        BindingException exception = assertThrows(BindingException.class, () -> bindingService.verifyAndBind(request));
        assertEquals("QQID_ALREADY_BOUND", exception.getErrorCode());
        // 验证临时码被删除
        verify(bindingCodeRepository, times(1)).delete(validCode);
        verify(playerBindingRepository, never()).save(any(PlayerBinding.class));
    }

    @Test
    void verifyAndBind_McIdAlreadyBound() {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        // 模拟绑定码有效
        BindingCode validCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().plusMinutes(1));
        when(bindingCodeRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(validCode));

        // 模拟 MC ID 已被永久绑定
        when(playerBindingRepository.existsById(MC_NAME)).thenReturn(true);

        // 验证结果：应抛出 MCID_ALREADY_BOUND 异常
        BindingException exception = assertThrows(BindingException.class, () -> bindingService.verifyAndBind(request));
        assertEquals("MCID_ALREADY_BOUND", exception.getErrorCode());

        // 验证临时码被删除
        verify(bindingCodeRepository, times(1)).delete(validCode);
        verify(playerBindingRepository, never()).save(any(PlayerBinding.class));
    }

    @Test
    void verifyAndBind_Success() {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        // 模拟绑定码有效且未过期
        BindingCode validCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().plusMinutes(1));
        when(bindingCodeRepository.findByCode(TEST_CODE)).thenReturn(Optional.of(validCode));

        // 模拟 MC ID 未被绑定
        when(playerBindingRepository.existsById(MC_NAME)).thenReturn(false);
        
        // 模拟 QQ ID 未被绑定
        when(playerBindingRepository.findByQqId(QQ_ID)).thenReturn(Optional.empty());

        // 执行绑定
        assertDoesNotThrow(() -> bindingService.verifyAndBind(request));

        // 验证永久绑定被保存
        verify(playerBindingRepository, times(1)).save(any(PlayerBinding.class));
        // 验证临时码被删除
        verify(bindingCodeRepository, times(1)).delete(validCode);
    }

    @Test
    void getBindingStatus_PlayerNotBound_ExistingCodeValid() {
        // 模拟玩家未绑定
        when(playerBindingRepository.findById(MC_NAME)).thenReturn(Optional.empty());

        // 模拟存在一个未过期的临时码
        BindingCode validCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().plusMinutes(1));
        when(bindingCodeRepository.findByMcName(MC_NAME)).thenReturn(Optional.of(validCode));

        BindingStatusResponse response = bindingService.getBindingStatus(MC_NAME);

        // 验证结果
        assertFalse(response.isBound());
        assertEquals(TEST_CODE, response.getBindingCode());

        // 验证存储库操作：不应该进行任何保存或删除操作
        verify(bindingCodeRepository, never()).delete(any(BindingCode.class));
        verify(bindingCodeRepository, never()).save(any(BindingCode.class));
    }

    @Test
    void getBindingStatus_PlayerNotBound_ExistingCodeExpired() {
        // 模拟玩家未绑定
        when(playerBindingRepository.findById(MC_NAME)).thenReturn(Optional.empty());

        // 模拟存在一个已过期的临时码
        BindingCode expiredCode = new BindingCode(1L, TEST_CODE, MC_NAME, LocalDateTime.now().minusMinutes(1));
        when(bindingCodeRepository.findByMcName(MC_NAME)).thenReturn(Optional.of(expiredCode));

        BindingStatusResponse response = bindingService.getBindingStatus(MC_NAME);

        // 验证结果
        assertFalse(response.isBound());
        assertNotNull(response.getBindingCode());
        
        // 验证存储库操作：应该删除旧码并保存新码
        verify(bindingCodeRepository, times(1)).delete(expiredCode);
        verify(bindingCodeRepository, times(1)).save(any(BindingCode.class));
    }

    // --- generateUniqueCode Tests (通过反射调用私有方法) ---

    @Test
    void generateUniqueCode_LengthCheck() {
        // 确保 generateUniqueCode 内部的 findByCode 检查返回 Optional.empty()
        when(bindingCodeRepository.findByCode(anyString())).thenReturn(Optional.empty());

        String code = (String) ReflectionTestUtils.invokeMethod(bindingService, "generateUniqueCode");

        assertNotNull(code);
        assertEquals(6, code.length());
        assertTrue(code.matches("\\d{6}"));
    }

    @Test
    void generateUniqueCode_UniquenessCheck() {
        // 模拟第一次生成的代码已存在，第二次生成的代码不存在
        when(bindingCodeRepository.findByCode(anyString()))
                .thenReturn(Optional.of(new BindingCode())) // 第一次调用：已存在
                .thenReturn(Optional.empty()); // 第二次调用：不存在

        ReflectionTestUtils.invokeMethod(bindingService, "generateUniqueCode");

        // 验证 findByCode 至少被调用了两次 (一次失败，一次成功)
        verify(bindingCodeRepository, atLeast(2)).findByCode(anyString());
    }

    @Test
    void generateUniqueCode_IllegalLength() {
        // 设置 codeLength 为非法值
        ReflectionTestUtils.setField(bindingService, "codeLength", 0);

        // 验证抛出 IllegalStateException
        assertThrows(IllegalStateException.class, () -> {
            ReflectionTestUtils.invokeMethod(bindingService, "generateUniqueCode");
        });
    }
}