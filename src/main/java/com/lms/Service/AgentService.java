package com.lms.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lms.Client.LlmClient;
import com.lms.Function.BookTools;
import com.lms.Function.ToolRegistry;
import com.lms.Model.Dto.Chat.*;
import com.lms.Model.Entity.Book;
import com.lms.Model.Entity.BorrowRecord;
import com.lms.Model.Entity.Users;
import com.lms.Mapper.AccountMapper;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    @Resource
    private LlmClient llmClient;

    @Resource
    private ToolRegistry toolRegistry;

    @Resource
    private BookTools bookTools;

    @Resource
    private BorrowService borrowService;

    private final StringRedisTemplate redisTemplate;

    @Resource
    private AccountMapper accountMapper;

    @Resource
    private Environment environment;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${chat.session.timeout:1800}")
    private long sessionTimeout;

    @Value("${chat.tool.max-calls-per-session:30}")
    private int maxToolCallsPerSession;

    // H4: 聊天历史加密密钥，从配置注入
    @Value("${chat.session.encrypt-key:}")
    private String chatEncryptKey;

    private static final String SESSION_KEY_PREFIX = "chat:session:";
    private static final String TOOL_RATE_KEY_PREFIX = "chat:tool:rate:";
    private static final int MAX_HISTORY_SIZE = 20;
    private static final int MAX_TOOL_CALL_ROUNDS = 4;
    private static final int MAX_SAME_TOOL_SIGNATURE_REPEATS = 2;
    private static final int DEFAULT_RENEW_DAYS = 15;
    private static final String INSECURE_DEFAULT_ENCRYPT_KEY = "defaultChatKey1234";
    private static final List<String> USER_FORBIDDEN_TOPICS = List.of(
            "用户管理", "图书管理", "借阅管理", "罚款管理",
            "库存管理", "数据统计", "系统设置"
    );

    @PostConstruct
    public void init() {
        validateEncryptKeyConfig();
        bookTools.registerTools();
        log.info("Agent 工具注册完成");
    }

    /**
     * 处理用户消息
     */
    public ChatResponseDTO processMessage(Long userId, String message, String sessionId) {
        ChatRoleContext roleContext = resolveChatRoleContext(userId);
        if (!roleContext.isAllowed()) {
            return buildSimpleReply(roleContext.getReply(), sessionId);
        }

        if (message == null || message.isBlank()) {
            return buildSimpleReply("消息不能为空，请输入具体业务诉求。", sessionId);
        }
        message = message.trim();

        // 检查消息是否包含禁止话题
        for (String topic : roleContext.getForbiddenTopics()) {
            if (message.contains(topic)) {
                return buildSimpleReply("抱歉，该功能仅供管理员使用", sessionId);
            }
        }

        if (sessionId == null || sessionId.isBlank()) {
            sessionId = UUID.randomUUID().toString();
            initSession(userId, sessionId);
        }

        List<ChatMessageVO> history = loadHistory(userId, sessionId);

        // 调用 LLM
        LlmClient.LlmResponse response = llmClient.chat(userId, message, history);
        // 避免首轮同时走 history + userMessage 导致重复注入同一条用户消息
        history.add(new ChatMessageVO("user", message));

        ChatResponseDTO result;
        if (response.isHasFunctionCall()) {
            result = handleFunctionCall(userId, sessionId, response, history);
        } else {
            history.add(new ChatMessageVO("assistant", response.getContent()));
            result = ChatResponseDTO.builder()
                    .reply(response.getContent())
                    .sessionId(sessionId)
                    .cards(new ArrayList<>())
                    .actions(new ArrayList<>())
                    .build();
        }

        saveHistory(userId, sessionId, history);
        return result;
    }

    /**
     * 处理函数调用
     */
    private ChatResponseDTO handleFunctionCall(Long userId, String sessionId,
                                                LlmClient.LlmResponse response,
                                                List<ChatMessageVO> history) {
        List<CardDTO> cards = new ArrayList<>();
        List<ActionButtonDTO> actions = new ArrayList<>();
        Map<String, Integer> signatureCounter = new HashMap<>();

        LlmClient.LlmResponse current = response;
        int rounds = 0;

        while (current != null && current.isHasFunctionCall() && rounds < MAX_TOOL_CALL_ROUNDS) {
            rounds++;
            String functionName = current.getFunctionName();
            String functionArgs = current.getFunctionArgs();
            String signature = functionName + "|" + (functionArgs == null ? "" : functionArgs);
            int repeats = signatureCounter.merge(signature, 1, Integer::sum);
            if (repeats > MAX_SAME_TOOL_SIGNATURE_REPEATS) {
                log.warn("检测到重复工具签名，提前中断调度: sessionId={}, round={}, signature={}",
                        sessionId, rounds, abbreviate(signature, 200));
                break;
            }

            if (!acquireToolCallQuota(userId, sessionId)) {
                log.warn("工具调用频率超限: sessionId={}, userId={}, round={}", sessionId, userId, rounds);
                history.add(new ChatMessageVO("assistant", "当前会话工具调用过于频繁，请稍后重试或新建会话。"));
                return ChatResponseDTO.builder()
                        .reply("当前会话工具调用过于频繁，请稍后重试或新建会话。")
                        .sessionId(sessionId)
                        .cards(cards)
                        .actions(actions)
                        .build();
            }

            long roundStart = System.currentTimeMillis();
            log.info("开始工具调度: sessionId={}, round={}, tool={}, args={}",
                    sessionId, rounds, functionName, abbreviate(functionArgs, 300));

            Map<String, Object> args = parseArgs(functionArgs);
            ToolRegistry.ToolResult toolResult = toolRegistry.execute(functionName, args);
            long elapsed = System.currentTimeMillis() - roundStart;
            log.info("完成工具调度: sessionId={}, round={}, tool={}, success={}, elapsedMs={}",
                    sessionId, rounds, functionName, toolResult != null && toolResult.isSuccess(), elapsed);

            // 记录工具调用到历史，供模型继续编排
            String toolCallId = ensureToolCallId(current, rounds);
            history.add(ChatMessageVO.assistantToolCall(
                    current.getContent(),
                    toolCallId,
                    functionName,
                    functionArgs));
            history.add(ChatMessageVO.toolResult(
                    toJson(toolResult),
                    toolCallId,
                    functionName));

            mergeCards(cards, buildCards(functionName, toolResult));
            mergeActions(actions, buildActions(functionName, toolResult));

            // 继续让模型决定下一步：继续调度或收敛回答
            current = llmClient.chat(userId, null, history);
        }

        if (current != null && current.isHasFunctionCall()) {
            log.warn("工具调度达到上限，停止继续调用: rounds={}, nextFunction={}", rounds, current.getFunctionName());
        }

        String reply;
        if (current != null && !current.isHasFunctionCall()) {
            reply = current.getContent();
        } else if (!actions.isEmpty()) {
            reply = "已完成主要业务步骤，请点击下方确认按钮继续执行。";
        } else {
            reply = "当前请求较复杂，请换个更具体的描述，我会继续帮你处理。";
        }
        history.add(new ChatMessageVO("assistant", reply));
        log.info("结束工具调度: sessionId={}, rounds={}, cards={}, actions={}, finalHasFunctionCall={}",
                sessionId, rounds, cards.size(), actions.size(), current != null && current.isHasFunctionCall());

        return ChatResponseDTO.builder()
                .reply(reply)
                .sessionId(sessionId)
                .cards(cards)
                .actions(actions)
                .build();
    }

    private String ensureToolCallId(LlmClient.LlmResponse response, int round) {
        if (response.getToolCallId() != null && !response.getToolCallId().isBlank()) {
            return response.getToolCallId();
        }
        return "call_" + round + "_" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 根据工具类型构建卡片
     */
    @SuppressWarnings("unchecked")
    private List<CardDTO> buildCards(String functionName, ToolRegistry.ToolResult toolResult) {
        if (!toolResult.isSuccess() || toolResult.getData() == null) return new ArrayList<>();

        try {
            return switch (functionName) {
                case "search_books" -> buildBookCards(toolResult.getData());
                case "get_book_detail" -> {
                    CardDTO card = buildSingleBookCard(toolResult.getData());
                    yield card != null ? List.of(card) : new ArrayList<>();
                }
                case "get_book_location" -> {
                    CardDTO card = buildBookLocationCard(toolResult.getData());
                    yield card != null ? List.of(card) : new ArrayList<>();
                }
                case "get_my_borrow_records" -> buildBorrowRecordCards(toolResult.getData());
                case "get_my_fines" -> buildFineCards(toolResult.getData());
                default -> new ArrayList<>();
            };
        } catch (Exception e) {
            log.error("构建卡片失败", e);
            return new ArrayList<>();
        }
    }

    @SuppressWarnings("unchecked")
    private List<CardDTO> buildBookCards(Object data) {
        if (!(data instanceof List)) return new ArrayList<>();
        List<Map<String, Object>> books = (List<Map<String, Object>>) data;
        return books.stream().map(b -> CardDTO.builder()
                .type("book")
                .bookId(toLongSafe(b.get("bookId")))
                .title((String) b.get("title"))
                .author((String) b.get("author"))
                .isbn((String) b.get("isbn"))
                .available(toIntSafe(b.get("availableCopies")))
                .build()
        ).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    private CardDTO buildSingleBookCard(Object data) {
        if (!(data instanceof Map)) return null;
        Map<String, Object> b = (Map<String, Object>) data;
        CardDTO.CardDTOBuilder builder = CardDTO.builder()
                .type("book")
                .bookId(toLongSafe(b.get("bookId")))
                .title((String) b.get("title"))
                .author((String) b.get("author"))
                .isbn((String) b.get("isbn"))
                .available(toIntSafe(b.get("availableCopies")))
                .content((String) b.get("description"));

        // 检查是否有位置信息
        Object locationsObj = b.get("locations");
        if (locationsObj != null) {
            try {
                if (locationsObj instanceof java.util.List) {
                    java.util.List<String> locations = (java.util.List<String>) locationsObj;
                    if (!locations.isEmpty()) {
                        builder.locations(locations);
                    }
                } else if (locationsObj instanceof String) {
                    String locationStr = (String) locationsObj;
                    if (!locationStr.isBlank()) {
                        builder.locations(java.util.Collections.singletonList(locationStr));
                    }
                }
            } catch (Exception e) {
                log.warn("解析位置信息失败: {}", e.getMessage());
            }
        }

        return builder.build();
    }

    @SuppressWarnings("unchecked")
    private CardDTO buildBookLocationCard(Object data) {
        if (!(data instanceof Map)) return null;

        Map<String, Object> locationData = (Map<String, Object>) data;
        List<String> locationLabels = new ArrayList<>();
        Object locationsObj = locationData.get("locations");
        if (locationsObj instanceof List<?> rawLocations) {
            for (Object item : rawLocations) {
                if (item instanceof String location && !location.isBlank()) {
                    locationLabels.add(location);
                    continue;
                }
                if (!(item instanceof Map<?, ?> locationMap)) {
                    continue;
                }

                Object formattedLocation = locationMap.get("formattedLocation");
                Object fallbackLocation = locationMap.get("location");
                String label = String.valueOf(
                        formattedLocation != null ? formattedLocation : fallbackLocation != null ? fallbackLocation : "").trim();
                if (label.isBlank()) {
                    continue;
                }

                Object availableCopies = locationMap.get("availableCopies");
                Object totalCopies = locationMap.get("totalCopies");
                if (availableCopies != null || totalCopies != null) {
                    String availableText = availableCopies == null ? "-" : String.valueOf(availableCopies);
                    String totalText = totalCopies == null ? "-" : String.valueOf(totalCopies);
                    label = label + "（可借 " + availableText + "/" + totalText + "）";
                }
                locationLabels.add(label);
            }
        }

        return CardDTO.builder()
                .type("book")
                .bookId(toLongSafe(locationData.get("bookId")))
                .title((String) locationData.get("title"))
                .author((String) locationData.get("author"))
                .available(toIntSafe(locationData.get("totalAvailable")))
                .content("馆藏位置查询结果")
                .locations(locationLabels)
                .build();
    }

    @SuppressWarnings("unchecked")
    private List<CardDTO> buildBorrowRecordCards(Object data) {
        if (!(data instanceof List)) return new ArrayList<>();
        List<Map<String, Object>> records = (List<Map<String, Object>>) data;
        return records.stream().map(r -> CardDTO.builder()
                .type("borrow_record")
                .recordId(toLongSafe(r.get("recordId")))
                .title((String) r.get("bookTitle"))
                .borrowDate((String) r.get("borrowDate"))
                .dueDate((String) r.get("dueDate"))
                .status((String) r.get("status"))
                .build()
        ).collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    private List<CardDTO> buildFineCards(Object data) {
        if (!(data instanceof List)) return new ArrayList<>();
        List<Map<String, Object>> fines = (List<Map<String, Object>>) data;
        return fines.stream().map(f -> CardDTO.builder()
                .type("fine")
                .title((String) f.get("bookTitle"))
                .amount(toDoubleSafe(f.get("fineAmount")))
                .status((String) f.get("status"))
                .build()
        ).collect(Collectors.toList());
    }

    /**
     * 根据工具类型构建操作按钮
     */
    @SuppressWarnings("unchecked")
    private List<ActionButtonDTO> buildActions(String functionName, ToolRegistry.ToolResult toolResult) {
        if (!toolResult.isSuccess() || toolResult.getData() == null) return new ArrayList<>();

        List<ActionButtonDTO> actions = new ArrayList<>();
        try {
            if ("search_books".equals(functionName) && toolResult.getData() instanceof List) {
                List<Map<String, Object>> books = (List<Map<String, Object>>) toolResult.getData();
                for (Map<String, Object> b : books) {
                    Integer avail = toIntSafe(b.get("availableCopies"));
                    if (avail != null && avail > 0) {
                        actions.add(ActionButtonDTO.builder()
                                .type("confirm_borrow")
                                .label("借阅《" + b.get("title") + "》")
                                .bookId(toLongSafe(b.get("bookId")))
                                .build());
                    }
                }
            } else if ("get_my_borrow_records".equals(functionName) && toolResult.getData() instanceof List) {
                List<Map<String, Object>> records = (List<Map<String, Object>>) toolResult.getData();
                for (Map<String, Object> r : records) {
                    String status = (String) r.get("status");
                    if ("借阅中".equals(status) || "逾期".equals(status)) {
                        actions.add(ActionButtonDTO.builder()
                                .type("confirm_return")
                                .label("归还《" + r.get("bookTitle") + "》")
                                .recordId(toLongSafe(r.get("recordId")))
                                .build());
                    }
                    if ("借阅中".equals(status)) {
                        actions.add(ActionButtonDTO.builder()
                                .type("confirm_renew")
                                .label("续借《" + r.get("bookTitle") + "》")
                                .recordId(toLongSafe(r.get("recordId")))
                                .params(Map.of("extendDays", DEFAULT_RENEW_DAYS))
                                .build());
                    }
                }
            } else if ("get_renewal_status".equals(functionName) && toolResult.getData() instanceof Map) {
                Map<String, Object> data = (Map<String, Object>) toolResult.getData();
                Boolean canRenew = (Boolean) data.get("canRenew");
                if (Boolean.TRUE.equals(canRenew)) {
                    Integer renewDays = toIntSafe(data.get("renewDays"));
                    actions.add(ActionButtonDTO.builder()
                            .type("confirm_renew")
                            .label("提交续借申请")
                            .recordId(toLongSafe(data.get("recordId")))
                            .params(Map.of("extendDays", renewDays != null ? renewDays : DEFAULT_RENEW_DAYS))
                            .build());
                }
            }
        } catch (Exception e) {
            log.error("构建操作按钮失败", e);
        }
        return actions;
    }

    // ========== 会话管理 ==========

    public ChatSessionDTO createSession(Long userId) {
        String sessionId = UUID.randomUUID().toString();
        initSession(userId, sessionId);
        return ChatSessionDTO.builder()
                .sessionId(sessionId)
                .userId(userId)
                .createdAt(LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
                .build();
    }

    public ChatHistoryDTO getChatHistory(Long userId, String sessionId) {
        List<ChatMessageVO> history = loadHistory(userId, sessionId);
        return ChatHistoryDTO.builder()
                .sessionId(sessionId)
                .messages(history)
                .build();
    }

    public ChatResponseDTO executeConfirmAction(Long userId, ChatConfirmDTO request) {
        ChatRoleContext roleContext = resolveChatRoleContext(userId);
        if (!roleContext.isAllowed()) {
            return buildSimpleReply(roleContext.getReply(), request.getSessionId());
        }

        try {
            String msg;
            if ("confirm_borrow".equals(request.getActionType()) && request.getBookId() != null) {
                borrowService.userApplyBorrow(request.getBookId(), 30);
                msg = "借阅申请已提交，等待管理员审批。";
            } else if ("confirm_return".equals(request.getActionType()) && request.getRecordId() != null) {
                // 安全审计#3: userRequestReturn内部已添加用户归属校验
                borrowService.userRequestReturn(request.getRecordId());
                msg = "归还申请已提交，等待管理员确认。";
            } else if ("confirm_renew".equals(request.getActionType()) && request.getRecordId() != null) {
                Integer extendDays = request.getExtendDays() != null ? request.getExtendDays() : DEFAULT_RENEW_DAYS;
                borrowService.userApplyRenew(request.getRecordId(), extendDays);
                msg = "续借申请已提交，等待管理员审批。";
            } else {
                msg = "未知的操作类型或缺少必要参数。";
            }
            return buildSimpleReply(msg, request.getSessionId());
        } catch (Exception e) {
            log.error("确认动作执行失败", e);
            return buildSimpleReply("操作失败，请稍后重试", request.getSessionId());
        }
    }

    private ChatRoleContext resolveChatRoleContext(Long userId) {
        Users user = accountMapper.getUserById(userId);
        if (user == null) {
            return ChatRoleContext.denied("用户不存在");
        }

        String role = normalizeRole(user.getRole());
        if (!"USER".equals(role) && !"ADMIN".equals(role)) {
            return ChatRoleContext.denied("抱歉，您的角色暂无权限使用此功能");
        }

        List<String> forbiddenTopics = "USER".equals(role) ? USER_FORBIDDEN_TOPICS : Collections.emptyList();
        return ChatRoleContext.allowed(forbiddenTopics);
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "";
        }
        return role.trim().replaceFirst("(?i)^ROLE_", "").toUpperCase(Locale.ROOT);
    }

    private ChatResponseDTO buildSimpleReply(String reply, String sessionId) {
        return ChatResponseDTO.builder()
                .reply(reply)
                .sessionId(sessionId)
                .cards(new ArrayList<>())
                .actions(new ArrayList<>())
                .build();
    }

    private void validateEncryptKeyConfig() {
        boolean prodProfile = isProdProfile();
        if (chatEncryptKey == null || chatEncryptKey.isBlank()) {
            if (prodProfile) {
                throw new IllegalStateException("生产环境必须配置 chat.session.encrypt-key");
            }
            chatEncryptKey = UUID.randomUUID().toString().replace("-", "");
            log.warn("chat.session.encrypt-key 未配置，当前环境将使用临时密钥。重启后会话历史将失效。");
            return;
        }

        if (INSECURE_DEFAULT_ENCRYPT_KEY.equals(chatEncryptKey)) {
            if (prodProfile) {
                throw new IllegalStateException("生产环境禁止使用默认 chat.session.encrypt-key");
            }
            log.warn("chat.session.encrypt-key 仍为默认示例值，建议尽快替换。");
        }
    }

    private boolean isProdProfile() {
        if (environment == null) {
            return false;
        }
        for (String profile : environment.getActiveProfiles()) {
            if (profile != null && profile.toLowerCase(Locale.ROOT).contains("prod")) {
                return true;
            }
        }
        return false;
    }

    private static final class ChatRoleContext {
        private final boolean allowed;
        private final String reply;
        private final List<String> forbiddenTopics;

        private ChatRoleContext(boolean allowed, String reply, List<String> forbiddenTopics) {
            this.allowed = allowed;
            this.reply = reply;
            this.forbiddenTopics = forbiddenTopics;
        }

        static ChatRoleContext allowed(List<String> forbiddenTopics) {
            return new ChatRoleContext(true, null, forbiddenTopics);
        }

        static ChatRoleContext denied(String reply) {
            return new ChatRoleContext(false, reply, Collections.emptyList());
        }

        boolean isAllowed() {
            return allowed;
        }

        String getReply() {
            return reply;
        }

        List<String> getForbiddenTopics() {
            return forbiddenTopics;
        }
    }

    // ========== Redis 操作 ==========

    private void initSession(Long userId, String sessionId) {
        String key = SESSION_KEY_PREFIX + userId + ":" + sessionId;
        redisTemplate.opsForValue().set(key, "[]", Duration.ofSeconds(sessionTimeout));
    }

    // H4: 从 Redis 加载并解密聊天历史
    private List<ChatMessageVO> loadHistory(Long userId, String sessionId) {
        String key = SESSION_KEY_PREFIX + userId + ":" + sessionId;
        String stored = redisTemplate.opsForValue().get(key);
        if (stored == null || stored.isBlank()) return new ArrayList<>();
        try {
            // 尝试解密；兼容旧的未加密数据
            String json;
            try {
                json = com.lms.Utils.AesEncryptUtil.decrypt(stored, chatEncryptKey);
            } catch (Exception decryptEx) {
                // 旧数据可能未加密，直接当 JSON 解析
                json = stored;
            }
            return objectMapper.readValue(json, new TypeReference<List<ChatMessageVO>>() {});
        } catch (Exception e) {
            log.error("解析对话历史失败", e);
            return new ArrayList<>();
        }
    }

    // H4: 加密后存储聊天历史到 Redis
    private void saveHistory(Long userId, String sessionId, List<ChatMessageVO> history) {
        // 截断历史，保留最近 MAX_HISTORY_SIZE 条
        if (history.size() > MAX_HISTORY_SIZE) {
            history = new ArrayList<>(history.subList(history.size() - MAX_HISTORY_SIZE, history.size()));
        }
        String key = SESSION_KEY_PREFIX + userId + ":" + sessionId;
        try {
            String json = objectMapper.writeValueAsString(history);
            String encrypted = com.lms.Utils.AesEncryptUtil.encrypt(json, chatEncryptKey);
            redisTemplate.opsForValue().set(key, encrypted,
                    Duration.ofSeconds(sessionTimeout));
        } catch (Exception e) {
            log.error("保存对话历史失败", e);
        }
    }

    // ========== 工具方法 ==========

    private void mergeCards(List<CardDTO> target, List<CardDTO> incoming) {
        if (incoming == null || incoming.isEmpty()) return;
        Set<String> seen = target.stream().map(this::cardKey).collect(Collectors.toSet());
        for (CardDTO card : incoming) {
            String key = cardKey(card);
            if (seen.add(key)) {
                target.add(card);
            }
        }
    }

    private void mergeActions(List<ActionButtonDTO> target, List<ActionButtonDTO> incoming) {
        if (incoming == null || incoming.isEmpty()) return;
        Set<String> seen = target.stream().map(this::actionKey).collect(Collectors.toSet());
        for (ActionButtonDTO action : incoming) {
            String key = actionKey(action);
            if (seen.add(key)) {
                target.add(action);
            }
        }
    }

    private String cardKey(CardDTO card) {
        return String.join("|",
                String.valueOf(card.getType()),
                String.valueOf(card.getBookId()),
                String.valueOf(card.getRecordId()),
                String.valueOf(card.getTitle()));
    }

    private String actionKey(ActionButtonDTO action) {
        return String.join("|",
                String.valueOf(action.getType()),
                String.valueOf(action.getBookId()),
                String.valueOf(action.getRecordId()),
                String.valueOf(action.getLabel()));
    }

    private boolean acquireToolCallQuota(Long userId, String sessionId) {
        String key = TOOL_RATE_KEY_PREFIX + userId + ":" + sessionId;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count == null) {
            return true;
        }
        if (count == 1L) {
            redisTemplate.expire(key, Duration.ofSeconds(sessionTimeout));
        }
        return count <= maxToolCallsPerSession;
    }

    private String abbreviate(String text, int maxLen) {
        if (text == null) {
            return "null";
        }
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen) + "...";
    }

    private Map<String, Object> parseArgs(String args) {
        try {
            return objectMapper.readValue(args, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.error("解析工具参数失败: {}", args, e);
            return new HashMap<>();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Long toLongSafe(Object val) {
        if (val == null) return null;
        if (val instanceof Number) return ((Number) val).longValue();
        try { return Long.valueOf(val.toString()); } catch (Exception e) { return null; }
    }

    private Integer toIntSafe(Object val) {
        if (val == null) return null;
        if (val instanceof Number) return ((Number) val).intValue();
        try { return Integer.valueOf(val.toString()); } catch (Exception e) { return null; }
    }

    private Double toDoubleSafe(Object val) {
        if (val == null) return null;
        if (val instanceof Number) return ((Number) val).doubleValue();
        try { return Double.valueOf(val.toString()); } catch (Exception e) { return null; }
    }
}
