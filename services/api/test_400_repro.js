const url = 'http://localhost:4000';

async function test(label, body) {
  const res = await fetch(`${url}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body)
  });
  const text = await res.text();
  console.log(`\n--- ${label} ---`);
  console.log(`Status: ${res.status}`);
  console.log(`Body:   ${text}`);
}

async function run() {
  // 1. Valid payload (should succeed)
  await test('1. Valid payload', {
    email: 'test2@test.com',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User',
    role: 'CUSTOMER'
  });

  // 2a. Missing role field
  await test('2a. Missing role', {
    email: 'xa@test.com',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User'
  });

  // 2b. Lowercase role
  await test('2b. Lowercase role "customer"', {
    email: 'xb@test.com',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User',
    role: 'customer'
  });

  // 2c. ADMIN role
  await test('2c. ADMIN role', {
    email: 'xc@test.com',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User',
    role: 'ADMIN'
  });

  // 2d. Email with trailing space (JSON string "x@test.com ")
  await test('2d. Email with trailing space', {
    email: 'xd@test.com ',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User',
    role: 'CUSTOMER'
  });

  // 2e. Phone as number (not string)
  await test('2e. Phone as number', {
    email: 'xe@test.com',
    phone: 8123456789,
    password: 'password123',
    name: 'Test User',
    role: 'CUSTOMER'
  });

  // 2f. Empty name
  await test('2f. Empty name', {
    email: 'xf@test.com',
    phone: '08123456789',
    password: 'password123',
    name: '',
    role: 'CUSTOMER'
  });

  // 2g. Password too short (< 6 chars)
  await test('2g. Password too short (5 chars)', {
    email: 'xg@test.com',
    phone: '08123456789',
    password: '12345',
    name: 'Test User',
    role: 'CUSTOMER'
  });

  // 2h. Phone too short (< 8 chars)
  await test('2h. Phone too short (7 chars)', {
    email: 'xh@test.com',
    phone: '0812345',
    password: 'password123',
    name: 'Test User',
    role: 'CUSTOMER'
  });

  // 2i. Name too short (< 2 chars)
  await test('2i. Name too short (1 char)', {
    email: 'xi@test.com',
    phone: '08123456789',
    password: 'password123',
    name: 'X',
    role: 'CUSTOMER'
  });

  // 2j. Invalid email format
  await test('2j. Invalid email format', {
    email: 'not-an-email',
    phone: '08123456789',
    password: 'password123',
    name: 'Test User',
    role: 'CUSTOMER'
  });
}

run().catch(console.error);
