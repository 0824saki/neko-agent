package com.nekoagent;

import com.nekoagent.llm.LlmClient;
import com.nekoagent.llm.Message;
import com.nekoagent.llm.OpenAiCompatibleClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * 第 1 周 · 第 5-6 天：命令行连续对话。
 *
 * <h2>这一步揭示的核心事实</h2>
 * 模型本身没有记忆。每轮对话时，你都要把<b>全部历史消息</b>重新发给它：
 * <pre>
 * 第 1 轮发送：[system, user1]
 * 第 2 轮发送：[system, user1, assistant1, user2]
 * 第 3 轮发送：[system, user1, assistant1, user2, assistant2, user3]
 * ...
 * </pre>
 *
 * <p>所以聊得越久，每次请求越来越大、越来越贵、最终会超出上下文上限。
 * <b>这就是为什么后面必须做「上下文管理」。</b>
 *
 * <p>运行方式：
 * <pre>mvn -q compile exec:java -Dexec.mainClass=com.nekoagent.ChatDemo</pre>
 * 输入 exit 退出。
 */
public class ChatDemo {

    public static void main(String[] args) {
        String apiKey = AppConfig.get("AGENT_API_KEY", null);
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("❌ 没有找到 API Key（环境变量或 application.properties）");
            return;
        }
        String baseUrl = AppConfig.get("AGENT_BASE_URL", "https://api.deepseek.com");
        String model = AppConfig.get("AGENT_MODEL", "deepseek-chat");

        LlmClient client = new OpenAiCompatibleClient(baseUrl, apiKey, model);

        // 对话历史 —— 这就是模型的"记忆"
        List<Message> messages = new ArrayList<>();
        messages.add(Message.system("你是一个简洁、准确的中文助手。"));

        System.out.println("已连接模型：" + model);
        System.out.println("输入内容开始对话，输入 exit 退出。");
        System.out.println("--------------------------------------------------");

        // 用 UTF-8 读取标准输入，避免中文乱码
        Scanner scanner = new Scanner(System.in, "UTF-8");

        while (true) {
            System.out.print("\n你> ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }
            if ("exit".equalsIgnoreCase(input)) {
                break;
            }

            // 1. 把用户输入加入历史
            messages.add(Message.user(input));

            // 2. 请求模型（发送完整历史），流式打印
            System.out.print("AI> ");
            StringBuilder reply = new StringBuilder();
            try {
                client.chatStream(messages, token -> {
                    System.out.print(token);
                    System.out.flush();
                    reply.append(token);
                });
            } catch (Exception e) {
                System.out.println("\n[调用失败] " + e.getMessage());
                messages.remove(messages.size() - 1);  // 失败则移除这条 user，避免污染历史
                continue;
            }

            // 3. 把模型回复也加入历史
            messages.add(Message.assistant(reply.toString()));

            System.out.println();
            System.out.println("[历史消息数：" + messages.size() + " 条]");
        }

        System.out.println("\n再见。");
    }
}
