package com.lms.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.Model.Dto.Chat.ChatMessageVO;
import com.lms.Utils.AesEncryptUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AgentServiceHistoryTest {

    private static final String TEST_ENCRYPT_KEY = "test-chat-key";

    private AgentService agentService;
    private ValueOperations<String, String> valueOps;
    private ObjectMapper objectMapper;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);

        agentService = new AgentService(redisTemplate);
        objectMapper = new ObjectMapper();

        setField("sessionTimeout", 1800L);
        setField("chatEncryptKey", TEST_ENCRYPT_KEY);
    }

    @Test
    void saveHistory_underLimit_preservesAll() throws Exception {
        List<ChatMessageVO> history = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            history.add(new ChatMessageVO("user", "message " + i));
        }

        invokeSaveHistory(1L, "session1", history);

        List<ChatMessageVO> saved = captureAndDecryptSavedHistory();
        assertEquals(10, saved.size());
        assertEquals("message 0", saved.get(0).getContent());
        assertEquals("message 9", saved.get(9).getContent());
    }

    @Test
    void saveHistory_exactlyAtLimit_preservesAll() throws Exception {
        List<ChatMessageVO> history = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            history.add(new ChatMessageVO("user", "message " + i));
        }

        invokeSaveHistory(1L, "session1", history);

        List<ChatMessageVO> saved = captureAndDecryptSavedHistory();
        assertEquals(20, saved.size());
        assertEquals("message 0", saved.get(0).getContent());
        assertEquals("message 19", saved.get(19).getContent());
    }

    @Test
    void saveHistory_overLimit_truncatesOldest() throws Exception {
        List<ChatMessageVO> history = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            history.add(new ChatMessageVO("user", "message " + i));
        }

        invokeSaveHistory(1L, "session1", history);

        List<ChatMessageVO> saved = captureAndDecryptSavedHistory();
        assertEquals(20, saved.size());
        assertEquals("message 10", saved.get(0).getContent());
        assertEquals("message 29", saved.get(19).getContent());
    }

    @Test
    void saveHistory_emptyHistory_savesEmpty() throws Exception {
        invokeSaveHistory(1L, "session1", new ArrayList<>());
        List<ChatMessageVO> saved = captureAndDecryptSavedHistory();
        assertTrue(saved.isEmpty());
    }

    private void invokeSaveHistory(Long userId, String sessionId, List<ChatMessageVO> history) throws Exception {
        Method method = AgentService.class.getDeclaredMethod(
                "saveHistory", Long.class, String.class, List.class);
        method.setAccessible(true);
        method.invoke(agentService, userId, sessionId, history);
    }

    private List<ChatMessageVO> captureAndDecryptSavedHistory() throws Exception {
        ArgumentCaptor<String> encryptedCaptor = ArgumentCaptor.forClass(String.class);
        verify(valueOps).set(anyString(), encryptedCaptor.capture(), any(Duration.class));
        String decrypted = AesEncryptUtil.decrypt(encryptedCaptor.getValue(), TEST_ENCRYPT_KEY);
        return objectMapper.readValue(decrypted, new TypeReference<List<ChatMessageVO>>() {});
    }

    private void setField(String fieldName, Object value) throws Exception {
        Field field = AgentService.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(agentService, value);
    }
}
