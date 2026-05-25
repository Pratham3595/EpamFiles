import json
import os
import uuid
from datetime import datetime, timezone

import boto3

from commons.log_helper import get_logger
from commons.abstract_lambda import AbstractLambda

_LOG = get_logger(__name__)


class UuidGenerator(AbstractLambda):

    def validate_request(self, event) -> dict:
        pass

    def handle_request(self, event, context):
        bucket_name = os.environ.get('target_bucket')
        execution_time = datetime.now(timezone.utc)
        file_name = execution_time.strftime('%Y-%m-%dT%H:%M:%S.') + \
                    f'{execution_time.microsecond // 1000:03d}Z'

        ids = [str(uuid.uuid4()) for _ in range(10)]
        content = json.dumps({"ids": ids})

        s3 = boto3.client('s3')
        s3.put_object(
            Bucket=bucket_name,
            Key=file_name,
            Body=content,
            ContentType='application/json'
        )
        _LOG.info(f'Stored {len(ids)} UUIDs in s3://{bucket_name}/{file_name}')
        return 200


HANDLER = UuidGenerator()


def lambda_handler(event, context):
    return HANDLER.lambda_handler(event=event, context=context)
