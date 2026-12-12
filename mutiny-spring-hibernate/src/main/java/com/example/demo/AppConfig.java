package com.example.demo;

import io.vertx.core.json.JsonObject;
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

    public static AppConfig fromEnvironment(Environment environment) {
        return new AppConfig(
            environment.getProperty("http.port", Integer.class, 8888),
            environment.getProperty("db.host", "localhost"),
            environment.getProperty("db.port", Integer.class, 5432),
            environment.getProperty("db.database", "blogdb"),
            environment.getProperty("spring.datasource.username",
                environment.getProperty("db.user", "user")),
            environment.getProperty("spring.datasource.password",
                environment.getProperty("db.password", "password"))
        );
    }

    public static AppConfig from(JsonObject config) {
        JsonObject conf = config == null ? new JsonObject() : config;
        return new AppConfig(
            firstInt(conf, "http.port", "HTTP_PORT", 8888),
            firstString(conf, "db.host", "DB_HOST", "localhost"),
            firstInt(conf, "db.port", "DB_PORT", 5432),
            firstString(conf, "db.database", "DB_DATABASE", "blogdb"),
            firstString(conf, "db.user", "DB_USER", "user"),
            firstString(conf, "db.password", "DB_PASSWORD", "password")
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

    private static String firstString(JsonObject config, String key, String envKey, String defaultValue) {
        if (config.containsKey(key)) {
            return String.valueOf(config.getValue(key));
        }
        String prop = System.getProperty(key);
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        String env = System.getenv(envKey);
        if (env != null && !env.isBlank()) {
            return env;
        }
        return defaultValue;
    }

    private static int firstInt(JsonObject config, String key, String envKey, int defaultValue) {
        return Integer.parseInt(firstString(config, key, envKey, Integer.toString(defaultValue)));
    }
}
