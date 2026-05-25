package com.task12;

import com.amazonaws.services.cognitoidp.AWSCognitoIdentityProvider;
import com.amazonaws.services.cognitoidp.AWSCognitoIdentityProviderClientBuilder;
import com.amazonaws.services.cognitoidp.model.*;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.document.*;
import com.amazonaws.services.dynamodbv2.document.spec.ScanSpec;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.*;

@LambdaHandler(
    lambdaName = "api_handler",
    roleName = "api_handler-role",
    isPublishVersion = true,
    aliasName = "${lambdas_alias_name}",
    logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED,
    memory = 512
)
@EnvironmentVariables(value = {
    @EnvironmentVariable(key = "tables_table", value = "${tables_table}"),
    @EnvironmentVariable(key = "reservations_table", value = "${reservations_table}"),
    @EnvironmentVariable(key = "booking_userpool", value = "${booking_userpool}")
})
public class ApiHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final AmazonDynamoDB dynamoClient = AmazonDynamoDBClientBuilder.defaultClient();
    private final DynamoDB dynamoDB = new DynamoDB(dynamoClient);
    private final AWSCognitoIdentityProvider cognitoClient = AWSCognitoIdentityProviderClientBuilder.defaultClient();

    private final String tablesTableName = System.getenv("tables_table");
    private final String reservationsTableName = System.getenv("reservations_table");
    private final String userPoolName = System.getenv("booking_userpool");

    // Resolved lazily
    private String userPoolId = null;
    private String userPoolClientId = null;

    @Override
    @SuppressWarnings("unchecked")
    public Map<String, Object> handleRequest(Map<String, Object> event, Context context) {
        try {
            String method = (String) event.get("httpMethod");
            String path = (String) event.get("path");
            String body = (String) event.get("body");
            Map<String, String> pathParams = (Map<String, String>) event.get("pathParameters");

            context.getLogger().log("Method: " + method + " Path: " + path);

            if ("POST".equals(method) && "/signup".equals(path)) {
                return handleSignup(body, context);
            } else if ("POST".equals(method) && "/signin".equals(path)) {
                return handleSignin(body, context);
            } else if ("GET".equals(method) && "/tables".equals(path)) {
                return handleGetTables(context);
            } else if ("POST".equals(method) && "/tables".equals(path)) {
                return handlePostTable(body, context);
            } else if ("GET".equals(method) && path != null && path.matches("/tables/\\d+")) {
                String tableId = pathParams != null ? pathParams.get("tableId") : path.substring("/tables/".length());
                return handleGetTableById(tableId, context);
            } else if ("GET".equals(method) && "/reservations".equals(path)) {
                return handleGetReservations(context);
            } else if ("POST".equals(method) && "/reservations".equals(path)) {
                return handlePostReservation(body, context);
            } else {
                return response(400, Map.of("message", "Unknown route: " + method + " " + path));
            }
        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            return response(400, Map.of("message", e.getMessage() != null ? e.getMessage() : "Error"));
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> handleSignup(String body, Context context) throws Exception {
        Map<String, Object> req = objectMapper.readValue(body, Map.class);
        String firstName = (String) req.get("firstName");
        String lastName = (String) req.get("lastName");
        String email = (String) req.get("email");
        String password = (String) req.get("password");

        if (email == null || password == null || firstName == null || lastName == null) {
            return response(400, Map.of("message", "Missing required fields"));
        }

        String poolId = getUserPoolId(context);

        AdminCreateUserRequest createReq = new AdminCreateUserRequest()
            .withUserPoolId(poolId)
            .withUsername(email)
            .withTemporaryPassword(password)
            .withUserAttributes(
                new AttributeType().withName("email").withValue(email),
                new AttributeType().withName("given_name").withValue(firstName),
                new AttributeType().withName("family_name").withValue(lastName),
                new AttributeType().withName("email_verified").withValue("true")
            )
            .withMessageAction(MessageActionType.SUPPRESS);
        cognitoClient.adminCreateUser(createReq);

        AdminSetUserPasswordRequest setPassReq = new AdminSetUserPasswordRequest()
            .withUserPoolId(poolId)
            .withUsername(email)
            .withPassword(password)
            .withPermanent(true);
        cognitoClient.adminSetUserPassword(setPassReq);

        return response(200, Map.of("message", "User created successfully"));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> handleSignin(String body, Context context) throws Exception {
        Map<String, Object> req = objectMapper.readValue(body, Map.class);
        String email = (String) req.get("email");
        String password = (String) req.get("password");

        if (email == null || password == null) {
            return response(400, Map.of("message", "Missing email or password"));
        }

        String poolId = getUserPoolId(context);
        String clientId = getUserPoolClientId(poolId, context);

        Map<String, String> authParams = new HashMap<>();
        authParams.put("USERNAME", email);
        authParams.put("PASSWORD", password);

        String idToken = null;
        Exception lastError = null;

        // Try ADMIN_NO_SRP_AUTH first
        try {
            AdminInitiateAuthRequest authReq = new AdminInitiateAuthRequest()
                .withUserPoolId(poolId)
                .withClientId(clientId)
                .withAuthFlow(AuthFlowType.ADMIN_NO_SRP_AUTH)
                .withAuthParameters(authParams);
            AdminInitiateAuthResult authResult = cognitoClient.adminInitiateAuth(authReq);
            idToken = authResult.getAuthenticationResult() != null
                ? authResult.getAuthenticationResult().getIdToken() : null;
        } catch (Exception e) {
            lastError = e;
            context.getLogger().log("ADMIN_NO_SRP_AUTH failed: " + e.getMessage());
        }

        // Fallback: ADMIN_USER_PASSWORD_AUTH
        if (idToken == null) {
            try {
                AdminInitiateAuthRequest authReq = new AdminInitiateAuthRequest()
                    .withUserPoolId(poolId)
                    .withClientId(clientId)
                    .withAuthFlow(AuthFlowType.ADMIN_USER_PASSWORD_AUTH)
                    .withAuthParameters(authParams);
                AdminInitiateAuthResult authResult = cognitoClient.adminInitiateAuth(authReq);
                idToken = authResult.getAuthenticationResult() != null
                    ? authResult.getAuthenticationResult().getIdToken() : null;
            } catch (Exception e) {
                lastError = e;
                context.getLogger().log("ADMIN_USER_PASSWORD_AUTH failed: " + e.getMessage());
            }
        }

        // Fallback: USER_PASSWORD_AUTH (client-side, no admin)
        if (idToken == null) {
            try {
                InitiateAuthRequest authReq = new InitiateAuthRequest()
                    .withClientId(clientId)
                    .withAuthFlow(AuthFlowType.USER_PASSWORD_AUTH)
                    .withAuthParameters(authParams);
                InitiateAuthResult authResult = cognitoClient.initiateAuth(authReq);
                idToken = authResult.getAuthenticationResult() != null
                    ? authResult.getAuthenticationResult().getIdToken() : null;
            } catch (Exception e) {
                lastError = e;
                context.getLogger().log("USER_PASSWORD_AUTH failed: " + e.getMessage());
            }
        }

        if (idToken == null) {
            String msg = lastError != null && lastError.getMessage() != null
                ? lastError.getMessage() : "Authentication failed";
            return response(400, Map.of("message", msg));
        }

        return response(200, Map.of("idToken", idToken));
    }

    private Map<String, Object> handleGetTables(Context context) throws Exception {
        Table table = dynamoDB.getTable(tablesTableName);
        ItemCollection<ScanOutcome> items = table.scan(new ScanSpec());

        List<Map<String, Object>> tablesList = new ArrayList<>();
        for (Item item : items) {
            tablesList.add(itemToTableMap(item));
        }
        tablesList.sort(Comparator.comparingInt(t -> (Integer) t.get("id")));

        return response(200, Map.of("tables", tablesList));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> handlePostTable(String body, Context context) throws Exception {
        Map<String, Object> req = objectMapper.readValue(body, Map.class);
        int id = ((Number) req.get("id")).intValue();
        int number = ((Number) req.get("number")).intValue();
        int places = ((Number) req.get("places")).intValue();
        boolean isVip = (Boolean) req.get("isVip");

        Table table = dynamoDB.getTable(tablesTableName);
        Item item = new Item()
            .withPrimaryKey("id", id)
            .withInt("number", number)
            .withInt("places", places)
            .withBoolean("isVip", isVip);

        if (req.containsKey("minOrder") && req.get("minOrder") != null) {
            item.withInt("minOrder", ((Number) req.get("minOrder")).intValue());
        }

        table.putItem(item);
        return response(200, Map.of("id", id));
    }

    private Map<String, Object> handleGetTableById(String tableIdStr, Context context) throws Exception {
        int tableId = Integer.parseInt(tableIdStr);
        Table table = dynamoDB.getTable(tablesTableName);
        Item item = table.getItem("id", tableId);

        if (item == null) {
            return response(400, Map.of("message", "Table not found: " + tableId));
        }
        return response(200, itemToTableMap(item));
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> handlePostReservation(String body, Context context) throws Exception {
        Map<String, Object> req = objectMapper.readValue(body, Map.class);
        int tableNumber = ((Number) req.get("tableNumber")).intValue();
        String clientName = (String) req.get("clientName");
        String phoneNumber = (String) req.get("phoneNumber");
        String date = (String) req.get("date");
        String slotTimeStart = (String) req.get("slotTimeStart");
        String slotTimeEnd = (String) req.get("slotTimeEnd");

        // Validate table exists
        Table tablesTable = dynamoDB.getTable(tablesTableName);
        ItemCollection<ScanOutcome> scan = tablesTable.scan(new ScanSpec());
        boolean tableFound = false;
        for (Item item : scan) {
            if (item.getInt("number") == tableNumber) {
                tableFound = true;
                break;
            }
        }
        if (!tableFound) {
            return response(400, Map.of("message", "Table not found with number: " + tableNumber));
        }

        // Check for conflicting reservations
        Table reservationsTable = dynamoDB.getTable(reservationsTableName);
        ItemCollection<ScanOutcome> existingReservations = reservationsTable.scan(new ScanSpec());
        for (Item existing : existingReservations) {
            if (existing.getInt("tableNumber") == tableNumber
                && existing.getString("date").equals(date)) {
                String existStart = existing.getString("slotTimeStart");
                String existEnd = existing.getString("slotTimeEnd");
                if (timesOverlap(slotTimeStart, slotTimeEnd, existStart, existEnd)) {
                    return response(400, Map.of("message", "Conflicting reservation exists"));
                }
            }
        }

        String reservationId = UUID.randomUUID().toString();
        Item item = new Item()
            .withPrimaryKey("id", reservationId)
            .withInt("tableNumber", tableNumber)
            .withString("clientName", clientName)
            .withString("phoneNumber", phoneNumber)
            .withString("date", date)
            .withString("slotTimeStart", slotTimeStart)
            .withString("slotTimeEnd", slotTimeEnd);

        reservationsTable.putItem(item);
        return response(200, Map.of("reservationId", reservationId));
    }

    private Map<String, Object> handleGetReservations(Context context) throws Exception {
        Table table = dynamoDB.getTable(reservationsTableName);
        ItemCollection<ScanOutcome> items = table.scan(new ScanSpec());

        List<Map<String, Object>> list = new ArrayList<>();
        for (Item item : items) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("tableNumber", item.getInt("tableNumber"));
            r.put("clientName", item.getString("clientName"));
            r.put("phoneNumber", item.getString("phoneNumber"));
            r.put("date", item.getString("date"));
            r.put("slotTimeStart", item.getString("slotTimeStart"));
            r.put("slotTimeEnd", item.getString("slotTimeEnd"));
            list.add(r);
        }
        return response(200, Map.of("reservations", list));
    }

    // ----- Helpers -----

    private Map<String, Object> itemToTableMap(Item item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", item.getInt("id"));
        map.put("number", item.getInt("number"));
        map.put("places", item.getInt("places"));
        map.put("isVip", item.getBoolean("isVip"));
        if (item.isPresent("minOrder")) {
            map.put("minOrder", item.getInt("minOrder"));
        }
        return map;
    }

    private boolean timesOverlap(String start1, String end1, String start2, String end2) {
        return start1.compareTo(end2) < 0 && start2.compareTo(end1) < 0;
    }

    private synchronized String getUserPoolId(Context context) {
        if (userPoolId != null) return userPoolId;

        ListUserPoolsRequest req = new ListUserPoolsRequest().withMaxResults(60);
        ListUserPoolsResult result = cognitoClient.listUserPools(req);

        // Try exact name match first
        for (UserPoolDescriptionType pool : result.getUserPools()) {
            if (pool.getName().equals(userPoolName)) {
                userPoolId = pool.getId();
                context.getLogger().log("Resolved User Pool ID (exact): " + userPoolId);
                return userPoolId;
            }
        }
        // Fallback: contains the logical pool name (handles prefix/suffix mismatch)
        String suffix = "simple-booking-userpool";
        for (UserPoolDescriptionType pool : result.getUserPools()) {
            if (pool.getName().contains(suffix)) {
                userPoolId = pool.getId();
                context.getLogger().log("Resolved User Pool ID (contains): " + userPoolId + " name=" + pool.getName());
                return userPoolId;
            }
        }
        throw new RuntimeException("User pool not found matching: " + userPoolName);
    }

    private synchronized String getUserPoolClientId(String poolId, Context context) {
        if (userPoolClientId != null) return userPoolClientId;

        ListUserPoolClientsRequest req = new ListUserPoolClientsRequest()
            .withUserPoolId(poolId)
            .withMaxResults(60);
        ListUserPoolClientsResult result = cognitoClient.listUserPoolClients(req);
        if (!result.getUserPoolClients().isEmpty()) {
            userPoolClientId = result.getUserPoolClients().get(0).getClientId();
            context.getLogger().log("Resolved User Pool Client ID: " + userPoolClientId);
            return userPoolClientId;
        }
        throw new RuntimeException("No user pool clients found for pool: " + poolId);
    }

    private Map<String, Object> response(int statusCode, Object body) {
        try {
            Map<String, Object> response = new LinkedHashMap<>();
            response.put("statusCode", statusCode);
            response.put("headers", Map.of("Content-Type", "application/json"));
            response.put("body", objectMapper.writeValueAsString(body));
            return response;
        } catch (Exception e) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("statusCode", 500);
            err.put("body", "{\"message\":\"Serialization error\"}");
            return err;
        }
    }
}




