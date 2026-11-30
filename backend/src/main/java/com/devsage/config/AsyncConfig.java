package com.devsage.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration
@EnableAsync
public class AsyncConfig {

    /** Bounded pool for @Async document ingestion. Document status in MySQL is the source of truth for the backlog. */
    @Bean(destroyMethod = "shutdown")
    ThreadPoolTaskExecutor ingestionExecutor(DevSageProperties props) {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setThreadNamePrefix("ingest-");
        ex.setCorePoolSize(props.ingestion().workers());
        ex.setMaxPoolSize(props.ingestion().workers());
        ex.setQueueCapacity(200);
        ex.setWaitForTasksToCompleteOnShutdown(true);
        ex.initialize();
        return ex;
    }

    @Bean(destroyMethod = "shutdown")
    ThreadPoolTaskExecutor evaluationExecutor() {
        ThreadPoolTaskExecutor ex = new ThreadPoolTaskExecutor();
        ex.setThreadNamePrefix("eval-");
        ex.setCorePoolSize(1);
        ex.setMaxPoolSize(1);
        ex.setQueueCapacity(5);
        ex.initialize();
        return ex;
    }
}
