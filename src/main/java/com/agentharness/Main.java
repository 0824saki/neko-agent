package com.agentharness;

import com.agentharness.llm.LlmClient;
import com.agentharness.llm.Message;
import com.agentharness.llm.OpenAiCompatibleClient;

import java.util.List;

/**
 * 第 1 天：让模型说一句话。
 *
 * <p>这一步的目的不是「做出什么功能」，而是<b>确认整条链路是通的</b>：
 * 你的代码 → HTTP → 模型服务 → HTTP 返回 → 你打印出来。
 *
 * <p>运行前需要设置环境变量（PowerShell）：
 * <pre>
 * $env:AGENT_API_KEY  = "sk-xxx"
 * $env:AGENT_BASE_URL = "https://api.deepseek.com"   # 可选
 * $env:AGENT_MODEL    = "deepseek-chat"              # 可选
 * </pre>
 */
public class Main {

    public static void main(String[] args) {
        // ---------- 读取配置 ----------
        String apiKey = System.getenv("AGENT_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 请先设置环境变量 AGENT_API_KEY");
            System.err.println("   PowerShell 示例：$env:AGENT_API_KEY = \"sk-你的key\"");
            return;
        }

        String baseUrl = envOrDefault("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = envOrDefault("AGENT_MODEL", "deepseek-chat");

        System.out.println("→ 使用的模型：" + model + " @" + baseUrl);
        System.out.println("→ 发送消息...");

        // ---------- 组装客户端并调用 ----------
        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);

        long start = System.currentTimeMillis();
        String reply = client.chat(List.of(
                Message.system("你是一个简洁的助手。"),
                Message.user("用一句话解释什么是 Agent Harness。")
        ));
        long cost = System.currentTimeMillis() - start;

        // ---------- 打印结果 ----------
        System.out.println();
        System.out.println("模型回复：");
        System.out.println(reply);
        System.out.println();
        System.out.println("耗时：" + cost + "ms");
    }

    private static String envOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? defaultValue : value;
    }
}
