package com.interviewlens;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@MapperScan("com.interviewlens.mapper")
@ConfigurationPropertiesScan
@SpringBootApplication
public class InterviewLensApplication {

    public static void main(String[] args) {
        SpringApplication.run(InterviewLensApplication.class, args);
    }
}
