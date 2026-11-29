package com.agentharness.llm;

import java.util.List;

/**
 * 模型客户端抽象。
 *
 * <p>这一层只负责一件事：<b>把消息发出去，把回答拿回来。</b>
 * 它不关心 Agent 怎么循环、怎么调度工具——那是上层 harness 的事。
 *
 * <p>为什么要抽象成接口？
 * 因为将来你可能要换模型（DeepSeek / Claude / 本地模型），
 * 只要新写一个实现类，上层代码一行都不用改。这就是「依赖倒置」。
 */
public interface LlmClient {

    /**
     * 发一次对话，返回模型回复的文本。
     *
     * <p>注意：这是「无状态」的。模型本身不记得上一次说过什么，
     * 所以调用方必须把完整的历史 messages 都传进来。
     *
     * @param messages 完整对话历史
     * @return 模型的文本回复
     */
    String chat(List<Message> messages);
}
