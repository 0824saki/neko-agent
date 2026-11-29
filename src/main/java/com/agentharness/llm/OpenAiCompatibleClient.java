package com.agentharness.llm;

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

/**
 * 调用「OpenAI 兼容」接口的客户端。
 *
 * <h2>为什么这样设计</h2>
 * DeepSeek、通义千问、智谱、本地 vLLM、甚至 OpenAI 自己，
 * 都提供格式几乎一样的 {@code POST /chat/completions} 接口。
 * 所以写一份实现，就能接大多数模型，只改 {@code baseUrl} 和 {@code model}。
 *
 * <h2>一次请求的完整过程</h2>
 * <pre>
 * 1. 把 messages 组装成 JSON
 * 2. HTTP POST 到 {baseUrl}/chat/completions
 * 3. 检查状态码
 * 4. 从返回 JSON 里取出 choices[0].message.content
 * </pre>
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
    public String chat(List<Message> messages) {
        try {
            // ---------- 1. 组装请求体 ----------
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

            // ---------- 4. 取出回答 ----------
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
}
