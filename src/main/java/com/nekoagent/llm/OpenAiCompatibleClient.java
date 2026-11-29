package com.nekoagent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nekoagent.tool.Tool;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * 调用「OpenAI 兼容」接口的客户端。
 *
 * <h2>和上一版相比多了什么</h2>
 * <ul>
 *   <li>请求里可以带 {@code tools}（工具清单）</li>
 *   <li>响应里可以解析 {@code tool_calls}（模型的工具调用申请）</li>
 * </ul>
 *
 * <p>注意：这个类<b>不执行工具</b>。它只负责"把申请拿回来"，
 * 真正执行工具、把结果回填，是上层 harness 的职责。
 */
public class OpenAiCompatibleClient implements LlmClient {

    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String baseUrl;
    private final String apiKey;
    private final String model;

    public OpenAiCompatibleClient(String baseUrl, String apiKey, String model) {
        // 去掉末尾斜杠，方便后面拼 "/chat/completions"
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.apiKey = apiKey;
        this.model = model;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    @Override
    public LlmResponse chat(List<Message> messages, List<Tool> tools) {
        try {
            // ---------- 1. 组装请求体 ----------
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", buildMessages(messages));
            if (tools != null && !tools.isEmpty()) {
                body.put("tools", buildToolDefs(tools));
            }

            String requestJson = mapper.writeValueAsString(body);

            // ---------- 2. 发 HTTP 请求 ----------
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofMinutes(2))
                    .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                    .build();

            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

            // ---------- 3. 检查状态码 ----------
            if (response.statusCode() != 200) {
                throw new RuntimeException(
                        "模型接口返回错误 " + response.statusCode() + "：" + response.body());
            }

            // ---------- 4. 解析回复 ----------
            return parseResponse(response.body());

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("调用模型失败", e);
        }
    }

    // ==================== 请求组装 ====================

    /** 把 Message 列表转成接口要求的 messages 数组 */
    private List<Map<String, Object>> buildMessages(List<Message> messages) {
        List<Map<String, Object>> result = new ArrayList<>();

        for (Message m : messages) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("role", m.role());

            if (m.content() != null) {
                item.put("content", m.content());
            }

            // assistant 申请工具调用时，要按 OpenAI 格式原样带回
            if (m.toolCalls() != null && !m.toolCalls().isEmpty()) {
                List<Map<String, Object>> tcs = new ArrayList<>();
                for (ToolCall tc : m.toolCalls()) {
                    Map<String, Object> fn = new LinkedHashMap<>();
                    fn.put("name", tc.name());
                    fn.put("arguments", tc.arguments());

                    Map<String, Object> tcMap = new LinkedHashMap<>();
                    tcMap.put("id", tc.id());
                    tcMap.put("type", "function");
                    tcMap.put("function", fn);
                    tcs.add(tcMap);
                }
                item.put("tool_calls", tcs);
            }

            // tool 消息必须带 tool_call_id，模型才知道这是哪次调用的结果
            if (m.toolCallId() != null) {
                item.put("tool_call_id", m.toolCallId());
            }

            result.add(item);
        }

        return result;
    }

    /** 把 Tool 列表转成接口要求的 tools 数组（JSON Schema） */
    private List<Map<String, Object>> buildToolDefs(List<Tool> tools) {
        List<Map<String, Object>> defs = new ArrayList<>();

        for (Tool t : tools) {
            Map<String, Object> fn = new LinkedHashMap<>();
            fn.put("name", t.name());
            fn.put("description", t.description());
            fn.put("parameters", t.inputSchema());

            Map<String, Object> def = new LinkedHashMap<>();
            def.put("type", "function");
            def.put("function", fn);
            defs.add(def);
        }

        return defs;
    }

    // ==================== 响应解析 ====================

    private LlmResponse parseResponse(String body) throws Exception {
        JsonNode root = mapper.readTree(body);
        JsonNode messageNode = root.path("choices").path(0).path("message");
        if (messageNode.isMissingNode()) {
            throw new RuntimeException("返回结果里缺少 choices[0].message：" + body);
        }

        // content 可能为 null（当模型只想调用工具时）
        String content = null;
        JsonNode contentNode = messageNode.path("content");
        if (!contentNode.isMissingNode() && !contentNode.isNull()) {
            content = contentNode.asText();
        }

        // 解析 tool_calls
        List<ToolCall> toolCalls = new ArrayList<>();
        JsonNode tcsNode = messageNode.path("tool_calls");
        if (tcsNode.isArray()) {
            for (JsonNode tc : tcsNode) {
                toolCalls.add(new ToolCall(
                        tc.path("id").asText(),
                        tc.path("function").path("name").asText(),
                        tc.path("function").path("arguments").asText()
                ));
            }
        }

        return new LlmResponse(content, toolCalls);
    }

    // ==================== 流式调用 ====================

    /**
     * 流式调用：接口以 SSE（Server-Sent Events）形式一小段一小段返回内容。
     *
     * <p>SSE 的每一行长这样：
     * <pre>data: {"choices":[{"delta":{"content":"你"}}]}</pre>
     * 最后一行是 {@code data: [DONE]}。
     *
     * <p>我们逐行读出，把 {@code delta.content} 交给回调。
     */
    @Override
    public void chatStream(List<Message> messages, Consumer<String> onToken) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("messages", buildMessages(messages));
            body.put("stream", true);   // ★ 关键开关

            String requestJson = mapper.writeValueAsString(body);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofMinutes(2))
                    .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                    .build();

            // ofLines：把响应体当"可逐行读取的流"，边到边处理
            HttpResponse<Stream<String>> response =
                    http.send(request, HttpResponse.BodyHandlers.ofLines());

            if (response.statusCode() != 200) {
                throw new RuntimeException("模型接口返回错误 " + response.statusCode());
            }

            try (Stream<String> lines = response.body()) {
                lines.forEach(line -> handleSseLine(line, onToken));
            }

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("流式调用失败", e);
        }
    }

    /** 解析一行 SSE 数据 */
    private void handleSseLine(String line, Consumer<String> onToken) {
        if (line == null || !line.startsWith("data:")) {
            return;
        }

        String data = line.substring("data:".length()).trim();
        if (data.isEmpty() || "[DONE]".equals(data)) {
            return;
        }

        try {
            JsonNode node = mapper.readTree(data);
            JsonNode delta = node.path("choices").path(0).path("delta").path("content");
            if (!delta.isMissingNode() && !delta.isNull()) {
                onToken.accept(delta.asText());
            }
        } catch (Exception ignored) {
            // 有些行不是 JSON（比如心跳行），直接忽略
        }
    }
}
