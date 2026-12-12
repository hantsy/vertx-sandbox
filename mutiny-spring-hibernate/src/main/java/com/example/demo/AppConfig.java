package com.example.demo;

import io.vertx.pgclient.PgConnectOptions;
import io.vertx.sqlclient.PoolOptions;
import org.springframework.core.env.Environment;

public final class AppConfig {

    private final int httpPort;
    private final String dbHost;
    private final int dbPort;
    private final String dbDatabase;
    private final String dbUser;
    private final String dbPassword;

    private AppConfig(int httpPort, String dbHost, int dbPort, String dbDatabase, String dbUser, String dbPassword) {
        this.httpPort = httpPort;
        this.dbHost = dbHost;
        this.dbPort = dbPort;
        this.dbDatabase = dbDatabase;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
    }

    public static AppConfig from(Environment environment) {
        return new AppConfig(
            environment.getProperty("http.port", Integer.class, 8888),
            environment.getProperty("db.host", "localhost"),
            environment.getProperty("db.port", Integer.class, 5432),
            environment.getProperty("db.database", "blogdb"),
            environment.getProperty("db.user", "user"),
            environment.getProperty("db.password", "password")
        );
    }

    public int httpPort() {
        return httpPort;
    }

    public String dbUser() {
        return dbUser;
    }

    public String dbPassword() {
        return dbPassword;
    }

    public String jdbcUrl() {
        return "jdbc:postgresql://" + dbHost + ":" + dbPort + "/" + dbDatabase;
    }

    public PgConnectOptions pgConnectOptions() {
        return new PgConnectOptions()
            .setHost(dbHost)
            .setPort(dbPort)
            .setDatabase(dbDatabase)
            .setUser(dbUser)
            .setPassword(dbPassword);
    }

    public PoolOptions poolOptions() {
        return new PoolOptions().setMaxSize(5);
    }
}
