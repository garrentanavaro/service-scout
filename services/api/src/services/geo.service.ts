/**
 * Address search and reverse geocoding for the map picker (C2), through OpenStreetMap's Nominatim.
 * Going through the server keeps Nominatim's usage policy in one place: one request per second at
 * most, an identifying User-Agent, and a cache so the same lookups aren't repeated.
 * https://operations.osmfoundation.org/policies/nominatim/
 */
const BASE = process.env.NOMINATIM_URL || 'https://nominatim.openstreetmap.org';
const USER_AGENT = process.env.NOMINATIM_USER_AGENT || 'ServiceScout/1.0 (university project; Android repair-booking app)';
const MIN_GAP_MS = 1100;
const CACHE_MAX = 500;

const cache = new Map<string, unknown>();
let queue: Promise<unknown> = Promise.resolve();
let last = 0;

/** Runs Nominatim calls one at a time, at least MIN_GAP_MS apart, with a small cache. */
async function nominatim(path: string): Promise<any> {
  if (cache.has(path)) return cache.get(path);
  const run = queue.then(async () => {
    const wait = last + MIN_GAP_MS - Date.now();
    if (wait > 0) await new Promise(r => setTimeout(r, wait));
    last = Date.now();
    const res = await fetch(BASE + path, { headers: { 'User-Agent': USER_AGENT, 'Accept-Language': 'id,en' } });
    if (!res.ok) throw { code: 'GEO_UNAVAILABLE', message: 'Address search is busy. Try again in a moment.' };
    return res.json();
  });
  queue = run.catch(() => undefined);
  const data = await run.catch(e => { throw e?.code ? e : { code: 'GEO_UNAVAILABLE', message: 'Address search is unavailable right now' }; });
  if (cache.size >= CACHE_MAX) cache.delete(cache.keys().next().value as string);
  cache.set(path, data);
  return data;
}

export interface Place { name: string; area: string; latitude: number; longitude: number }

/**
 * "Jl. Senopati No. 42" + "Kebayoran Baru, Jakarta Selatan · 12190" from a Nominatim result.
 * Under the pin the street reads best; in search results the place's own name does ("Senopati Suites").
 */
function toPlace(r: any, preferStreet = false): Place {
  const a = r.address ?? {};
  const street = [a.road ?? a.pedestrian ?? a.footway, a.house_number].filter(Boolean).join(' ');
  const name = (preferStreet ? street || r.name : r.name || street) || a.neighbourhood || a.suburb || String(r.display_name ?? '').split(',')[0];
  const areaParts = [a.suburb ?? a.village ?? a.neighbourhood, a.city_district, a.city ?? a.town ?? a.county ?? a.state].filter((p, i, all) => p && all.indexOf(p) === i && p !== name);
  const area = areaParts.join(', ') + (a.postcode ? ` · ${a.postcode}` : '');
  return { name, area, latitude: Number(r.lat), longitude: Number(r.lon) };
}

// Rounded so nearby lookups share a cache entry (~10 m)
const round = (n: number) => n.toFixed(4);

export class GeoService {
  /** Places matching [q] in Indonesia, nearest first when the map's center is given. */
  static async search(q: string, lat?: number, lng?: number): Promise<Place[]> {
    const near = lat != null && lng != null ? `&viewbox=${round(lng - 0.3)},${round(lat + 0.3)},${round(lng + 0.3)},${round(lat - 0.3)}` : '';
    const data = await nominatim(`/search?format=jsonv2&addressdetails=1&limit=8&countrycodes=id${near}&q=${encodeURIComponent(q.trim())}`);
    return (Array.isArray(data) ? data : []).map(r => toPlace(r));
  }

  /** The address under the pin. */
  static async reverse(lat: number, lng: number): Promise<Place> {
    const data = await nominatim(`/reverse?format=jsonv2&addressdetails=1&zoom=18&lat=${round(lat)}&lon=${round(lng)}`);
    if (!data || data.error) return { name: '', area: '', latitude: lat, longitude: lng };
    return { ...toPlace(data, true), latitude: lat, longitude: lng };
  }
}
