package com.nekoagent.llm;

import java.util.List;

/**
 * 一条消息。
 *
 * <p>Agent 世界里，所有对话都是 {@code List<Message>} 的形式在流动。
 * 模型不记得任何历史，每次调用你都要把「完整的历史」重新发给它，
 * 所以消息数组就是 Agent 的「记忆载体」。
 *
 * <p>role 的常见取值：
 * <ul>
 *   <li>{@code system}    —— 给模型的全局指令（人设、规则）</li>
 *   <li>{@code user}      —— 用户说的话 / 任务描述</li>
 *   <li>{@code assistant} —— 模型自己说过的话（或它申请的工具调用）</li>
 *   <li>{@code tool}      —— 工具执行结果（回填给模型）</li>
 * </ul>
 *
 * @param role       角色
 * @param content    文本内容（带 toolCalls 的消息可能为 null）
 * @param toolCalls  模型申请调用的工具（仅 assistant 消息可能非空）
 * @param toolCallId 对应哪次工具调用（仅 tool 消息非空）
 */
public record Message(String role, String content, List<ToolCall> toolCalls, String toolCallId) {

    public static Message system(String content) {
        return new Message("system", content, null, null);
    }

    public static Message user(String content) {
        return new Message("user", content, null, null);
    }

    public static Message assistant(String content) {
        return new Message("assistant", content, null, null);
    }

    /** 模型申请调用工具时产生的 assistant 消息 */
    public static Message assistantToolCalls(List<ToolCall> toolCalls) {
        return new Message("assistant", null, toolCalls, null);
    }

    /** 工具执行完，把结果回填给模型的消息 */
    public static Message tool(String toolCallId, String content) {
        return new Message("tool", content, null, toolCallId);
    }
}
