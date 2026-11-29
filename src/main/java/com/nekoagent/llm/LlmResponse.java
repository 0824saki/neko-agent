package com.nekoagent.llm;

import java.util.List;

/**
 * 模型的一次回复。
 *
 * <p>为什么不能只返回一个 String？因为模型可能有两种反应：
 * <ol>
 *   <li>直接给你一段文字（{@code content} 有值，{@code toolCalls} 为空）</li>
 *   <li>不回答，转而申请调用工具（{@code toolCalls} 非空）</li>
 * </ol>
 *
 * <p>{@link #wantsTools()} 就是用来判断"它是不是在要工具"的开关。
 *
 * @param content   文字回复，可能为 null
 * @param toolCalls 工具调用申请列表，可能为空
 */
public record LlmResponse(String content, List<ToolCall> toolCalls) {

    /** 模型是否想调用工具 */
    public boolean wantsTools() {
        return toolCalls != null && !toolCalls.isEmpty();
    }
}
