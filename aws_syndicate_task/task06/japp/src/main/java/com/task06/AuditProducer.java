package com.task06;

import com.amazonaws.services.dynamodbv2.AmazonDynamoDB;
import com.amazonaws.services.dynamodbv2.AmazonDynamoDBClientBuilder;
import com.amazonaws.services.dynamodbv2.model.AttributeValue;
import com.amazonaws.services.dynamodbv2.model.PutItemRequest;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.DynamodbEvent;
import com.amazonaws.services.lambda.runtime.events.models.dynamodb.StreamRecord;
import com.syndicate.deployment.annotations.environment.EnvironmentVariable;
import com.syndicate.deployment.annotations.environment.EnvironmentVariables;
import com.syndicate.deployment.annotations.events.DynamoDbTriggerEventSource;
import com.syndicate.deployment.annotations.lambda.LambdaHandler;
import com.syndicate.deployment.model.RetentionSetting;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@LambdaHandler(
        lambdaName = "audit_producer",
        roleName = "audit_producer-role",
        isPublishVersion = true,
        aliasName = "${lambdas_alias_name}",
        logsExpiration = RetentionSetting.SYNDICATE_ALIASES_SPECIFIED
)
@DynamoDbTriggerEventSource(
        targetTable = "Configuration",
        batchSize = 1
)
@EnvironmentVariables(value = {
        @EnvironmentVariable(key = "table_name", value = "${target_table}"),
        @EnvironmentVariable(key = "region", value = "${region}")
})
public class AuditProducer implements RequestHandler<DynamodbEvent, Void> {

    public Void handleRequest(DynamodbEvent event, Context context) {
        String auditTable = System.getenv("table_name");
        String region = System.getenv("region");

        AmazonDynamoDB dynamoDb;
        if (region != null && !region.isEmpty()) {
            dynamoDb = AmazonDynamoDBClientBuilder.standard().withRegion(region).build();
        } else {
            dynamoDb = AmazonDynamoDBClientBuilder.defaultClient();
        }

        for (DynamodbEvent.DynamodbStreamRecord record : event.getRecords()) {
            String eventName = record.getEventName();
            StreamRecord streamRecord = record.getDynamodb();

            if ("INSERT".equals(eventName)) {
                handleInsert(dynamoDb, auditTable, streamRecord);
            } else if ("MODIFY".equals(eventName)) {
                handleModify(dynamoDb, auditTable, streamRecord);
            }
        }
        return null;
    }

    private void handleInsert(AmazonDynamoDB dynamoDb, String auditTable, StreamRecord streamRecord) {
        Map<String, com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue> newImage = streamRecord.getNewImage();
        String itemKey = newImage.get("key").getS();
        int itemValue = Integer.parseInt(newImage.get("value").getN());

        Map<String, AttributeValue> newValueMap = new HashMap<>();
        newValueMap.put("key", new AttributeValue().withS(itemKey));
        newValueMap.put("value", new AttributeValue().withN(String.valueOf(itemValue)));

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("id", new AttributeValue().withS(UUID.randomUUID().toString()));
        item.put("itemKey", new AttributeValue().withS(itemKey));
        item.put("modificationTime", new AttributeValue().withS(
                Instant.now().truncatedTo(ChronoUnit.MILLIS).toString()));
        item.put("newValue", new AttributeValue().withM(newValueMap));

        dynamoDb.putItem(new PutItemRequest().withTableName(auditTable).withItem(item));
    }

    private void handleModify(AmazonDynamoDB dynamoDb, String auditTable, StreamRecord streamRecord) {
        Map<String, com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue> newImage = streamRecord.getNewImage();
        Map<String, com.amazonaws.services.lambda.runtime.events.models.dynamodb.AttributeValue> oldImage = streamRecord.getOldImage();

        String itemKey = newImage.get("key").getS();
        int oldValue = Integer.parseInt(oldImage.get("value").getN());
        int newValue = Integer.parseInt(newImage.get("value").getN());

        Map<String, AttributeValue> item = new HashMap<>();
        item.put("id", new AttributeValue().withS(UUID.randomUUID().toString()));
        item.put("itemKey", new AttributeValue().withS(itemKey));
        item.put("modificationTime", new AttributeValue().withS(
                Instant.now().truncatedTo(ChronoUnit.MILLIS).toString()));
        item.put("updatedAttribute", new AttributeValue().withS("value"));
        item.put("oldValue", new AttributeValue().withN(String.valueOf(oldValue)));
        item.put("newValue", new AttributeValue().withN(String.valueOf(newValue)));

        dynamoDb.putItem(new PutItemRequest().withTableName(auditTable).withItem(item));
    }
}
