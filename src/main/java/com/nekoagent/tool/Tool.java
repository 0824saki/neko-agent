package com.nekoagent.tool;

import java.util.Map;

/**
 * 工具的抽象接口。
 *
 * <p>一个工具要告诉模型三件事，外加真正干活的方法：
 * <table border="1">
 *   <tr><th>方法</th><th>作用</th></tr>
 *   <tr><td>{@link #name()}</td><td>叫什么（模型靠它点名）</td></tr>
 *   <tr><td>{@link #description()}</td><td>干什么（模型靠它判断该不该用）</td></tr>
 *   <tr><td>{@link #inputSchema()}</td><td>参数长什么样（JSON Schema）</td></tr>
 *   <tr><td>{@link #execute(Map)}</td><td>真正执行</td></tr>
 * </table>
 *
 * <p><b>description 写得好不好，直接决定模型会不会用、用得对不对。</b>
 * 这是「ACI 设计」（Agent-Computer Interface）最容易被忽视的部分。
 */
public interface Tool {

    /** 工具名，建议用下划线风格，如 read_file */
    String name();

    /** 工具说明：告诉模型这个工具能干什么、什么时候该用 */
    String description();

    /**
     * 参数结构，使用 JSON Schema 描述。
     *
     * <p>例如 read_file 需要：
     * <pre>
     * {
     *   "type": "object",
     *   "properties": { "path": { "type": "string", "description": "文件路径" } },
     *   "required": ["path"]
     * }
     * </pre>
     */
    Map<String, Object> inputSchema();

    /**
     * 真正执行工具。
     *
     * @param args 已经解析好的参数（从 JSON 字符串转成的 Map）
     * @return 执行结果，会被作为 tool 消息回传给模型
     */
    String execute(Map<String, Object> args);
}
