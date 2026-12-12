package com.example.demo;

import io.vertx.core.spi.VerticleFactory;
import io.vertx.mutiny.core.Vertx;
import jakarta.persistence.Persistence;
import org.hibernate.reactive.mutiny.Mutiny;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

import java.util.HashMap;
import java.util.Map;

@SpringBootApplication
public class DemoApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(DemoApplication.class, args);
        Vertx vertx = context.getBean(Vertx.class);
        VerticleFactory factory = context.getBean(VerticleFactory.class);
        vertx.deployVerticleAndAwait(factory.prefix() + ":" + MainVerticle.class.getName());
    }

    @Bean
    public Vertx vertx(VerticleFactory verticleFactory) {
        Vertx vertx = Vertx.vertx();
        vertx.registerVerticleFactory(verticleFactory);
        return vertx;
    }

    @Bean
    @DependsOnDatabaseInitialization
    public Mutiny.SessionFactory sessionFactory(JdbcConnectionDetails jdbc) {
        Map<String, Object> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.url", jdbc.getJdbcUrl());
        props.put("jakarta.persistence.jdbc.user", jdbc.getUsername());
        props.put("jakarta.persistence.jdbc.password", jdbc.getPassword());
        return Persistence.createEntityManagerFactory("blogPU", props)
            .unwrap(Mutiny.SessionFactory.class);
    }

    @Bean
    public AppConfig appConfig(Environment environment) {
        return AppConfig.fromEnvironment(environment);
    }
}
