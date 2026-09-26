const url = 'http://localhost:4000';

async function run() {
  // Login as customer first to get token
  let res = await fetch(`${url}/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ emailOrPhone: 'customer@servicescout.com', password: 'password123' })
  });
  const auth = await res.json();
  const token = auth.token;
  const customerId = auth.user.id;
  console.log('Customer logged in, userId:', customerId);

  const headers = { 'Content-Type': 'application/json', 'Authorization': `Bearer ${token}` };

  // 1. GET /categories (public)
  console.log('\n--- 1. GET /categories ---');
  res = await fetch(`${url}/categories`);
  const cats = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify(cats.map(c => ({ id: c.id, name: c.name, basePrice: c.basePrice }))));
  const categoryId = cats[0].id;
  const categoryName = cats[0].name;

  // 2. POST /repair-requests
  console.log('\n--- 2. POST /repair-requests ---');
  res = await fetch(`${url}/repair-requests`, {
    method: 'POST',
    headers,
    body: JSON.stringify({
      categoryId,
      description: 'My AC is leaking water and not cooling properly',
      latitude: -6.2200,
      longitude: 106.8080
    })
  });
  const req1 = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify({ id: req1.id, status: req1.status, category: req1.category?.name }));
  const requestId = req1.id;

  // 3. GET /repair-requests
  console.log('\n--- 3. GET /repair-requests ---');
  res = await fetch(`${url}/repair-requests`, { headers });
  const reqs = await res.json();
  console.log(`Status: ${res.status}, count: ${reqs.length}`);

  // 4. GET /repair-requests/:id
  console.log('\n--- 4. GET /repair-requests/:id ---');
  res = await fetch(`${url}/repair-requests/${requestId}`, { headers });
  const rq = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify({ id: rq.id, status: rq.status }));

  // 5. GET /repair-requests/:id/matches
  console.log('\n--- 5. GET /repair-requests/:id/matches ---');
  res = await fetch(`${url}/repair-requests/${requestId}/matches`, { headers });
  const matches = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify(matches.map(m => ({ name: m.name, rating: m.rating, distanceKm: m.distanceKm, basePrice: m.basePrice }))));
  const technicianId = matches[0]?.id;

  // 6. POST /bookings
  console.log('\n--- 6. POST /bookings ---');
  const scheduledAt = new Date(Date.now() + 2 * 24 * 60 * 60 * 1000).toISOString();
  res = await fetch(`${url}/bookings`, {
    method: 'POST',
    headers,
    body: JSON.stringify({ repairRequestId: requestId, technicianId, scheduledAt })
  });
  const booking = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify({ id: booking.id, status: booking.status, totalPrice: booking.totalPrice, paymentStatus: booking.paymentStatus }));
  const bookingId = booking.id;

  // 7. GET /bookings
  console.log('\n--- 7. GET /bookings ---');
  res = await fetch(`${url}/bookings`, { headers });
  const bookings = await res.json();
  console.log(`Status: ${res.status}, count: ${bookings.length}`);

  // 8. GET /bookings/:id
  console.log('\n--- 8. GET /bookings/:id ---');
  res = await fetch(`${url}/bookings/${bookingId}`, { headers });
  const bk = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify({ id: bk.id, totalPrice: bk.totalPrice, technicianName: bk.technician?.user?.name }));

  // 9. GET /technicians/:id
  console.log('\n--- 9. GET /technicians/:id ---');
  if (technicianId) {
    res = await fetch(`${url}/technicians/${technicianId}`);
    const tech = await res.json();
    console.log(`Status: ${res.status}`);
    console.log(JSON.stringify({ id: tech.id, name: tech.user?.name, rating: tech.rating, categories: tech.services?.map(s => s.category.name) }));

    // 10. GET /technicians/:id/reviews
    console.log('\n--- 10. GET /technicians/:id/reviews ---');
    res = await fetch(`${url}/technicians/${technicianId}/reviews`);
    const reviews = await res.json();
    console.log(`Status: ${res.status}`);
    console.log(JSON.stringify({ total: reviews.total, reviews: reviews.reviews?.map(r => ({ rating: r.rating, comment: r.comment?.slice(0, 40) })) }));
  }

  // 11. PATCH /repair-requests/:id/cancel (create another request to cancel)
  console.log('\n--- 11. PATCH /repair-requests/:id/cancel ---');
  res = await fetch(`${url}/repair-requests`, {
    method: 'POST',
    headers,
    body: JSON.stringify({ categoryId, description: 'Test cancel request flow please', latitude: -6.2200, longitude: 106.8080 })
  });
  const req2 = await res.json();
  res = await fetch(`${url}/repair-requests/${req2.id}/cancel`, { method: 'PATCH', headers });
  const cancelled = await res.json();
  console.log(`Status: ${res.status}`);
  console.log(JSON.stringify({ id: cancelled.id, status: cancelled.status }));

  console.log('\n✅ All endpoint tests completed.');
}

run().catch(console.error);
