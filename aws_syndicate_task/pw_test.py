import boto3, requests, random, string

api_id = 'gv7jmcaryk'
url = f'https://{api_id}.execute-api.eu-west-1.amazonaws.com/api'

# Test multiple passwords from task spec allowed chars: $%^*-_
test_passwords = [
    'Test12345678$',
    'Test12345678%',
    'Test12345678^',
    'Test12345678*',
    'Test12345678-',
    'Test12345678_',
    'Abcdefgh1234$%',
    'Password1234567$',
]

for i, pw in enumerate(test_passwords):
    suffix = ''.join(random.choices(string.ascii_lowercase, k=6))
    email = f'vtest{i}{suffix}@example.com'
    r = requests.post(url + '/signup', json={
        'firstName': 'V', 'lastName': 'T', 'email': email, 'password': pw
    })
    signup_ok = r.status_code == 200
    print(f'pw={pw!r:25s} signup={r.status_code}', end=' ')
    if not signup_ok:
        print(r.text[:100])
        continue
    r = requests.post(url + '/signin', json={'email': email, 'password': pw})
    token_key = 'idToken' if r.status_code == 200 and 'idToken' in r.text else None
    print(f'signin={r.status_code} token={token_key}')
    if r.status_code != 200:
        print('  ', r.text[:200])

