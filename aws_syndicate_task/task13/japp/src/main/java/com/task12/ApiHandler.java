package com.task12;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyRequestEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayProxyResponseEvent;
import com.amazonaws.services.cognitoidp.AWSCognitoIdentityProvider;
import com.amazonaws.services.cognitoidp.AWSCognitoIdentityProviderClientBuilder;
import com.amazonaws.services.cognitoidp.model.*;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.model.*;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.model.RetentionSetting;

import java.util.*;
import java.util.regex.Pattern;

@LambdaHandler(
    lambdaName = "api_handler",
    roleName = "api_handler-role",
    isPublishVersion = true,
    aliasName = "${lambdas_alias_name}",
    logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@EnvironmentVariables(value = {
    @EnvironmentVariable(key = "region", value = "${region}"),
    @EnvironmentVariable(key = "tables_table", value = "${tables_table}"),
    @EnvironmentVariable(key = "reservations_table", value = "${reservations_table}"),
    @EnvironmentVariable(key = "booking_userpool", value = "${booking_userpool}")
})
public class ApiHandler implements RequestHandler<APIGatewayProxyRequestEvent, APIGatewayProxyResponseEvent> {

    private final Gson gson = new GsonBuilder().create();
    private final AmazonDynamoDB dynamoDb;
    private final AWSCognitoIdentityProvider cognitoClient;
    private final String region;
    private final String tablesTable;
    private final String reservationsTable;
    private final String userPoolName;

    public ApiHandler() {
        this.region = System.getenv("region");
        this.tablesTable = System.getenv("tables_table");
        this.reservationsTable = System.getenv("reservations_table");
        this.userPoolName = System.getenv("booking_userpool");
        this.dynamoDb = AmazonDynamoDBClientBuilder.standard()
                .withRegion(region)
                .build();
        this.cognitoClient = AWSCognitoIdentityProviderClientBuilder.standard()
                .withRegion(region)
                .build();
    }

    @Override
    public APIGatewayProxyResponseEvent handleRequest(APIGatewayProxyRequestEvent request, Context context) {
        context.getLogger().log("Request received: " + request.getPath() + " " + request.getHttpMethod());
        context.getLogger().log("Body: " + request.getBody());

        try {
            String path = request.getPath();
            String method = request.getHttpMethod();

            if ("/signup".equals(path) && "POST".equals(method)) {
                return handleSignup(request, context);
            } else if ("/signin".equals(path) && "POST".equals(method)) {
                return handleSignin(request, context);
            } else if ("/tables".equals(path) && "GET".equals(method)) {
                return handleGetTables(context);
            } else if ("/tables".equals(path) && "POST".equals(method)) {
                return handleCreateTable(request, context);
            } else if (path != null && path.matches("/tables/\\d+") && "GET".equals(method)) {
                String tableId = path.substring(path.lastIndexOf("/") + 1);
                return handleGetTableById(tableId, context);
            } else if ("/reservations".equals(path) && "GET".equals(method)) {
                return handleGetReservations(context);
            } else if ("/reservations".equals(path) && "POST".equals(method)) {
                return handleCreateReservation(request, context);
            }

            return createResponse(400, Map.of("error", "Unknown path or method"));
        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleSignup(APIGatewayProxyRequestEvent request, Context context) {
        try {
            Map<String, Object> body = gson.fromJson(request.getBody(), Map.class);
            String firstName = (String) body.get("firstName");
            String lastName = (String) body.get("lastName");
            String email = (String) body.get("email");
            String password = (String) body.get("password");

            context.getLogger().log("Signup request for email: " + email);

            // Validate email
            if (!isValidEmail(email)) {
                return createResponse(400, Map.of("error", "Invalid email format"));
            }

            // Validate password
            if (!isValidPassword(password)) {
                return createResponse(400, Map.of("error", "Invalid password format"));
            }

            String userPoolId = getUserPoolId(context);
            context.getLogger().log("UserPoolId: " + userPoolId);

            // Create user
            AdminCreateUserRequest createUserRequest = new AdminCreateUserRequest()
                    .withUserPoolId(userPoolId)
                    .withUsername(email)
                    .withUserAttributes(
                            new AttributeType().withName("email").withValue(email),
                            new AttributeType().withName("given_name").withValue(firstName),
                            new AttributeType().withName("family_name").withValue(lastName),
                            new AttributeType().withName("email_verified").withValue("true")
                    )
                    .withTemporaryPassword(password)
                    .withMessageAction("SUPPRESS");

            cognitoClient.adminCreateUser(createUserRequest);
            context.getLogger().log("User created successfully");

            // Set permanent password
            AdminSetUserPasswordRequest setPasswordRequest = new AdminSetUserPasswordRequest()
                    .withUserPoolId(userPoolId)
                    .withUsername(email)
                    .withPassword(password)
                    .withPermanent(true);

            cognitoClient.adminSetUserPassword(setPasswordRequest);
            context.getLogger().log("Password set successfully");

            return createResponse(200, Map.of("message", "User has been successfully signed up."));
        } catch (UsernameExistsException e) {
            context.getLogger().log("Username exists: " + e.getMessage());
            return createResponse(400, Map.of("error", "User already exists"));
        } catch (Exception e) {
            context.getLogger().log("Signup error: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleSignin(APIGatewayProxyRequestEvent request, Context context) {
        try {
            Map<String, Object> body = gson.fromJson(request.getBody(), Map.class);
            String email = (String) body.get("email");
            String password = (String) body.get("password");

            context.getLogger().log("Signin request for email: " + email);

            String userPoolId = getUserPoolId(context);
            String clientId = getClientId(userPoolId, context);

            context.getLogger().log("UserPoolId: " + userPoolId + ", ClientId: " + clientId);

            Map<String, String> authParams = new HashMap<>();
            authParams.put("USERNAME", email);
            authParams.put("PASSWORD", password);

            AdminInitiateAuthRequest authRequest = new AdminInitiateAuthRequest()
                    .withAuthFlow(AuthFlowType.ADMIN_USER_PASSWORD_AUTH)
                    .withUserPoolId(userPoolId)
                    .withClientId(clientId)
                    .withAuthParameters(authParams);

            AdminInitiateAuthResult authResult = cognitoClient.adminInitiateAuth(authRequest);

            if (authResult.getChallengeName() != null) {
                context.getLogger().log("Challenge: " + authResult.getChallengeName());
                return createResponse(400, Map.of("error", "Authentication challenge required"));
            }

            String idToken = authResult.getAuthenticationResult().getIdToken();
            context.getLogger().log("Signin successful");

            return createResponse(200, Map.of("idToken", idToken));
        } catch (NotAuthorizedException e) {
            context.getLogger().log("Not authorized: " + e.getMessage());
            return createResponse(400, Map.of("error", "Invalid credentials"));
        } catch (UserNotFoundException e) {
            context.getLogger().log("User not found: " + e.getMessage());
            return createResponse(400, Map.of("error", "User not found"));
        } catch (Exception e) {
            context.getLogger().log("Signin error: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleGetTables(Context context) {
        try {
            context.getLogger().log("Getting all tables from: " + tablesTable);
            ScanRequest scanRequest = new ScanRequest().withTableName(tablesTable);
            ScanResult result = dynamoDb.scan(scanRequest);

            List<Map<String, Object>> tables = new ArrayList<>();
            for (Map<String, AttributeValue> item : result.getItems()) {
                tables.add(convertToTableResponse(item));
            }

            context.getLogger().log("Found " + tables.size() + " tables");
            return createResponse(200, Map.of("tables", tables));
        } catch (Exception e) {
            context.getLogger().log("Error getting tables: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleCreateTable(APIGatewayProxyRequestEvent request, Context context) {
        try {
            Map<String, Object> body = gson.fromJson(request.getBody(), Map.class);
            int id = ((Number) body.get("id")).intValue();
            int number = ((Number) body.get("number")).intValue();
            int places = ((Number) body.get("places")).intValue();
            boolean isVip = (Boolean) body.get("isVip");
            Integer minOrder = body.containsKey("minOrder") ? ((Number) body.get("minOrder")).intValue() : null;

            context.getLogger().log("Creating table with id: " + id);

            Map<String, AttributeValue> item = new HashMap<>();
            item.put("id", new AttributeValue().withN(String.valueOf(id)));
            item.put("number", new AttributeValue().withN(String.valueOf(number)));
            item.put("places", new AttributeValue().withN(String.valueOf(places)));
            item.put("isVip", new AttributeValue().withBOOL(isVip));
            if (minOrder != null) {
                item.put("minOrder", new AttributeValue().withN(String.valueOf(minOrder)));
            }

            PutItemRequest putRequest = new PutItemRequest()
                    .withTableName(tablesTable)
                    .withItem(item);
            dynamoDb.putItem(putRequest);

            context.getLogger().log("Table created successfully");

            Map<String, Object> response = new HashMap<>();
            response.put("id", id);

            return createResponse(200, response);
        } catch (Exception e) {
            context.getLogger().log("Error creating table: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleGetTableById(String tableId, Context context) {
        try {
            context.getLogger().log("Getting table by id: " + tableId);

            Map<String, AttributeValue> key = new HashMap<>();
            key.put("id", new AttributeValue().withN(tableId));

            GetItemRequest getRequest = new GetItemRequest()
                    .withTableName(tablesTable)
                    .withKey(key);
            GetItemResult result = dynamoDb.getItem(getRequest);

            if (result.getItem() == null || result.getItem().isEmpty()) {
                context.getLogger().log("Table not found");
                return createResponse(400, Map.of("error", "Table not found"));
            }

            Map<String, Object> table = convertToTableResponse(result.getItem());
            context.getLogger().log("Table found: " + table);
            return createResponse(200, table);
        } catch (Exception e) {
            context.getLogger().log("Error getting table: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleGetReservations(Context context) {
        try {
            context.getLogger().log("Getting all reservations from: " + reservationsTable);
            ScanRequest scanRequest = new ScanRequest().withTableName(reservationsTable);
            ScanResult result = dynamoDb.scan(scanRequest);

            List<Map<String, Object>> reservations = new ArrayList<>();
            for (Map<String, AttributeValue> item : result.getItems()) {
                reservations.add(convertToReservationResponse(item));
            }

            context.getLogger().log("Found " + reservations.size() + " reservations");
            return createResponse(200, Map.of("reservations", reservations));
        } catch (Exception e) {
            context.getLogger().log("Error getting reservations: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private APIGatewayProxyResponseEvent handleCreateReservation(APIGatewayProxyRequestEvent request, Context context) {
        try {
            Map<String, Object> body = gson.fromJson(request.getBody(), Map.class);
            int tableNumber = ((Number) body.get("tableNumber")).intValue();
            String clientName = (String) body.get("clientName");
            String phoneNumber = (String) body.get("phoneNumber");
            String date = (String) body.get("date");
            String slotTimeStart = (String) body.get("slotTimeStart");
            String slotTimeEnd = (String) body.get("slotTimeEnd");

            context.getLogger().log("Creating reservation for table: " + tableNumber);

            // Check if table exists
            if (!tableExists(tableNumber, context)) {
                context.getLogger().log("Table does not exist: " + tableNumber);
                return createResponse(400, Map.of("error", "Table not found"));
            }

            // Check for overlapping reservations
            if (hasOverlappingReservation(tableNumber, date, slotTimeStart, slotTimeEnd, context)) {
                context.getLogger().log("Overlapping reservation found");
                return createResponse(400, Map.of("error", "Conflicting reservation"));
            }

            String reservationId = UUID.randomUUID().toString();

            Map<String, AttributeValue> item = new HashMap<>();
            item.put("id", new AttributeValue().withS(reservationId));
            item.put("tableNumber", new AttributeValue().withN(String.valueOf(tableNumber)));
            item.put("clientName", new AttributeValue().withS(clientName));
            item.put("phoneNumber", new AttributeValue().withS(phoneNumber));
            item.put("date", new AttributeValue().withS(date));
            item.put("slotTimeStart", new AttributeValue().withS(slotTimeStart));
            item.put("slotTimeEnd", new AttributeValue().withS(slotTimeEnd));

            PutItemRequest putRequest = new PutItemRequest()
                    .withTableName(reservationsTable)
                    .withItem(item);
            dynamoDb.putItem(putRequest);

            context.getLogger().log("Reservation created with id: " + reservationId);

            return createResponse(200, Map.of("reservationId", reservationId));
        } catch (Exception e) {
            context.getLogger().log("Error creating reservation: " + e.getMessage());
            e.printStackTrace();
            return createResponse(400, Map.of("error", e.getMessage()));
        }
    }

    private boolean tableExists(int tableNumber, Context context) {
        try {
            ScanRequest scanRequest = new ScanRequest()
                    .withTableName(tablesTable)
                    .withFilterExpression("#n = :number")
                    .withExpressionAttributeNames(Map.of("#n", "number"))
                    .withExpressionAttributeValues(Map.of(":number", new AttributeValue().withN(String.valueOf(tableNumber))));
            ScanResult result = dynamoDb.scan(scanRequest);
            return !result.getItems().isEmpty();
        } catch (Exception e) {
            context.getLogger().log("Error checking table existence: " + e.getMessage());
            return false;
        }
    }

    private boolean hasOverlappingReservation(int tableNumber, String date, String slotTimeStart, String slotTimeEnd, Context context) {
        try {
            ScanRequest scanRequest = new ScanRequest()
                    .withTableName(reservationsTable)
                    .withFilterExpression("tableNumber = :tableNumber AND #date = :date")
                    .withExpressionAttributeNames(Map.of("#date", "date"))
                    .withExpressionAttributeValues(Map.of(
                            ":tableNumber", new AttributeValue().withN(String.valueOf(tableNumber)),
                            ":date", new AttributeValue().withS(date)
                    ));
            ScanResult result = dynamoDb.scan(scanRequest);

            for (Map<String, AttributeValue> item : result.getItems()) {
                String existingStart = item.get("slotTimeStart").getS();
                String existingEnd = item.get("slotTimeEnd").getS();

                // Check for overlap
                if (timesOverlap(slotTimeStart, slotTimeEnd, existingStart, existingEnd)) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            context.getLogger().log("Error checking overlapping reservations: " + e.getMessage());
            return false;
        }
    }

    private boolean timesOverlap(String start1, String end1, String start2, String end2) {
        // Convert HH:MM to minutes for easy comparison
        int s1 = timeToMinutes(start1);
        int e1 = timeToMinutes(end1);
        int s2 = timeToMinutes(start2);
        int e2 = timeToMinutes(end2);

        // Check if ranges overlap
        return s1 < e2 && s2 < e1;
    }

    private int timeToMinutes(String time) {
        String[] parts = time.split(":");
        return Integer.parseInt(parts[0]) * 60 + Integer.parseInt(parts[1]);
    }

    private String getUserPoolId(Context context) {
        ListUserPoolsRequest listRequest = new ListUserPoolsRequest().withMaxResults(60);
        ListUserPoolsResult result = cognitoClient.listUserPools(listRequest);

        for (UserPoolDescriptionType pool : result.getUserPools()) {
            context.getLogger().log("Found pool: " + pool.getName());
            if (pool.getName().contains(userPoolName)) {
                return pool.getId();
            }
        }
        throw new RuntimeException("User pool not found: " + userPoolName);
    }

    private String getClientId(String userPoolId, Context context) {
        ListUserPoolClientsRequest listRequest = new ListUserPoolClientsRequest()
                .withUserPoolId(userPoolId)
                .withMaxResults(10);
        ListUserPoolClientsResult result = cognitoClient.listUserPoolClients(listRequest);

        if (!result.getUserPoolClients().isEmpty()) {
            return result.getUserPoolClients().get(0).getClientId();
        }
        throw new RuntimeException("Client not found for user pool: " + userPoolId);
    }

    private Map<String, Object> convertToTableResponse(Map<String, AttributeValue> item) {
        Map<String, Object> table = new HashMap<>();
        table.put("id", Integer.parseInt(item.get("id").getN()));
        table.put("number", Integer.parseInt(item.get("number").getN()));
        table.put("places", Integer.parseInt(item.get("places").getN()));
        table.put("isVip", item.get("isVip").getBOOL());
        if (item.containsKey("minOrder") && item.get("minOrder").getN() != null) {
            table.put("minOrder", Integer.parseInt(item.get("minOrder").getN()));
        }
        return table;
    }

    private Map<String, Object> convertToReservationResponse(Map<String, AttributeValue> item) {
        Map<String, Object> reservation = new HashMap<>();
        reservation.put("tableNumber", Integer.parseInt(item.get("tableNumber").getN()));
        reservation.put("clientName", item.get("clientName").getS());
        reservation.put("phoneNumber", item.get("phoneNumber").getS());
        reservation.put("date", item.get("date").getS());
        reservation.put("slotTimeStart", item.get("slotTimeStart").getS());
        reservation.put("slotTimeEnd", item.get("slotTimeEnd").getS());
        return reservation;
    }

    private boolean isValidEmail(String email) {
        if (email == null) return false;
        String emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+$";
        return Pattern.matches(emailRegex, email);
    }

    private boolean isValidPassword(String password) {
        if (password == null || password.length() < 12) return false;
        // Alphanumeric + any of "$%^*-_"
        String passwordRegex = "^[A-Za-z0-9$%^*\\-_]+$";
        return Pattern.matches(passwordRegex, password);
    }

    private APIGatewayProxyResponseEvent createResponse(int statusCode, Object body) {
        APIGatewayProxyResponseEvent response = new APIGatewayProxyResponseEvent();
        response.setStatusCode(statusCode);
        response.setHeaders(Map.of(
                "Content-Type", "application/json",
                "Access-Control-Allow-Origin", "*",
                "Access-Control-Allow-Headers", "Content-Type,Authorization",
                "Access-Control-Allow-Methods", "GET,POST,OPTIONS"
        ));
        response.setBody(gson.toJson(body));
        return response;
    }
}
