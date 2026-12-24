package com.zxyf.management;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.zxyf.management.mapper")
public class ZxyfManagementApplication {

    public static void main(String[] args) {
        SpringApplication.run(ZxyfManagementApplication.class, args);
    }
}
