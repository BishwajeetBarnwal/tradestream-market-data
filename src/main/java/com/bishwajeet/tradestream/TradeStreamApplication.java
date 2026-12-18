package com.bishwajeet.tradestream;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class TradeStreamApplication {

    public static void main(String[] args) {
        SpringApplication.run(TradeStreamApplication.class, args);
    }
}
