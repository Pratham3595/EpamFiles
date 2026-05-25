package com.task05;

import com.amazonaws.services.dynamodbv2.AmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.document.DynamoDB;
import com.amazonaws.services.dynamodbv2.document.Item;
import com.amazonaws.services.dynamodbv2.document.Table;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.RetentionSetting;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@LambdaHandler(
        lambdaName = "api_handler",
        roleName = "api_handler-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "table_name", value = "${target_table}"),
        @EnvironmentVariable(key = "region", value = "${region}")}
)
public class ApiHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    private final String tableName = System.getenv("table_name");
    private final AmazonDynamoDB client = AmazonDynamoDBClientBuilder.defaultClient();
    private final DynamoDB dynamoDB = new DynamoDB(client);

    @Override
    public Map<String, Object> handleRequest(Map<String, Object> request, Context context) {
        try {
            // --- Parse proxy integration input ---
            String bodyString = (String) request.get("body");
            Map<String, Object> body = objectMapper.readValue(bodyString, Map.class);

            int principalId = ((Number) body.get("principalId")).intValue();
            Map<String, String> content = (Map<String, String>) body.get("content");

            // --- Build event item ---
            String id = UUID.randomUUID().toString();
            String createdAt = Instant.now().toString();

            Map<String, Object> event = new LinkedHashMap<>();
            event.put("id", id);
            event.put("principalId", principalId);
            event.put("createdAt", createdAt);
            event.put("body", content);

            // --- Save to DynamoDB ---
            Table table = dynamoDB.getTable(tableName);
            Item item = new Item()
                    .withPrimaryKey("id", id)
                    .withInt("principalId", principalId)
                    .withString("createdAt", createdAt)
                    .withMap("body", content);
            table.putItem(item);

            // --- Return proxy integration response ---
            Map<String, Object> resultBody = new LinkedHashMap<>();
            resultBody.put("statusCode", 201);
            resultBody.put("event", event);

            Map<String, Object> response = new HashMap<>();
            response.put("statusCode", 201);
            response.put("headers", Map.of("Content-Type", "application/json"));
            response.put("body", objectMapper.writeValueAsString(resultBody));

            return response;

        } catch (Exception e) {
            context.getLogger().log("Error: " + e.getMessage());
            Map<String, Object> errorResponse = new HashMap<>();
            errorResponse.put("statusCode", 500);
            errorResponse.put("body", "{\"error\": \"" + e.getMessage() + "\"}");
            return errorResponse;
        }
    }
}
