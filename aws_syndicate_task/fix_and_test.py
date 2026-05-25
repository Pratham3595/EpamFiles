import boto3, requests
cog = boto3.client('cognito-idp')
apig = boto3.client('apigateway')

FLOWS = ['ALLOW_ADMIN_USER_PASSWORD_AUTH', 'ALLOW_CUSTOM_AUTH',
         'ALLOW_USER_SRP_AUTH', 'ALLOW_REFRESH_TOKEN_AUTH']

print('=== pools & clients ===')
for p in cog.list_user_pools(MaxResults=60)['UserPools']:
    print('Pool:', p['Name'], p['Id'])
    clients = cog.list_user_pool_clients(UserPoolId=p['Id'], MaxResults=60)['UserPoolClients']
    if not clients:
        r = cog.create_user_pool_client(
            UserPoolId=p['Id'],
            ClientName='simple-booking-userpool-client',
            GenerateSecret=False,
            ExplicitAuthFlows=FLOWS,
        )
        print('  Created client:', r['UserPoolClient']['ClientId'])
    else:
        for cl in clients:
            print('  Client:', cl['ClientName'], cl['ClientId'])
            try:
                cog.update_user_pool_client(
                    UserPoolId=p['Id'],
                    ClientId=cl['ClientId'],
                    ExplicitAuthFlows=FLOWS,
                )
                print('    -> flows set:', FLOWS)
            except Exception as e:
                print('    update err:', e)

print('\n=== test API ===')
for a in apig.get_rest_apis()['items']:
    if 'task12_api' not in a['name']:
        continue
    api_id = a['id']
    url = 'https://{}.execute-api.eu-west-1.amazonaws.com/api'.format(api_id)
    print('URL:', url)
    email = 'testredeploy2@example.com'
    pw = 'TestPass12345$x'
    r = requests.post(url + '/signup', json={
        'firstName': 'T', 'lastName': 'U', 'email': email, 'password': pw
    })
    print('signup:', r.status_code, r.text[:150])
    r = requests.post(url + '/signin', json={'email': email, 'password': pw})
    print('signin:', r.status_code, r.text[:180])



