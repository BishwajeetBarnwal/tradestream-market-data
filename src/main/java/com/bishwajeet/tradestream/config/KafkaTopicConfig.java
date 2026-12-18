package com.bishwajeet.tradestream.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

import com.bishwajeet.tradestream.ingest.TickTopics;

@Configuration
public class KafkaTopicConfig {

    @Bean
    NewTopic ticksTopic() {
        return TopicBuilder.name(TickTopics.TICKS).partitions(6).replicas(1).build();
    }
}
