package com.speakmate;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 启动类 —— 整个 Spring Boot 应用的入口。
 *
 * @SpringBootApplication 是三合一注解：
 *   1. @Configuration       允许在这里定义 Bean
 *   2. @EnableAutoConfiguration 自动装配（看见依赖就自动配置数据源、Tomcat 等）
 *   3. @ComponentScan       扫描同包及子包下的 @Controller/@Service/@Repository
 *
 * 所以这个类必须放在所有业务代码的"父包"里，否则扫描不到。
 */
@SpringBootApplication
@EnableAsync
public class SpeakMateApplication {

    public static void main(String[] args) {
        SpringApplication.run(SpeakMateApplication.class, args);
        System.out.println("\n============================================");
        System.out.println(" SpeakMate started");
        System.out.println(" API   : http://localhost:8080/api");
        System.out.println(" Health: http://localhost:8080/api/health");
        System.out.println(" Page  : http://localhost:8080/");
        System.out.println("============================================\n");
    }
}
