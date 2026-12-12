package com.example.demo

import io.vertx.core.json.JsonObject
import io.vertx.pgclient.PgConnectOptions
import io.vertx.sqlclient.PoolOptions

class AppConfig private constructor(
    val httpPort: Int,
    private val dbHost: String,
    private val dbPort: Int,
    private val dbDatabase: String,
    private val dbUser: String,
    private val dbPassword: String,
) {

    fun pgConnectOptions(): PgConnectOptions =
        PgConnectOptions()
            .setHost(dbHost)
            .setPort(dbPort)
            .setDatabase(dbDatabase)
            .setUser(dbUser)
            .setPassword(dbPassword)

    fun poolOptions(): PoolOptions = PoolOptions().setMaxSize(5)

    companion object {
        fun from(config: JsonObject?): AppConfig {
            val conf = config ?: JsonObject()
            return AppConfig(
                firstInt(conf, "http.port", "HTTP_PORT", 8888),
                firstString(conf, "db.host", "DB_HOST", "localhost"),
                firstInt(conf, "db.port", "DB_PORT", 5432),
                firstString(conf, "db.database", "DB_DATABASE", "blogdb"),
                firstString(conf, "db.user", "DB_USER", "user"),
                firstString(conf, "db.password", "DB_PASSWORD", "password"),
            )
        }

        private fun firstString(config: JsonObject, key: String, envKey: String, defaultValue: String): String {
            if (config.containsKey(key)) {
                return config.getValue(key).toString()
            }
            val prop = System.getProperty(key)
            if (!prop.isNullOrBlank()) {
                return prop
            }
            val env = System.getenv(envKey)
            if (!env.isNullOrBlank()) {
                return env
            }
            return defaultValue
        }

        private fun firstInt(config: JsonObject, key: String, envKey: String, defaultValue: Int): Int =
            firstString(config, key, envKey, defaultValue.toString()).toInt()
    }
}