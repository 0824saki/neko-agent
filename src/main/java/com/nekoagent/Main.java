package com.nekoagent;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.LlmResponse;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;
import com.nekoagent.llm.ToolCall;
import com.nekoagent.tool.ReadFileTool;
import com.nekoagent.tool.Tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 第 2 周 · 第 2 步：走完工具调用闭环，并包成 Agent 循环。
 *
 * <h2>这就是 Agent 的本体</h2>
 * <pre>
 * while (true) {
 *     模型回复 = 调用模型(历史消息, 工具清单)
 *     if (模型不想要工具) { 输出答案; break; }      ← 终点
 *     把模型申请的工具调用记进历史
 *     对每个申请：执行工具 → 把结果记进历史
 * }
 * </pre>
 *
 * <p>模型负责"想"，你负责"做"。这个循环就是 harness 的心脏。
 */
public class Main {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 防止模型陷入死循环烧钱——这就是最原始的「预算熔断」 */
    private static final int MAX_STEPS = 10;

    public static void main(String[] args) throws Exception {
        // ---------- 配置 ----------
        String apiKey = AppConfig.get("AGENT_API_KEY", null);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 没有找到 API Key（环境变量或 application.properties）");
            return;
        }
        String baseUrl = AppConfig.get("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = AppConfig.get("AGENT_MODEL", "deepseek-chat");

        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);
        List<Tool> tools = List.of(new ReadFileTool());

        // ---------- 对话历史（Agent 的"记忆"） ----------
        List<Message> messages = new ArrayList<>();
        messages.add(Message.system(
                "你是一个助手。当需要了解文件内容时，必须调用工具读取，不允许猜测。"));
        messages.add(Message.user(
                "请分别读取 E:\\project\\agent-harness\\README.md 和 E:\\project\\agent-harness\\pom.xml，"
                        + "然后告诉我这个项目是做什么的、用了什么技术栈。"));

        System.out.println("→ 模型：" + model);
        System.out.println("→ 工具：" + tools.stream().map(Tool::name).toList());
        System.out.println("→ 开始执行\n");

        // ==================== Agent 循环 ====================
        for (int step = 1; step <= MAX_STEPS; step++) {
            System.out.println("---------- 第 " + step + " 轮 ----------");

            LlmResponse response = client.chat(messages, tools);

            // 情况 A：模型不再要工具 → 任务结束
            if (!response.wantsTools()) {
                System.out.println("模型最终回答：");
                System.out.println(response.content());
                return;
            }

            // 情况 B：模型申请工具 → 先把它的申请记进历史
            messages.add(new Message("assistant", response.content(), response.toolCalls(), null));

            // 逐个执行
            for (ToolCall tc : response.toolCalls()) {
                System.out.println("[申请] " + tc.name() + "  参数：" + tc.arguments());

                String result;
                try {
                    Tool tool = findTool(tools, tc.name());
                    @SuppressWarnings("unchecked")
                    Map<String, Object> toolArgs = MAPPER.readValue(tc.arguments(), Map.class);
                    result = tool.execute(toolArgs);
                } catch (Exception e) {
                    // ★ 关键：工具失败也要回传，让模型自己决定下一步
                    result = "工具执行失败：" + e.getMessage();
                }

                System.out.println("[结果] " + preview(result));
                // 把结果记进历史，交给下一轮模型
                messages.add(Message.tool(tc.id(), result));
            }
        }

        System.out.println("⚠️ 达到最大轮数 " + MAX_STEPS + "，强制停止（防死循环）");
    }

    private static Tool findTool(List<Tool> tools, String name) {
        return tools.stream()
                .filter(t -> t.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("未知工具：" + name));
    }

    /** 把结果压成一行，方便在控制台观察 */
    private static String preview(String s) {
        String oneLine = s.replace("\n", " ").replace("\r", "");
        return oneLine.length() > 120 ? oneLine.substring(0, 120) + "..." : oneLine;
    }
}
