package com.agentharness.llm;

/**
 * 一条消息。
 *
 * <p>Agent 世界里，所有对话都是 {@code List<Message>} 的形式在流动。
 * 模型不记得任何历史，每次调用你都要把「完整的历史」重新发给它，
 * 所以消息数组就是 Agent 的「记忆载体」。
 *
 * <p>role 的三种常见取值：
 * <ul>
 *   <li>{@code system}    —— 给模型的全局指令（人设、规则）</li>
 *   <li>{@code user}      —— 用户说的话 / 任务描述</li>
 *   <li>{@code assistant} —— 模型自己说过的话</li>
 * </ul>
 *
 * <p>后续还会增加 {@code tool} 角色（工具执行结果），到时候再加。
 *
 * @param role    角色
 * @param content 文本内容
 */
public record Message(String role, String content) {

    public static Message system(String content) {
        return new Message("system", content);
    }

    public static Message user(String content) {
        return new Message("user", content);
    }

    public static Message assistant(String content) {
        return new Message("assistant", content);
    }
}
