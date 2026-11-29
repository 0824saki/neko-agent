package com.nekoagent.llm;

import com.nekoagent.tool.Tool;

import java.util.List;

/**
 * 模型客户端抽象。
 *
 * <p>这一层只负责一件事：<b>把消息和工具清单发出去，把回答拿回来。</b>
 * 它不关心 Agent 怎么循环、怎么调度工具——那是上层 harness 的事。
 *
 * <p>为什么要抽象成接口？
 * 因为将来你可能要换模型（DeepSeek / Claude / 本地模型），
 * 只要新写一个实现类，上层代码一行都不用改。
 */
public interface LlmClient {

    /**
     * 发一次对话，可以附带可用工具列表。
     *
     * @param messages 完整对话历史
     * @param tools    本次可用的工具（可为空）
     * @return 模型的回复，可能包含文字，也可能包含工具调用申请
     */
    LlmResponse chat(List<Message> messages, List<Tool> tools);

    /** 不带工具时的便捷重载 */
    default String chat(List<Message> messages) {
        LlmResponse resp = chat(messages, List.of());
        return resp.content() == null ? "" : resp.content();
    }

    /**
     * 流式对话：模型每生成一小段，就通过 onToken 回调一次。
     *
     * <p>默认实现退化为"一次性返回"，子类可以覆盖为真正的流式。
     */
    default void chatStream(List<Message> messages, java.util.function.Consumer<String> onToken) {
        onToken.accept(chat(messages));
    }
}
