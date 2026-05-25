package com.task11;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import com.amazonaws.services.s3.AmazonS3;
import com.amazonaws.services.s3.AmazonS3ClientBuilder;
import com.amazonaws.services.s3.model.S3Object;
import com.amazonaws.services.s3.model.S3ObjectInputStream;
import com.amazonaws.services.secretsmanager.AWSSecretsManager;
import com.amazonaws.services.secretsmanager.AWSSecretsManagerClientBuilder;
import com.amazonaws.services.secretsmanager.model.GetSecretValueRequest;
import com.amazonaws.services.secretsmanager.model.GetSecretValueResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.S3EventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.model.environment.ValueTransformer;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

@LambdaHandler(
        lambdaName = "batch_processor",
        roleName = "batch_processor-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        runtime = DeploymentRuntime.JAVA11,
        timeout = 90,
        memory = 1024,
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED,
        subnetsIds = {"${lambda_sn_id}"},
        securityGroupIds = {"${logistic_sg_id}"}
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "DB_HOST", value = "logistic-cluster", valueTransformer = ValueTransformer.RDS_DB_CLUSTER_NAME_TO_ENDPOINT),
        @EnvironmentVariable(key = "DB_SECRET_NAME", value = "logistic-cluster", valueTransformer = ValueTransformer.RDS_DB_CLUSTER_NAME_TO_MASTER_USER_SECRET_NAME),
        @EnvironmentVariable(key = "DB_NAME", value = "logisticdb"),
        @EnvironmentVariable(key = "DB_PORT", value = "3306")
})
@S3EventSource(
        targetBucket = "data-transfer-storage",
        events = {"s3:ObjectCreated:*"}
)
public class BatchProcessor implements RequestHandler<S3Event, String> {

    private static final int BATCH_SIZE = 1000;
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final AmazonS3 s3 = AmazonS3ClientBuilder.defaultClient();
    private String username;
    private String password;

    private Connection getConnection() throws Exception {
        if (username == null || password == null) {
            String secretName = System.getenv("DB_SECRET_NAME");
            AWSSecretsManager client = AWSSecretsManagerClientBuilder.defaultClient();
            GetSecretValueResult res = client.getSecretValue(
                new GetSecretValueRequest().withSecretId(secretName)
            );
            JsonNode n = MAPPER.readTree(res.getSecretString());
            this.username = n.path("username").asText();
            this.password = n.path("password").asText();
        }
        Class.forName("com.mysql.cj.jdbc.Driver");
        String url = "jdbc:mysql://" + System.getenv("DB_HOST") + ":" +
                     System.getenv("DB_PORT") + "/" + System.getenv("DB_NAME") +
                     "?useSSL=false&allowPublicKeyRetrieval=true&rewriteBatchedStatements=true&serverTimezone=UTC";
        Properties props = new Properties();
        props.setProperty("user", username);
        props.setProperty("password", password);
        return DriverManager.getConnection(url, props);
    }

    @Override
    public String handleRequest(S3Event event, Context context) {
        for (S3Event.S3EventNotificationRecord record : event.getRecords()) {
            String bucket = record.getS3().getBucket().getName();
            String key;
            try {
                key = URLDecoder.decode(record.getS3().getObject().getKey(), StandardCharsets.UTF_8.name());
            } catch (Exception e) {
                key = record.getS3().getObject().getKey();
            }
            context.getLogger().log("Processing file s3://" + bucket + "/" + key);
            try {
                processFile(bucket, key, context);
            } catch (Exception e) {
                context.getLogger().log("Failed to process " + key + ": " + e.getMessage());
                e.printStackTrace();
                throw new RuntimeException(e);
            }
        }
        return "OK";
    }

