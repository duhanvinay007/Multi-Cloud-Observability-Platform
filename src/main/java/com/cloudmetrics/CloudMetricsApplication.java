package com.cloudmetrics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CloudMetricsApplication {

    public static void main(String[] args) {
        SpringApplication.run(CloudMetricsApplication.class, args);
    }

}
