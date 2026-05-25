import boto3

apig = boto3.client('apigateway')
lam = boto3.client('lambda')
ddb = boto3.client('dynamodb')
cog = boto3.client('cognito-idp')

print('=== API GATEWAY ===')
for a in apig.get_rest_apis()['items']:
    print('API:', a['name'], '| id:', a['id'])
    for r in sorted(apig.get_resources(restApiId=a['id'], limit=100)['items'],
                    key=lambda x: x.get('path', '')):
        for m, mv in r.get('resourceMethods', {}).items():
            auth = mv.get('authorizationType', 'NONE')
            print('  {:5s} {:25s} auth={}'.format(m, r['path'], auth))
    stages = apig.get_stages(restApiId=a['id'])['item']
    print('  stages:', [s['stageName'] for s in stages])

print('\n=== LAMBDA ===')
for f in lam.list_functions()['Functions']:
    print('Lambda:', f['FunctionName'])
    for al in lam.list_aliases(FunctionName=f['FunctionName'])['Aliases']:
        print('  alias:', al['Name'], 'version:', al['FunctionVersion'])

print('\n=== DYNAMODB ===')
for t in ddb.list_tables()['TableNames']:
    print('Table:', t)

print('\n=== COGNITO ===')
for p in cog.list_user_pools(MaxResults=60)['UserPools']:
    print('Pool:', p['Name'], '| id:', p['Id'])

