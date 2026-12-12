package com.example.demo

import io.vertx.core.Future
import io.vertx.sqlclient.*
import java.util.logging.Level
import java.util.logging.Logger

class DataInitializer(private val client: Pool) {

    fun init(): Future<Void> {
        LOGGER.info("Data initialization is starting...")
        val first = Tuple.of("Hello Quarkus", "My first post of Quarkus")
        val second = Tuple.of("Hello Again, Quarkus", "My second post of Quarkus")
        return client
            .withTransaction { conn: SqlConnection ->
                conn.query("DELETE FROM posts").execute()
                    .flatMap {
                        conn.preparedQuery("INSERT INTO posts (title, content) VALUES ($1, $2)")
                            .executeBatch(listOf(first, second))
                    }
                    .flatMap {
                        conn.query("SELECT * FROM posts").execute()
                    }
            }
            .onSuccess { data: RowSet<Row> ->
                data.forEach { row ->
                    LOGGER.log(Level.INFO, "saved data:{0}", row.toJson())
                }
                LOGGER.info("Data initialization is done successfully...")
            }
            .onFailure { LOGGER.warning("Data initialization is failed:" + it.message) }
            .mapEmpty()
    }

    companion object {
        private val LOGGER = Logger.getLogger(DataInitializer::class.java.name)
    }
}