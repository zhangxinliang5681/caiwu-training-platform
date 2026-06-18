package com.finlab;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 唯一可执行入口：组件扫描 com.finlab.*，由 Spring 注入各 *-core 实现。@EnableScheduling 供 S9b-3 考核超时扫描。 */
@SpringBootApplication
@EnableScheduling
public class FinlabApplication {
    public static void main(String[] args) {
        SpringApplication.run(FinlabApplication.class, args);
    }
}
