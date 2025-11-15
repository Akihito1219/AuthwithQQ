package com.qq.mc.auth.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qq.mc.auth.dto.BindingStatusResponse;
import com.qq.mc.auth.dto.VerifyRequest;
import com.qq.mc.auth.exception.BindingException;
import com.qq.mc.auth.service.BindingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BindingController.class)
public class BindingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private BindingService bindingService;

    private static final String MC_NAME = "TestPlayer";
    private static final String QQ_ID = "123456789";
    private static final String TEST_CODE = "123456";

    // --- GET /api/getBindingStatus Tests ---

    @Test
    void getBindingStatus_Success_Bound() throws Exception {
        BindingStatusResponse mockResponse = BindingStatusResponse.builder()
                .isBound(true)
                .build();

        when(bindingService.getBindingStatus(eq(MC_NAME))).thenReturn(mockResponse);

        mockMvc.perform(get("/api/getBindingStatus")
                        .param("mcid", MC_NAME)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bound").value(true))
                .andExpect(jsonPath("$.bindingCode").doesNotExist());
    }

    @Test
    void getBindingStatus_Success_NotBound() throws Exception {
        BindingStatusResponse mockResponse = BindingStatusResponse.builder()
                .isBound(false)
                .bindingCode(TEST_CODE)
                .expiresAt("2025-11-14 17:00:00")
                .build();

        when(bindingService.getBindingStatus(eq(MC_NAME))).thenReturn(mockResponse);

        mockMvc.perform(get("/api/getBindingStatus")
                        .param("mcid", MC_NAME)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bound").value(false))
                .andExpect(jsonPath("$.bindingCode").value(TEST_CODE))
                .andExpect(jsonPath("$.expiresAt").value("2025-11-14 17:00:00"));
    }

    @Test
    void getBindingStatus_MissingMcId() throws Exception {
        mockMvc.perform(get("/api/getBindingStatus")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getBindingStatus_EmptyMcId() throws Exception {
        mockMvc.perform(get("/api/getBindingStatus")
                        .param("mcid", " ")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest());
    }

    // --- POST /api/verifyAndBind Tests ---

    @Test
    void verifyAndBind_Success() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        doNothing().when(bindingService).verifyAndBind(any(VerifyRequest.class));

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.errorCode").doesNotExist());
    }

    @Test
    void verifyAndBind_InvalidCode() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        doThrow(BindingException.invalidCode())
                .when(bindingService).verifyAndBind(any(VerifyRequest.class));

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest()) // 400
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("INVALID_CODE"))
                .andExpect(jsonPath("$.errorMessage").exists());
    }

    @Test
    void verifyAndBind_McIdAlreadyBound() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        doThrow(BindingException.mcidAlreadyBound())
                .when(bindingService).verifyAndBind(any(VerifyRequest.class));

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict()) // 409
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("MCID_ALREADY_BOUND"))
                .andExpect(jsonPath("$.errorMessage").exists());
    }

    @Test
    void verifyAndBind_QqIdAlreadyBound() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode(TEST_CODE);
        request.setQqId(QQ_ID);

        doThrow(BindingException.qqidAlreadyBound())
                .when(bindingService).verifyAndBind(any(VerifyRequest.class));

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isConflict()) // 409
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("QQID_ALREADY_BOUND"))
                .andExpect(jsonPath("$.errorMessage").exists());
    }

    @Test
    void verifyAndBind_ValidationFailure_MissingCode() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode(null); // Missing code
        request.setQqId(QQ_ID);

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void verifyAndBind_ValidationFailure_InvalidCodeFormat() throws Exception {
        VerifyRequest request = new VerifyRequest();
        request.setCode("123"); // Invalid format
        request.setQqId(QQ_ID);

        mockMvc.perform(post("/api/verifyAndBind")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }
}