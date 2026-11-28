// Slows down password guessing. Only *failed* attempts count, kept in memory (a restart forgets
// them, which is fine: the point is to make guessing slow, not to keep a record).
//
// Sign-in is limited per client IP: one source can't try more than IP_MAX_FAILURES passwords per
// window. There is deliberately no hard per-username block: anyone could then keep a parent locked
// out of their own account for ever just by trying wrong passwords on it. Spreading guesses over
// many addresses is left to Cloudflare's rate limiting in front of the app.
//
// The password-change form (current password check) is limited per account instead: it already
// needs a signed-in session, so the risk there is a stolen session guessing the real password.

export const IP_MAX_FAILURES = 10;
export const IP_WINDOW_MS = 15 * 60 * 1000;
export const PASSWORD_CHANGE_MAX_FAILURES = 5;
export const PASSWORD_CHANGE_WINDOW_MS = 15 * 60 * 1000;
const MAX_TRACKED_KEYS = 10000;

export function createFailureCounter(max, windowMs) {
  const failures = new Map(); // key -> timestamps (ms) of recent failures, oldest first

  function recent(key, now) {
    const list = (failures.get(key) || []).filter((t) => now - t < windowMs);
    if (list.length) failures.set(key, list);
    else failures.delete(key);
    return list;
  }

  return {
    /** Milliseconds until another attempt is allowed, or 0 if allowed now. */
    retryAfterMs(key, now = Date.now()) {
      const list = recent(key, now);
      return list.length >= max ? list[list.length - max] + windowMs - now : 0;
    },
    fail(key, now = Date.now()) {
      if (!failures.has(key) && failures.size >= MAX_TRACKED_KEYS) {
        // Bound memory under a flood of distinct keys: forget the oldest entry.
        failures.delete(failures.keys().next().value);
      }
      const list = recent(key, now);
      list.push(now);
      failures.set(key, list);
    },
    /** Takes back one failure recorded with fail() (the attempt turned out to be right). */
    undoOne(key) {
      const list = failures.get(key);
      if (!list) return;
      list.pop();
      if (!list.length) failures.delete(key);
    },
    sweep(now = Date.now()) {
      for (const key of [...failures.keys()]) recent(key, now);
    },
    size() {
      return failures.size;
    },
  };
}

// Addresses the Cloudflare Tunnel connector (cloudflared) reaches the app from: loopback, and the
// private Docker networks (Home Assistant's add-on network is 172.30.32.0/23, Docker Compose
// networks are in 172.16.0.0/12). Override with TRUSTED_PROXY_PREFIXES (comma-separated
// prefixes such as "172.30.32.,10.0.0.") if the connector runs elsewhere.
function isTrustedProxy(address) {
  const ip = String(address || '').replace(/^::ffff:/, '');
  const custom = (process.env.TRUSTED_PROXY_PREFIXES || '')
    .split(',')
    .map((p) => p.trim())
    .filter(Boolean);
  if (custom.length) return custom.some((p) => ip.startsWith(p));
  if (ip === '127.0.0.1' || ip === '::1') return true;
  const m = ip.match(/^172\.(\d{1,3})\./);
  return Boolean(m) && Number(m[1]) >= 16 && Number(m[1]) <= 31;
}

/**
 * The client's address. Behind the Cloudflare Tunnel every request arrives from the tunnel
 * connector, and the real address is in CF-Connecting-IP (set by Cloudflare, which overwrites any
 * value a client sends). That header is only believed when the request really comes from the
 * connector's network; a request from anywhere else (for example the LAN, through the published
 * port) is counted under its own socket address, so it can't dodge the limit with a fake header.
 */
export function clientIp(req) {
  const socketIp = req.socket?.remoteAddress || 'unknown';
  if (!isTrustedProxy(socketIp)) return socketIp;
  const cf = req.get?.('cf-connecting-ip');
  if (cf && /^[0-9a-fA-F:.]{2,45}$/.test(cf)) return cf;
  return socketIp;
}

export function createLoginThrottle({ ipMax = IP_MAX_FAILURES, ipWindowMs = IP_WINDOW_MS } = {}) {
  const byIp = createFailureCounter(ipMax, ipWindowMs);
  return {
    retryAfterMs: (ip, now = Date.now()) => byIp.retryAfterMs(ip, now),
    /** Called before checking the password, so parallel attempts can't all slip through. */
    recordAttempt: (ip, now = Date.now()) => byIp.fail(ip, now),
    /** The password was right: that attempt doesn't count as a failure after all. */
    recordSuccess: (ip) => byIp.undoOne(ip),
    sweep: (now = Date.now()) => byIp.sweep(now),
    trackedKeys: () => byIp.size(),
  };
}
