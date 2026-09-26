
const url = 'http://localhost:4000';

async function run() {
  try {
    // 1. Login to get token
    const resAuth = await fetch(`${url}/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ emailOrPhone: 'customer@servicescout.com', password: 'password123' })
    });
    const auth = await resAuth.json();
    const token = auth.token;

    // 2. Get categories
    const resCats = await fetch(`${url}/categories`);
    const cats = await resCats.json();
    const categoryId = cats[0].id;

    // 3. Create a repair request
    const resReq = await fetch(`${url}/repair-requests`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body: JSON.stringify({ categoryId, description: 'Test for booking repro', latitude: -6.2, longitude: 106.8 })
    });
    const req = await resReq.json();
    const repairRequestId = req.id;

    // 4. Get matches
    const resMatches = await fetch(`${url}/repair-requests/${repairRequestId}/matches`, {
      headers: { 'Authorization': `Bearer ${token}` }
    });
    const matches = await resMatches.json();
    const technicianId = matches[0].id;

    console.log(`Repro setup done. Request: ${repairRequestId}, Technician: ${technicianId}`);

    // 5. Reproduce the error with the exact body Android sends
    const bookingRes = await fetch(`${url}/bookings`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` },
      body: JSON.stringify({
        repairRequestId,
        technicianId,
        scheduledAt: "2026-09-27T10:00:00.000Z" // ISO String
      })
    });
    const result = await bookingRes.json();
    console.log(`HTTP ${bookingRes.status}`);
    console.log(result);
  } catch(e) {
    console.error('Script error:', e);
  }
}
run();
