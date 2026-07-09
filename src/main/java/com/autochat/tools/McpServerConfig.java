package com.autochat.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Configuration;

/**
 * MCP Server 配置
 *
 * 当前使用 Spring AI Function Calling 方式注册工具（通过 @Bean + Function），
 * 每个 Tool 类中的 @Bean 方法会自动注册为可调用工具。
 *
 * 如需使用标准 MCP 协议（JSON-RPC 2.0 over stdio/SSE），
 * 可在此配置 McpServer 实例。
 */
@Slf4j
@Configuration
public class McpServerConfig {

    // Spring AI 会自动扫描 @Bean Function 注册为工具
    // 如需标准 MCP Server，在此配置：
    //
    // @Bean
    // public McpServer mcpServer(List<FunctionCallback> callbacks) {
    //     return McpServer.builder()
    //             .transport(McpServerTransport.stdio())
    //             .tools(callbacks)
    //             .build();
    // }

    public McpServerConfig() {
        log.info("MCP Server 配置加载 — 工具通过 Spring AI Function 自动注册");
    }
}
