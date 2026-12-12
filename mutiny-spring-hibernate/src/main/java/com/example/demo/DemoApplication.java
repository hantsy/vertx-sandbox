package com.example.demo;

import io.vertx.core.spi.VerticleFactory;
import io.vertx.mutiny.core.Vertx;
import jakarta.persistence.Persistence;
import org.hibernate.reactive.mutiny.Mutiny;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import java.util.HashMap;
import java.util.Map;

@Configuration
@ComponentScan
public class DemoApplication {

    public static void main(String[] args) {
        var context = new AnnotationConfigApplicationContext(DemoApplication.class);
        var vertx = context.getBean(Vertx.class);
        var factory = context.getBean(VerticleFactory.class);
        vertx.deployVerticleAndAwait(factory.prefix() + ":" + MainVerticle.class.getName());
    }

    @Bean
    public Vertx vertx(VerticleFactory verticleFactory) {
        Vertx vertx = Vertx.vertx();
        vertx.registerVerticleFactory(verticleFactory);
        return vertx;
    }

    @Bean
    public AppConfig appConfig(Environment environment) {
        return AppConfig.from(environment);
    }

    @Bean
    public Mutiny.SessionFactory sessionFactory(AppConfig appConfig) {
        Map<String, Object> props = new HashMap<>();
        props.put("jakarta.persistence.jdbc.url", appConfig.jdbcUrl());
        props.put("jakarta.persistence.jdbc.user", appConfig.dbUser());
        props.put("jakarta.persistence.jdbc.password", appConfig.dbPassword());
        return Persistence.createEntityManagerFactory("blogPU", props)
            .unwrap(Mutiny.SessionFactory.class);
    }
}
