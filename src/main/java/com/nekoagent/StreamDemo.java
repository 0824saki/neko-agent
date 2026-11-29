package com.nekoagent;

import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;

import java.util.List;

/**
 * 第 1 周 · 第 2 天：流式输出（SSE）。
 *
 * <p>对比一下：
 * <ul>
 *   <li>非流式：等 1~2 秒，一次性出现全部文字</li>
 *   <li>流式：等 0.3 秒，然后像打字机一样一个个出现</li>
 * </ul>
 *
 * <p>为什么能做到"一个个出现"？因为模型本来就是<b>逐个 token 生成</b>的，
 * 流式只是把这个过程实时推给你，而不是攒完再给。
 *
 * <p>运行方式：
 * <pre>mvn -q compile exec:java -Dexec.mainClass=com.nekoagent.StreamDemo</pre>
 */
public class StreamDemo {

    public static void main(String[] args) {
        String apiKey = AppConfig.get("AGENT_API_KEY", null);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 没有找到 API Key（环境变量或 application.properties）");
            return;
        }
        String baseUrl = AppConfig.get("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = AppConfig.get("AGENT_MODEL", "deepseek-chat");

        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);

        System.out.println("→ 模型：" + model);
        System.out.println("→ 流式输出开始（注意文字是逐个出现的）：\n");

        long start = System.currentTimeMillis();
        final int[] tokenCount = {0};

        client.chatStream(List.of(
                Message.system("你是一个简洁的助手。"),
                Message.user("用三句话解释什么是 token。")
        ), token -> {
            System.out.print(token);
            System.out.flush();   // 立刻刷到屏幕，否则会攒着一起显示
            tokenCount[0]++;
        });

        long cost = System.currentTimeMillis() - start;
        System.out.println("\n\n→ 输出结束");
        System.out.println("→ 共收到 " + tokenCount[0] + " 个流式片段，耗时 " + cost + "ms");
    }
}
