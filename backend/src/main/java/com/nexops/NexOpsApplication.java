package com.nexops;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@MapperScan("com.nexops.mapper")
public class NexOpsApplication {

    public static void main(String[] args) {
        SpringApplication.run(NexOpsApplication.class, args);
    }
}
