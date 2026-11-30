package com.devsage.config;

import com.zaxxer.hikari.HikariDataSource;
import liquibase.integration.spring.SpringLiquibase;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.orm.jpa.JpaTransactionManager;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.util.Map;

/**
 * DevSage uses two databases:
 * <ul>
 *   <li><b>MySQL</b> (primary): users, documents, conversations, messages, feedback, incidents, evaluations. JPA + Liquibase.</li>
 *   <li><b>PostgreSQL + pgvector</b>: the knowledge base (chunk text, embeddings, full-text index, access columns).</li>
 * </ul>
 */
@Configuration
public class DataSourceConfig {

    public static final String VECTOR = "vector";

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource")
    DataSourceProperties appDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean
    @Primary
    @ConfigurationProperties("spring.datasource.hikari")
    HikariDataSource dataSource(DataSourceProperties appDataSourceProperties) {
        return appDataSourceProperties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    /**
     * Declared explicitly: Boot's JPA transaction manager backs off once any other transaction manager exists, and
     * the knowledge base has its own.
     */
    @Bean
    @Primary
    PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }

    @Bean
    @ConfigurationProperties("devsage.vector.datasource")
    DataSourceProperties vectorDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(VECTOR)
    @ConfigurationProperties("devsage.vector.datasource.hikari")
    HikariDataSource vectorDataSource(@Qualifier("vectorDataSourceProperties") DataSourceProperties props) {
        return props.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    JdbcClient vectorJdbcClient(@Qualifier(VECTOR) DataSource ds) {
        return JdbcClient.create(ds);
    }

    @Bean
    PlatformTransactionManager vectorTransactionManager(@Qualifier(VECTOR) DataSource ds) {
        return new DataSourceTransactionManager(ds);
    }

    /** Liquibase for the MySQL application schema. Defined explicitly because a second SpringLiquibase exists. */
    @Bean
    SpringLiquibase liquibase(DataSource dataSource) {
        SpringLiquibase lb = new SpringLiquibase();
        lb.setDataSource(dataSource);
        lb.setChangeLog("classpath:db/changelog/mysql/changelog-master.yaml");
        return lb;
    }

    /** Separate Liquibase history for the knowledge base, so its schema evolves independently. */
    @Bean
    SpringLiquibase vectorLiquibase(@Qualifier(VECTOR) DataSource ds,
                                    @Value("${devsage.vector.embedding-dimensions:768}") int dimensions) {
        SpringLiquibase lb = new SpringLiquibase();
        lb.setDataSource(ds);
        lb.setChangeLog("classpath:db/changelog/vector/changelog-master.yaml");
        lb.setChangeLogParameters(Map.of("embedding_dimensions", String.valueOf(dimensions)));
        return lb;
    }
}