    private void processFile(String bucket, String key, Context context) throws Exception {
        String name = key.substring(key.lastIndexOf('/') + 1).toLowerCase();
        String table;
        String sql;
        int columns;
        if (name.startsWith("shipments")) {
            table = "shipments";
            sql = "INSERT INTO shipments(shipment_id,order_id,origin,destination,weight_kg,created_at) VALUES (?,?,?,?,?,?) " +
                    "ON DUPLICATE KEY UPDATE order_id=VALUES(order_id),origin=VALUES(origin),destination=VALUES(destination),weight_kg=VALUES(weight_kg),created_at=VALUES(created_at)";
            columns = 6;
        } else if (name.startsWith("carriers")) {
            table = "carriers";
            sql = "INSERT INTO carriers(carrier_id,name,email,phone,is_active) VALUES (?,?,?,?,?) " +
                    "ON DUPLICATE KEY UPDATE name=VALUES(name),email=VALUES(email),phone=VALUES(phone),is_active=VALUES(is_active)";
            columns = 5;
        } else if (name.startsWith("status_updates")) {
            table = "status_updates";
            sql = "INSERT INTO status_updates(shipment_id,carrier_id,status,location,notes,timestamp) VALUES (?,?,?,?,?,?)";
            columns = 6;
        } else {
            context.getLogger().log("Skipping unknown file: " + name);
            return;
        }

        try (S3Object s3o = s3.getObject(bucket, key);
             S3ObjectInputStream in = s3o.getObjectContent();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
             Connection conn = getConnection()) {

            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                String header = reader.readLine();
                context.getLogger().log("Header: " + header);
                String line;
                int batch = 0;
                int total = 0;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty()) continue;
                    List<String> values = parseCsvLine(line);
                    if (values.size() < columns) continue;
                    bindRow(ps, table, values);
                    ps.addBatch();
                    batch++;
                    total++;
                    if (batch >= BATCH_SIZE) {
                        ps.executeBatch();
                        conn.commit();
                        batch = 0;
                    }
                }
                if (batch > 0) {
                    ps.executeBatch();
                    conn.commit();
                }
                context.getLogger().log("Processed " + total + " rows into " + table);
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private void bindRow(PreparedStatement ps, String table, List<String> v) throws Exception {
        switch (table) {
            case "shipments":
                ps.setString(1, v.get(0));
                ps.setString(2, v.get(1));
                ps.setString(3, v.get(2));
                ps.setString(4, v.get(3));
                ps.setBigDecimal(5, parseDecimal(v.get(4)));
                ps.setTimestamp(6, parseTimestamp(v.get(5)));
                break;
            case "carriers":
                ps.setString(1, v.get(0));
                ps.setString(2, v.get(1));
                ps.setString(3, v.get(2));
                ps.setString(4, v.get(3));
                ps.setBoolean(5, parseBool(v.get(4)));
                break;
            case "status_updates":
                ps.setString(1, v.get(0));
                ps.setString(2, v.get(1));
                ps.setString(3, v.get(2));
                ps.setString(4, v.get(3));
                ps.setString(5, v.get(4));
                ps.setTimestamp(6, parseTimestamp(v.get(5)));
                break;
        }
    }

    private java.math.BigDecimal parseDecimal(String s) {
        if (s == null || s.isEmpty()) return java.math.BigDecimal.ZERO;
        return new java.math.BigDecimal(s.trim());
    }

    private boolean parseBool(String s) {
        if (s == null) return false;
        s = s.trim().toLowerCase();
        return s.equals("true") || s.equals("1") || s.equals("yes") || s.equals("t");
    }

    private java.sql.Timestamp parseTimestamp(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            String v = s.trim();
            if (v.endsWith("Z")) v = v.substring(0, v.length() - 1);
            java.time.LocalDateTime ldt;
            try {
                ldt = java.time.LocalDateTime.parse(v);
            } catch (Exception e) {
                java.time.OffsetDateTime odt = java.time.OffsetDateTime.parse(s.trim());
                return java.sql.Timestamp.from(odt.toInstant());
            }
            return java.sql.Timestamp.valueOf(ldt);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuote = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuote) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuote = false;
                    }
                } else {
                    cur.append(ch);
                }
            } else {
                if (ch == ',') {
                    out.add(cur.toString());
                    cur.setLength(0);
                } else if (ch == '"') {
                    inQuote = true;
                } else {
                    cur.append(ch);
                }
            }
        }
        out.add(cur.toString());
        return out;
    }
}