package com.nekoagent.tool;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 示例工具：读取一个文件的内容。
 *
 * <p>这是你亲手写的第一个工具。注意两个细节：
 * <ol>
 *   <li><b>description 要写清楚</b>：模型靠它决定用不用这个工具</li>
 *   <li><b>参数要简单</b>：只有一个 path，模型不容易出错</li>
 * </ol>
 */
public class ReadFileTool implements Tool {

    @Override
    public String name() {
        return "read_file";
    }

    @Override
    public String description() {
        return "读取指定路径的文本文件内容。当你需要查看某个文件里写了什么时使用。";
    }

    @Override
    public Map<String, Object> inputSchema() {
        Map<String, Object> pathProp = new LinkedHashMap<>();
        pathProp.put("type", "string");
        pathProp.put("description", "文件的完整路径，例如 E:\\\\project\\\\demo\\\\README.md");

        Map<String, Object> properties = new LinkedHashMap<>();
        properties.put("path", pathProp);

        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", List.of("path"));
        return schema;
    }

    @Override
    public String execute(Map<String, Object> args) {
        Object pathValue = args.get("path");
        if (pathValue == null) {
            return "错误：缺少参数 path";
        }

        try {
            Path path = Path.of(pathValue.toString());
            if (!Files.exists(path)) {
                return "错误：文件不存在 " + path;
            }
            if (!Files.isRegularFile(path)) {
                return "错误：不是文件 " + path;
            }

            String content = Files.readString(path, StandardCharsets.UTF_8);

            // 简单截断，防止把超大文件整个塞进上下文（这就是"上下文管理"的雏形）
            int maxChars = 8000;
            if (content.length() > maxChars) {
                content = content.substring(0, maxChars) + "\n...(内容过长，已截断)";
            }
            return content;

        } catch (IOException e) {
            return "错误：读取失败 " + e.getMessage();
        }
    }
}
