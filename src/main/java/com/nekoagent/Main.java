package com.nekoagent;

import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;

import java.util.List;

/**
 * 第 2 天：流式输出。
 *
 * <p>同一个问题，用两种方式各问一次，直观对比：
 * <ul>
 *   <li>方式一（非流式）：等全部生成完，一次性出现，耗时 = 首字出现的时刻</li>
 *   <li>方式二（流式）：逐 token 出现，首 token 延迟远小于总耗时</li>
 * </ul>
 */
public class Main {

    public static void main(String[] args) {
        // ---------- 读取配置 ----------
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

        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);

        // 用稍长一点的问题，让流式效果更明显
        List<Message> messages = List.of(
                Message.system("你是一个简洁的助手。"),
                Message.user("用三句话解释什么是 Agent Harness。")
        );

        // ================================================================
        // 方式一：非流式
        // ================================================================
        System.out.println();
        System.out.println("=== 方式一：非流式（等全部说完再显示）===");
        long t1 = System.currentTimeMillis();
        String reply = client.chat(messages);
        long total1 = System.currentTimeMillis() - t1;

        System.out.println(reply);
        System.out.println("[总耗时 " + total1 + "ms —— 全部文字在最后一刻才出现]");

        // ================================================================
        // 方式二：流式
        // ================================================================
        System.out.println();
        System.out.println("=== 方式二：流式（逐 token 出现）===");
        long t2 = System.currentTimeMillis();
        // lambda 里不能改局部变量，所以用单元素数组保存首个 token 的时刻
        long[] firstTokenAt = {-1};

        client.chatStream(messages, piece -> {
            if (firstTokenAt[0] < 0) {
                firstTokenAt[0] = System.currentTimeMillis();
            }
            System.out.print(piece);
            System.out.flush();   // 关键：立刻刷出来，否则会被缓冲
        });

        long total2 = System.currentTimeMillis() - t2;
        System.out.println();
        System.out.println("[首 token 延迟 " + (firstTokenAt[0] - t2) + "ms，总耗时 " + total2 + "ms]");
        System.out.println("    ↑ 这个数字很小，就是流式的价值");
    }
}
