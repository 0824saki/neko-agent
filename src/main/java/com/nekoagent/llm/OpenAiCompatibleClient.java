package com.nekoagent.llm;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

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
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 调用「OpenAI 兼容」接口的客户端。
 *
 * <h2>为什么这样设计</h2>
 * DeepSeek、通义千问、智谱、本地 vLLM、甚至 OpenAI 自己，
 * 都提供格式几乎一样的 {@code POST /chat/completions} 接口。
 * 所以写一份实现，就能接大多数模型，只改 {@code baseUrl} 和 {@code model}。
 *
 * <h2>两种调用方式</h2>
 * <ul>
 *   <li>{@link #chat}       —— 非流式，等全部生成完一次性返回</li>
 *   <li>{@link #chatStream} —— 流式（SSE），每生成一段就回调</li>
 * </ul>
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

    // ================================================================
    // 非流式
    // ================================================================
    @Override
    public String chat(List<Message> messages) {
        try {
            String requestJson = mapper.writeValueAsString(buildBody(messages, false));

            HttpResponse<String> response = http.send(
                    buildRequest(requestJson),
                    HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                throw new RuntimeException(
                        "模型接口返回错误 " + response.statusCode() + "：" + response.body());
            }

            JsonNode root = mapper.readTree(response.body());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            if (contentNode.isMissingNode()) {
                throw new RuntimeException("返回结果里找不到 choices[0].message.content：" + response.body());
            }
            return contentNode.asText();

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("调用模型失败", e);
        }
    }

    // ================================================================
    // 流式（SSE）
    // ================================================================
    @Override
    public void chatStream(List<Message> messages, Consumer<String> onToken) {
        try {
            String requestJson = mapper.writeValueAsString(buildBody(messages, true));

            // ofLines() 会把响应体按行变成一个 Stream，正好适合读 SSE
            HttpResponse<Stream<String>> response = http.send(
                    buildRequest(requestJson),
                    HttpResponse.BodyHandlers.ofLines());

            if (response.statusCode() != 200) {
                String error = response.body().collect(Collectors.joining("\n"));
                throw new RuntimeException(
                        "模型接口返回错误 " + response.statusCode() + "：" + error);
            }

            response.body().forEach(line -> {
                // SSE 每行长这样：data: {...}
                // 空行、注释行直接跳过
                if (!line.startsWith("data:")) {
                    return;
                }

                String data = line.substring("data:".length()).trim();
                if (data.isEmpty() || data.equals("[DONE]")) {
                    return;
                }

                try {
                    JsonNode node = mapper.readTree(data);
                    // 流式返回的文本在 choices[0].delta.content
                    String piece = node.path("choices").path(0).path("delta").path("content").asText("");
                    if (!piece.isEmpty()) {
                        onToken.accept(piece);
                    }
                } catch (Exception e) {
                    throw new RuntimeException("解析流式数据失败：" + data, e);
                }
            });

        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("流式调用模型失败", e);
        }
    }

    // ================================================================
    // 组装请求（两种方式共用）
    // ================================================================

    /** 组装请求体。{@code stream=true} 时让服务端走流式。 */
    private Map<String, Object> buildBody(List<Message> messages, boolean stream) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);

        List<Map<String, String>> msgs = new ArrayList<>();
        for (Message m : messages) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("role", m.role());
            item.put("content", m.content());
            msgs.add(item);
        }
        body.put("messages", msgs);

        if (stream) {
            body.put("stream", true);
        }
        return body;
    }

    /** 组装 HTTP 请求。 */
    private HttpRequest buildRequest(String requestJson) {
        return HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + "/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .timeout(Duration.ofMinutes(2))
                .POST(HttpRequest.BodyPublishers.ofString(requestJson))
                .build();
    }
}
