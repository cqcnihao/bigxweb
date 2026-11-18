package com.cqcnihao.bigx.auth;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.core.io.ClassPathResource;

import java.io.FileWriter;
import java.io.PrintWriter;
import java.sql.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 数据库表结构 dump 测试：纯 JDBC，不启动任何 Spring/Nacos/Redis/加密模块。
 * 运行后输出同时打到 Console 和 D:\bigxweb\schema_dump.txt。
 */
@DisplayName("数据库真实表结构 dump")
class DbSchemaDumpTest {

    private static String resolve(String raw) {
        if (raw == null) return "";
        Pattern p = Pattern.compile("\\$\\{([^:}]+)(?::([^}]*))?\\}");
        Matcher m = p.matcher(raw.trim());
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String envKey = m.group(1);
            String defaultValue = m.group(2) == null ? "" : m.group(2);
            String val = System.getProperty(envKey);
            if (val == null) val = System.getenv(envKey);
            if (val == null) val = defaultValue;
            m.appendReplacement(sb, Matcher.quoteReplacement(val));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private Properties loadDatasource() throws Exception {
        YamlPropertiesFactoryBean ypf = new YamlPropertiesFactoryBean();
        ypf.setResources(new ClassPathResource("application.yml"));
        Properties p = ypf.getObject();
        Properties r = new Properties();
        r.setProperty("url", resolve(p.getProperty("spring.datasource.url", "jdbc:mysql://127.0.0.1:3306/cqc_db")));
        r.setProperty("user", resolve(p.getProperty("spring.datasource.username", "cqcnihao")));
        r.setProperty("password", resolve(p.getProperty("spring.datasource.password", "cqcnihao")));
        return r;
    }

    @Test
    @DisplayName("dump 全部表结构")
    void dumpAllTables() throws Exception {
        String outFile = "D:\\bigxweb\\schema_dump.txt";
        try (PrintWriter w = new PrintWriter(new FileWriter(outFile))) {

            Properties ds = loadDatasource();
            String url = System.getProperty("dbschema.url", ds.getProperty("url"));
            String user = System.getProperty("dbschema.user", ds.getProperty("user"));
            String pwd = System.getProperty("dbschema.pwd", ds.getProperty("password"));

            Both.println(w, "=".repeat(60));
            Both.println(w, "  连接: " + url);
            Both.println(w, "  用户: " + user);
            Both.println(w, "  输出文件: " + outFile);
            Both.println(w, "=".repeat(60));

            Class.forName("com.mysql.cj.jdbc.Driver");
            try (Connection conn = DriverManager.getConnection(url, user, pwd)) {
                List<String> tables = new ArrayList<>();
                try (PreparedStatement ps = conn.prepareStatement(
                        "SELECT table_name FROM information_schema.tables " +
                        "WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE' ORDER BY table_name")) {
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) tables.add(rs.getString(1));
                    }
                }
                Both.println(w, "  数据库: " + conn.getCatalog());
                Both.println(w, "  表数量: " + tables.size());
                Both.println(w, "  表列表: " + tables);
                Both.println(w, "");

                for (String t : tables) {
                    Both.println(w, "-".repeat(60));
                    Both.println(w, "  TABLE: " + t);
                    Both.println(w, "-".repeat(60));

                    Both.println(w, "  [DDL]");
                    try (PreparedStatement ps = conn.prepareStatement("SHOW CREATE TABLE `" + t + "`")) {
                        try (ResultSet rs = ps.executeQuery()) {
                            if (rs.next()) {
                                for (String line : rs.getString(2).split("\n")) {
                                    Both.println(w, "    " + line);
                                }
                            }
                        }
                    } catch (SQLException e) {
                        Both.println(w, "    ERROR: " + e.getMessage());
                    }
                    Both.println(w, "");

                    Both.println(w, "  [COLUMNS]");
                    try (PreparedStatement ps = conn.prepareStatement("DESCRIBE `" + t + "`")) {
                        try (ResultSet rs = ps.executeQuery()) {
                            int ww = 0;
                            List<String[]> rows = new ArrayList<>();
                            while (rs.next()) {
                                String[] row = new String[6];
                                for (int i = 1; i <= 6; i++) row[i - 1] = String.valueOf(rs.getObject(i));
                                rows.add(row);
                                for (String s : row) ww = Math.max(ww, s.length());
                            }
                            String fmt = "    %-" + (ww + 2) + "s".repeat(6);
                            String[] header = {"Field", "Type", "Null", "Key", "Default", "Extra"};
                            Both.printf(w, fmt + "%n", (Object[]) header);
                            for (String[] r : rows) Both.printf(w, fmt + "%n", (Object[]) r);
                        }
                    }
                    Both.println(w, "");

                    Both.println(w, "  [INDEXES]");
                    try (PreparedStatement ps = conn.prepareStatement("SHOW INDEX FROM `" + t + "`")) {
                        try (ResultSet rs = ps.executeQuery()) {
                            Both.printf(w, "    %-4s %-28s %-6s %-20s%n", "Seq", "Key_name", "Uniq", "Column");
                            Both.printf(w, "    %s%n", "-".repeat(62));
                            while (rs.next()) {
                                Both.printf(w, "    %-4s %-28s %-6s %-20s%n",
                                        rs.getString("Seq_in_index"),
                                        rs.getString("Key_name"),
                                        rs.getInt("Non_unique") == 0 ? "Y" : "N",
                                        rs.getString("Column_name"));
                            }
                        }
                    }
                    Both.println(w, "");
                }
                Both.println(w, "=".repeat(60));
                Both.println(w, "  DONE. 共 " + tables.size() + " 张表");
                Both.println(w, "=".repeat(60));
            }
        }
    }

    private static final class Both {
        static void println(PrintWriter w, String s) {
            System.out.println(s);
            w.println(s);
        }
        static void printf(PrintWriter w, String fmt, Object... args) {
            System.out.printf(fmt, args);
            w.printf(fmt, args);
        }
    }
}