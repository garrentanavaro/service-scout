const { PrismaClient } = require('@prisma/client');
const prisma = new PrismaClient();

async function runTests() {
  const url = 'http://localhost:4000';
  let customerToken = '';

  console.log('--- 1. Health Check ---');
  let res = await fetch(`${url}/health`);
  console.log(await res.text());

  console.log('\n--- 2. Login Customer ---');
  res = await fetch(`${url}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ emailOrPhone: 'customer@servicescout.com', password: 'password123' })
  });
  let data = await res.json();
  console.log(JSON.stringify(data));
  customerToken = data.token;

  console.log('\n--- 3. Login Technician ---');
  res = await fetch(`${url}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ emailOrPhone: 'technician@servicescout.com', password: 'password123' })
  });
  console.log(await res.text());

  console.log('\n--- 4. Login Admin ---');
  res = await fetch(`${url}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ emailOrPhone: 'admin@servicescout.com', password: 'password123' })
  });
  console.log(await res.text());

  console.log('\n--- 5. Invalid Credentials ---');
  res = await fetch(`${url}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ emailOrPhone: 'customer@servicescout.com', password: 'wrongpassword' })
  });
  console.log(await res.text());

  console.log('\n--- 6. Unauthorized /auth/me ---');
  res = await fetch(`${url}/auth/me`);
  console.log(await res.text());

  console.log('\n--- 7. Authenticated /auth/me ---');
  res = await fetch(`${url}/auth/me`, {
    headers: { 'Authorization': `Bearer ${customerToken}` }
  });
  console.log(await res.text());

  console.log('\n--- 8. Register New Email ---');
  res = await fetch(`${url}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'newtest1@test.com', phone: '08999000111', password: 'password123', name: 'New Test', role: 'CUSTOMER' })
  });
  console.log(await res.text());

  console.log('\n--- 9. Register Duplicate Email ---');
  res = await fetch(`${url}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'newtest1@test.com', phone: '08999000112', password: 'password123', name: 'Duplicate', role: 'CUSTOMER' })
  });
  console.log(await res.text());

  console.log('\n--- 10. Register ADMIN role ---');
  res = await fetch(`${url}/auth/register`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email: 'hacker@test.com', phone: '08999000113', password: 'password123', name: 'Hacker', role: 'ADMIN' })
  });
  console.log(await res.text());

  console.log('\n--- 11. DB Counts ---');
  const userCount = await prisma.user.count();
  const categoryCount = await prisma.serviceCategory.count();
  const techCount = await prisma.technician.count();
  const techServiceCount = await prisma.technicianService.count();
  console.log(`users: ${userCount}`);
  console.log(`categories: ${categoryCount}`);
  console.log(`technicians: ${techCount}`);
  console.log(`technician_services: ${techServiceCount}`);

  await prisma.$disconnect();
}

runTests().catch(console.error);
