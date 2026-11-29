package com.nekoagent.llm;

/**
 * 模型发起的一次「工具调用申请」。
 *
 * <p>当模型决定要用某个工具时，它不会真的去执行，只会返回这样一个对象，
 * 告诉你三件事：
 * <ul>
 *   <li>{@code id}        —— 这次调用的编号，回传结果时要用它对应上</li>
 *   <li>{@code name}      —— 想调用哪个工具（如 read_file）</li>
 *   <li>{@code arguments} —— 参数，注意是 <b>JSON 字符串</b>，不是对象</li>
 * </ul>
 *
 * <p>为什么要 id？因为模型可能一次申请调用多个工具，
 * 你必须能分清"哪个结果对应哪次调用"。
 *
 * @param id        调用编号
 * @param name      工具名
 * @param arguments 参数（JSON 字符串，需要自己再解析）
 */
public record ToolCall(String id, String name, String arguments) {
}
