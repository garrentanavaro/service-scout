const url = 'http://localhost:4000';

async function run() {
  try {
    const resAuth = await fetch(`${url}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ emailOrPhone: 'customer@servicescout.com', password: 'password123' })
    });
    const auth = await resAuth.json();
    const token = auth.token;

    const resCats = await fetch(`${url}/categories`);
    const cats = await resCats.json();
    const categoryId = cats[0].id;

    const resReq = await fetch(`${url}/repair-requests`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body: JSON.stringify({ categoryId, description: 'Test for double booking repro', latitude: -6.2, longitude: 106.8 })
    });
    const req = await resReq.json();
    const repairRequestId = req.id;

    const resMatches = await fetch(`${url}/repair-requests/${repairRequestId}/matches`, {
      headers: { 'Authorization': `Bearer ${token}` }
    });
    const matches = await resMatches.json();
    const technicianId = matches[0].id;

    const body = JSON.stringify({
      repairRequestId,
      technicianId,
      scheduledAt: new Date(Date.now() + 86400000).toISOString() // Tomorrow
    });

    // First booking attempt
    const res1 = await fetch(`${url}/bookings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body
    });
    console.log(`First attempt HTTP: ${res1.status}`);

    // Second booking attempt (Should now be 400 instead of 500)
    const res2 = await fetch(`${url}/bookings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body
    });
    console.log(`Second attempt HTTP: ${res2.status}`);
    console.log(await res2.json());
    
  } catch(e) {
    console.error(e);
  }
}
run();
