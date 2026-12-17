// Distance helpers. Must agree with the app: an observation is off-site when it is
// more than 100 m from the site (exactly 100 m is on-site).

export const OFF_SITE_THRESHOLD_M = 100;

const EARTH_RADIUS_M = 6_371_000;
const toRadians = (degrees) => (degrees * Math.PI) / 180;

/** Great-circle distance in metres between two { lat, lng } points. */
export function distanceM(a, b) {
  const dLat = toRadians(b.lat - a.lat);
  const dLng = toRadians(b.lng - a.lng);
  const h =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(toRadians(a.lat)) * Math.cos(toRadians(b.lat)) * Math.sin(dLng / 2) ** 2;
  return 2 * EARTH_RADIUS_M * Math.asin(Math.sqrt(h));
}

/** The point `metres` away from `origin` in direction `bearingDeg` (0 = north). */
export function offset(origin, metres, bearingDeg) {
  const bearing = toRadians(bearingDeg);
  const dLat = (metres * Math.cos(bearing)) / EARTH_RADIUS_M;
  const dLng = (metres * Math.sin(bearing)) / (EARTH_RADIUS_M * Math.cos(toRadians(origin.lat)));
  return {
    lat: round(origin.lat + (dLat * 180) / Math.PI, 6),
    lng: round(origin.lng + (dLng * 180) / Math.PI, 6),
  };
}

export function round(value, digits) {
  const factor = 10 ** digits;
  return Math.round(value * factor) / factor;
}
