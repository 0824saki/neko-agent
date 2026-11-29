package com.nekoagent;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * 配置读取器。
 *
 * <h2>读取优先级（从高到低）</h2>
 * <ol>
 *   <li><b>环境变量</b>：适合服务器 / CI，部署时临时覆盖</li>
 *   <li><b>application.properties</b>：适合本地开发，放在 src/main/resources</li>
 *   <li><b>代码默认值</b>：兜底</li>
 * </ol>
 *
 * <h2>为什么环境变量优先</h2>
 * 线上部署时，密钥通常不放进代码包，而是通过环境变量注入。
 * 本地开发则图方便用配置文件。这样一套代码两种场景都能用。
 */
public final class AppConfig {

    /** 首次使用时加载一次配置文件，整个进程复用 */
    private static final Properties PROPS = load();

    private AppConfig() {
    }

    /**
     * 读取配置。
     *
     * @param key          配置名（如 AGENT_API_KEY）
     * @param defaultValue 都找不到时返回的默认值，可为 null
     */
    public static String get(String key, String defaultValue) {
        // 1. 环境变量优先
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) {
            return env;
        }

        // 2. 配置文件
        String value = PROPS.getProperty(key);
        if (value != null && !value.isBlank()) {
            return value;
        }

        // 3. 默认值
        return defaultValue;
    }

    /**
     * 从 classpath 根目录加载 application.properties。
     * 文件不存在不是错误（可能只用了环境变量），静默跳过。
     */
    private static Properties load() {
        Properties props = new Properties();

        try (InputStream in = AppConfig.class.getClassLoader()
                .getResourceAsStream("application.properties")) {

            if (in == null) {
                return props;
            }
            // 用 UTF-8 读取，避免中文乱码
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                props.load(reader);
            }
        } catch (IOException e) {
            System.err.println("⚠️ 读取 application.properties 失败：" + e.getMessage());
        }

        return props;
    }
}
