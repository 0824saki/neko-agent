package com.nekoagent;

import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.LlmResponse;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;
import com.nekoagent.llm.ToolCall;
import com.nekoagent.tool.ReadFileTool;
import com.nekoagent.tool.Tool;

import java.util.List;

/**
 * 第 2 周 · 第 1 步：让模型「申请」调用工具。
 *
 * <p>这一步只观察、不执行。你会看到模型不再直接回答，
 * 而是说："我要调用 read_file，参数是 ..."。
 *
 * <p>理解这一点，是理解 Agent 的钥匙：
 * <b>模型没有手，它只会申请；手是你给的。</b>
 */
public class Main {

    public static void main(String[] args) {
        // ---------- 读取配置 ----------
        String apiKey = AppConfig.get("AGENT_API_KEY", null);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 没有找到 API Key（环境变量或 application.properties）");
            return;
        }
        String baseUrl = AppConfig.get("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = AppConfig.get("AGENT_MODEL", "deepseek-chat");

        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);

        // ---------- 注册可用工具 ----------
        List<Tool> tools = List.of(new ReadFileTool());

        // ---------- 给一个「必须用工具」才能完成的任务 ----------
        Message systemMsg = Message.system(
                "你是一个助手。当需要了解文件内容时，必须调用工具读取，不允许猜测。");
        Message userMsg = Message.user(
                "请读取 E:\\project\\agent-harness\\README.md，然后告诉我这个项目是做什么的。");

        System.out.println("→ 模型：" + model);
        System.out.println("→ 工具：" + tools.stream().map(Tool::name).toList());
        System.out.println("→ 任务：" + userMsg.content());
        System.out.println("→ 等待模型反应...\n");

        LlmResponse response = client.chat(List.of(systemMsg, userMsg), tools);

        // ---------- 关键：看模型要什么 ----------
        if (response.wantsTools()) {
            System.out.println("★ 模型申请调用工具（它没有直接回答，而是要求先读文件）：");
            for (ToolCall tc : response.toolCalls()) {
                System.out.println("   → 工具：" + tc.name());
                System.out.println("     编号：" + tc.id());
                System.out.println("     参数：" + tc.arguments());
            }
            System.out.println();
            System.out.println("【本步只观察，不执行】");
            System.out.println("下一步：我们真正执行它，并把结果回传给模型。");
        } else {
            System.out.println("模型直接回答了：");
            System.out.println(response.content());
        }
    }
}
