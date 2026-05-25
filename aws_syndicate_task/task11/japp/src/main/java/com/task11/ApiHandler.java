package com.task11;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.amazonaws.services.secretsmanager.AWSSecretsManager;
import com.amazonaws.services.secretsmanager.AWSSecretsManagerClientBuilder;
import com.amazonaws.services.secretsmanager.model.GetSecretValueRequest;
import com.amazonaws.services.secretsmanager.model.GetSecretValueResult;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.DeploymentRuntime;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.model.environment.ValueTransformer;

@LambdaHandler(
        lambdaName = "api_handler",
        roleName = "api_handler-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        runtime = DeploymentRuntime.JAVA11,
        timeout = 60,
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
public class ApiHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private static final ObjectMapper MAPPER = new ObjectMapper();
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
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent input, Context context) {
        String resource = input.getResource();
        String method = input.getHttpMethod();
        Map<String, String> pathParams = input.getPathParameters() != null ? input.getPathParameters() : new HashMap<>();
        String body = input.getBody();

        context.getLogger().log("Resource: " + resource + " Method: " + method);

        try {
            if ("/initdb".equals(resource) && "POST".equalsIgnoreCase(method)) {
                return initDb();
            }
            if ("/shipments".equals(resource) && "POST".equalsIgnoreCase(method)) {
                return createShipment(body);
            }
            if ("/shipments/{shipmentId}".equals(resource)) {
                String id = pathParams.get("shipmentId");
                if ("GET".equalsIgnoreCase(method)) return getShipment(id);
                if ("PATCH".equalsIgnoreCase(method)) return updateShipment(id, body);
                if ("DELETE".equalsIgnoreCase(method)) return deleteShipment(id);
            }
            if ("/carriers".equals(resource) && "POST".equalsIgnoreCase(method)) {
                return createCarrier(body);
            }
            if ("/carriers/{carrierId}".equals(resource)) {
                String id = pathParams.get("carrierId");
                if ("GET".equalsIgnoreCase(method)) return getCarrier(id);
                if ("PATCH".equalsIgnoreCase(method)) return updateCarrier(id, body);
                if ("DELETE".equalsIgnoreCase(method)) return deleteCarrier(id);
            }
            if ("/statusupdates".equals(resource) && "POST".equalsIgnoreCase(method)) {
                return createStatusUpdate(body);
            }
            if ("/statusupdates/{shipmentId}".equals(resource) && "GET".equalsIgnoreCase(method)) {
                return getStatusUpdates(pathParams.get("shipmentId"));
            }
            return response(400, "{\"message\":\"Bad request: unsupported resource/method\"}");
        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            e.printStackTrace();
            return response(500, "{\"message\":\"" + escape(e.getMessage()) + "\"}");
        }
    }

    private APIGatewayProxyResponseEvent initDb() throws Exception {
        try (Connection conn = getConnection(); Statement st = conn.createStatement()) {
            st.executeUpdate("SET FOREIGN_KEY_CHECKS=0");
            st.executeUpdate("DROP TABLE IF EXISTS status_updates");
            st.executeUpdate("DROP TABLE IF EXISTS shipments");
            st.executeUpdate("DROP TABLE IF EXISTS carriers");
            st.executeUpdate("SET FOREIGN_KEY_CHECKS=1");
            st.executeUpdate("CREATE TABLE shipments (" +
                    "shipment_id VARCHAR(50) PRIMARY KEY," +
                    "order_id VARCHAR(50)," +
                    "origin VARCHAR(100)," +
                    "destination VARCHAR(100)," +
                    "weight_kg DECIMAL(10,2)," +
                    "created_at TIMESTAMP(6) NULL DEFAULT NULL)");
            st.executeUpdate("CREATE TABLE carriers (" +
                    "carrier_id VARCHAR(50) PRIMARY KEY," +
                    "name VARCHAR(100)," +
                    "email VARCHAR(100)," +
                    "phone VARCHAR(20)," +
                    "is_active BOOLEAN)");
            st.executeUpdate("CREATE TABLE status_updates (" +
                    "update_id INT AUTO_INCREMENT PRIMARY KEY," +
                    "shipment_id VARCHAR(50)," +
                    "carrier_id VARCHAR(50)," +
                    "status ENUM('CREATED','IN_TRANSIT','DELAYED','DELIVERED','CANCELLED')," +
                    "location VARCHAR(100)," +
                    "notes TEXT," +
                    "timestamp TIMESTAMP(6) NULL DEFAULT NULL," +
                    "FOREIGN KEY (shipment_id) REFERENCES shipments(shipment_id)," +
                    "FOREIGN KEY (carrier_id) REFERENCES carriers(carrier_id))");
        }
        return response(200, "{\"message\":\"Initialization is successful\"}");
    }

    private APIGatewayProxyResponseEvent createShipment(String body) throws Exception {
        JsonNode n = MAPPER.readTree(body);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO shipments(shipment_id,order_id,origin,destination,weight_kg,created_at) VALUES (?,?,?,?,?,UTC_TIMESTAMP(6))")) {
            ps.setString(1, n.path("shipment_id").asText());
            ps.setString(2, n.path("order_id").asText());
            ps.setString(3, n.path("origin").asText());
            ps.setString(4, n.path("destination").asText());
            ps.setBigDecimal(5, new java.math.BigDecimal(n.path("weight_kg").asText("0")));
            ps.executeUpdate();
        }
        return response(201, "{\"message\":\"Shipment created\"}");
    }

    private APIGatewayProxyResponseEvent getShipment(String id) throws Exception {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT shipment_id,order_id,origin,destination,weight_kg,created_at FROM shipments WHERE shipment_id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return response(404, "{\"message\":\"Not found\"}");
                ObjectNode o = MAPPER.createObjectNode();
                o.put("shipment_id", rs.getString(1));
                o.put("order_id", rs.getString(2));
                o.put("origin", rs.getString(3));
                o.put("destination", rs.getString(4));
                o.put("weight_kg", rs.getBigDecimal(5));
                java.sql.Timestamp ts = rs.getTimestamp(6);
                o.put("created_at", ts == null ? null : formatUtc(ts));
                return response(200, MAPPER.writeValueAsString(o));
            }
        }
    }

    private APIGatewayProxyResponseEvent updateShipment(String id, String body) throws Exception {
        JsonNode n = MAPPER.readTree(body);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE shipments SET order_id=?,origin=?,destination=?,weight_kg=? WHERE shipment_id=?")) {
            ps.setString(1, n.path("order_id").asText());
            ps.setString(2, n.path("origin").asText());
            ps.setString(3, n.path("destination").asText());
            ps.setBigDecimal(4, new java.math.BigDecimal(n.path("weight_kg").asText("0")));
            ps.setString(5, id);
            ps.executeUpdate();
        }
        return response(200, "{\"message\":\"Shipment updated\"}");
    }

    private APIGatewayProxyResponseEvent deleteShipment(String id) throws Exception {
        try (Connection c = getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM status_updates WHERE shipment_id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM shipments WHERE shipment_id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
        return response(200, "{\"message\":\"Shipment deleted\"}");
    }

    private APIGatewayProxyResponseEvent createCarrier(String body) throws Exception {
        JsonNode n = MAPPER.readTree(body);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO carriers(carrier_id,name,email,phone,is_active) VALUES (?,?,?,?,?)")) {
            ps.setString(1, n.path("carrier_id").asText());
            ps.setString(2, n.path("name").asText());
            ps.setString(3, n.path("email").asText());
            ps.setString(4, n.path("phone").asText());
            ps.setBoolean(5, n.path("is_active").asBoolean(false));
            ps.executeUpdate();
        }
        return response(201, "{\"message\":\"Carrier created\"}");
    }

    private APIGatewayProxyResponseEvent getCarrier(String id) throws Exception {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT carrier_id,name,email,phone,is_active FROM carriers WHERE carrier_id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return response(404, "{\"message\":\"Not found\"}");
                ObjectNode o = MAPPER.createObjectNode();
                o.put("carrier_id", rs.getString(1));
                o.put("name", rs.getString(2));
                o.put("email", rs.getString(3));
                o.put("phone", rs.getString(4));
                o.put("is_active", rs.getBoolean(5));
                return response(200, MAPPER.writeValueAsString(o));
            }
        }
    }

    private APIGatewayProxyResponseEvent updateCarrier(String id, String body) throws Exception {
        JsonNode n = MAPPER.readTree(body);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "UPDATE carriers SET name=?,email=?,phone=?,is_active=? WHERE carrier_id=?")) {
            ps.setString(1, n.path("name").asText());
            ps.setString(2, n.path("email").asText());
            ps.setString(3, n.path("phone").asText());
            ps.setBoolean(4, n.path("is_active").asBoolean(false));
            ps.setString(5, id);
            ps.executeUpdate();
        }
        return response(200, "{\"message\":\"Carrier updated\"}");
    }

    private APIGatewayProxyResponseEvent deleteCarrier(String id) throws Exception {
        try (Connection c = getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM status_updates WHERE carrier_id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM carriers WHERE carrier_id=?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            }
        }
        return response(200, "{\"message\":\"Carrier deleted\"}");
    }

    private APIGatewayProxyResponseEvent createStatusUpdate(String body) throws Exception {
        JsonNode n = MAPPER.readTree(body);
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO status_updates(shipment_id,carrier_id,status,location,notes,timestamp) VALUES (?,?,?,?,?,UTC_TIMESTAMP(6))")) {
            ps.setString(1, n.path("shipment_id").asText());
            ps.setString(2, n.path("carrier_id").asText());
            ps.setString(3, n.path("status").asText());
            ps.setString(4, n.path("location").asText());
            ps.setString(5, n.path("notes").asText());
            ps.executeUpdate();
        }
        return response(201, "{\"message\":\"Status update created\"}");
    }

    private APIGatewayProxyResponseEvent getStatusUpdates(String shipmentId) throws Exception {
        try (Connection c = getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT update_id,shipment_id,carrier_id,status,location,notes,timestamp FROM status_updates WHERE shipment_id=?")) {
            ps.setString(1, shipmentId);
            try (ResultSet rs = ps.executeQuery()) {
                ArrayNode arr = MAPPER.createArrayNode();
                while (rs.next()) {
                    ObjectNode o = MAPPER.createObjectNode();
                    o.put("update_id", rs.getInt(1));
                    o.put("shipment_id", rs.getString(2));
                    o.put("carrier_id", rs.getString(3));
                    o.put("status", rs.getString(4));
                    o.put("location", rs.getString(5));
                    o.put("notes", rs.getString(6));
                    java.sql.Timestamp ts = rs.getTimestamp(7);
                    o.put("timestamp", ts == null ? null : formatUtc(ts));
                    arr.add(o);
                }
                return response(200, MAPPER.writeValueAsString(arr));
            }
        }
    }

    private APIGatewayProxyResponseEvent response(int status, String body) {
        APIGatewayProxyResponseEvent r = new APIGatewayProxyResponseEvent();
        r.setStatusCode(status);
        r.setHeaders(Map.of("Content-Type", "application/json"));
        r.setBody(body);
        r.setIsBase64Encoded(false);
        return r;
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String formatUtc(java.sql.Timestamp ts) {
        java.time.LocalDateTime ldt = java.time.LocalDateTime.ofInstant(
            ts.toInstant(), java.time.ZoneOffset.UTC);
        return ldt.format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSSSS"));
    }
}