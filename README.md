# agent-harness

自研 Agent Harness —— 一个能自己改代码的 Agent 的内核。

## 这是什么

本项目分两层，最终交付物是「一个装着自研 Harness 的 Agent 服务」：

```
Agent 服务（能用的东西）
├── 应用层：Coding Agent 场景 · 工具集 · API 契约
└── 内核层：★ 自研 Harness（Agent Loop / 上下文管理 / 工具调度 / Trace）
```

当前进度：**第 1 周 · 破冰阶段**（让模型说一句话）。

## 环境要求

- JDK 17+
- Maven 3.9+
- 一个 OpenAI 兼容接口的 API Key（默认用 DeepSeek）

## 第 1 天：跑通第一次调用

### 1. 设置环境变量（PowerShell）

```powershell
$env:AGENT_API_KEY  = "sk-你的key"
# 可选，默认就是 DeepSeek
$env:AGENT_BASE_URL = "https://api.deepseek.com"
$env:AGENT_MODEL    = "deepseek-chat"
```

> 换其他模型也行：通义、智谱、本地 vLLM 都兼容 OpenAI 格式，只改 `AGENT_BASE_URL` 和 `AGENT_MODEL`。

### 2. 运行

```powershell
cd E:\project\agent-harness
mvn -q compile exec:java
```

或者在 IDEA 里直接运行 `com.agentharness.Main` 的 `main` 方法。

### 3. 你要观察什么

看到模型回一句话，说明整条链路通了：

```
你的 Java 程序  →  HTTP POST  →  模型服务  →  HTTP 200  →  你的程序打印
```

**这就是 Agent 的「最底层」：一次普通的 HTTP 请求。** 后面所有的 Agent 能力，
都建立在这一步之上。

## 项目结构

```
agent-harness/
├── pom.xml
├── src/main/java/com/agentharness/
│   ├── Main.java                       # 入口：第 1 天的小实验
│   └── llm/
│       ├── Message.java                # 一条消息（role + content）
│       ├── LlmClient.java              # 模型客户端接口 ← 抽象边界
│       └── OpenAiCompatibleClient.java # 实现：调用 OpenAI 兼容接口
└── src/test/java/
```

## 设计原则

1. **自己写决策层，复用连接层**：Agent Loop 自己写，模型传输用现成方案。
2. **一切从简，逐步加肉**：先跑通最小链路，再一层层加能力。
3. **每一步都可运行**：不留"写了但跑不起来"的死代码。
