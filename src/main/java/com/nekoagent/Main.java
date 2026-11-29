package com.nekoagent;

import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;

import java.util.List;

/**
 * 第 1 天：让模型说一句话。
 *
 * <p>这一步的目的不是「做出什么功能」，而是<b>确认整条链路是通的</b>：
 * 你的代码 → HTTP → 模型服务 → HTTP 返回 → 你打印出来。
 *
 * <p>API Key 有两种配置方式（任选其一，环境变量优先）：
 * <ol>
 *   <li>环境变量 {@code AGENT_API_KEY}</li>
 *   <li>{@code src/main/resources/application.properties} 里的 {@code AGENT_API_KEY}</li>
 * </ol>
 */
public class Main {

    public static void main(String[] args) {
        // ---------- 读取配置（环境变量 > application.properties > 默认值） ----------
        String apiKey = AppConfig.get("AGENT_API_KEY", null);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 没有找到 API Key，请任选一种方式配置：");
            System.err.println("   1) 环境变量 AGENT_API_KEY");
            System.err.println("   2) src/main/resources/application.properties 里的 AGENT_API_KEY");
            return;
        }

        String baseUrl = AppConfig.get("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = AppConfig.get("AGENT_MODEL", "deepseek-chat");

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
}
