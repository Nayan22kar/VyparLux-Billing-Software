package com.vyaparlux.util;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/** Central JDBC configuration. Override with env vars or WEB-INF/db.properties. */
public final class DBConnection {
    private static final Properties P = new Properties();
    static {
        try (InputStream in = DBConnection.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in != null) P.load(in);
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (IOException | ClassNotFoundException e) { throw new ExceptionInInitializerError(e); }
    }
    private DBConnection() { }
    public static Connection getConnection() throws SQLException {
        String url = System.getenv().getOrDefault("VYAPARLUX_DB_URL", P.getProperty("db.url", "jdbc:mysql://localhost:3306/vyaparlux_db?useSSL=false&serverTimezone=Asia/Kolkata&characterEncoding=UTF-8"));
        String user = System.getenv().getOrDefault("VYAPARLUX_DB_USER", P.getProperty("db.user", "root"));
        String pass = System.getenv().getOrDefault("VYAPARLUX_DB_PASSWORD", P.getProperty("db.password", ""));
        return DriverManager.getConnection(url, user, pass);
    }
}
