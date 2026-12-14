const satellites = [
  { route: "catalog", method: "GET", endpoint: "/catalog" },
  { route: "session", method: "POST", endpoint: "/session" },
] as const;

const packets = [
  { route: "success", code: 200, reason: "OK" },
  { route: "unauthorized", code: 401, reason: "Unauthorized" },
  { route: "limited", code: 429, reason: "Too Many Requests" },
] as const;

const distantRoutes = [
  "upper-left",
  "upper-right",
  "east",
  "west",
  "low-east",
  "low-west",
  "horizon",
] as const;

/** Decorative sample requests and responses moving through the hero's foreground and sky. */
export function TrafficOrbit() {
  return (
    <div className="traffic-orbit" aria-hidden="true">
      {distantRoutes.map((route) => (
        <span
          className="traffic-flight traffic-distant"
          key={route}
          data-route={route}
        >
          <span className="traffic-trail" />
        </span>
      ))}
      {satellites.map(({ route, method, endpoint }) => (
        <span
          className="traffic-flight traffic-endpoint"
          key={route}
          data-route={route}
        >
          <span className="traffic-satellite" />
          <span className="traffic-label">
            <b>{method}</b> {endpoint}
          </span>
        </span>
      ))}
      {packets.map(({ route, code, reason }) => (
        <span
          className="traffic-flight traffic-packet"
          key={route}
          data-route={route}
        >
          <span className="traffic-trail" />
          <span className="traffic-label">
            <b>{code}</b> {reason}
          </span>
        </span>
      ))}
    </div>
  );
}
