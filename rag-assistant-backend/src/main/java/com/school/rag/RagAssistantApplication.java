package com.school.rag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校园 AI 助教（RAG）后端服务启动类。
 * 核心可运行版：鉴权 + 文档入库 + RAG 问答链路（Embedding/检索/生成均为 Mock 占位，接口已预留）。
 */
@SpringBootApplication
public class RagAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagAssistantApplication.class, args);
    }
}
