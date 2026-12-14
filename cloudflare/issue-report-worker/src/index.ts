export interface Env {
  ENVIRONMENT: string;
  RATE_LIMITER: DurableObjectNamespace;
  APPS_SCRIPT_WEBAPP_URL: string;
  APPS_SCRIPT_API_KEY?: string;
}

type IssueReportType = 'bible' | 'hymn' | 'crash';

type IssueReport = {
  id: string;
  createdAt: string;
  type: IssueReportType;
  reference: string;
  text: string;
  comment: string;
};

type IncomingBody = {
  reports: IssueReport[];
};

const json = (data: unknown, init: ResponseInit = {}) => {
  const headers = new Headers(init.headers);
  headers.set('content-type', 'application/json; charset=utf-8');
  headers.set('cache-control', 'no-store');
  return new Response(JSON.stringify(data), { ...init, headers });
};

const withCors = (res: Response) => {
  const headers = new Headers(res.headers);
  headers.set('access-control-allow-origin', '*');
  headers.set('access-control-allow-methods', 'POST, OPTIONS');
  headers.set('access-control-allow-headers', 'content-type');
  // The status by name: spreading a Response copies nothing, and every refusal went out as 200.
  return new Response(res.body, { status: res.status, headers });
};

const badRequest = (message: string) => withCors(json({ ok: false, error: message }, { status: 400 }));

const getClientIp = (req: Request) => {
  return (
    req.headers.get('cf-connecting-ip') ||
    req.headers.get('x-forwarded-for')?.split(',')[0]?.trim() ||
    '0.0.0.0'
  );
};

const isNonEmptyString = (v: unknown) => typeof v === 'string' && v.trim().length > 0;

const validateReport = (r: any): r is IssueReport => {
  if (!r || typeof r !== 'object') return false;
  if (!isNonEmptyString(r.id)) return false;
  if (!isNonEmptyString(r.createdAt)) return false;
  if (r.type !== 'bible' && r.type !== 'hymn' && r.type !== 'crash') return false;
  if (!isNonEmptyString(r.reference)) return false;
  if (!isNonEmptyString(r.text)) return false;
  if (!isNonEmptyString(r.comment)) return false;
  return true;
};

// The text fixes and the newest version, for the "Ancien" app on Android 4.1 to
// 4.4: those phones share no cipher with github.io, but they do with Cloudflare.
// GET /site/<file>, these files only, read from the public site.
const SITE_URL = 'https://arotiana137-51.github.io/e-Baiboly/';
const SITE_FILE = /^\/site\/(patches\/(?:bible|hymns)\/(?:index|\d{8})\.json|download\/latest\.json)$/;

const siteFile = async (file: string): Promise<Response> => {
  const res = await fetch(SITE_URL + file, { cf: { cacheTtl: 300, cacheEverything: true } } as RequestInit);
  if (res.status === 404) return json({ ok: false, error: 'not_found' }, { status: 404 });
  if (!res.ok) return json({ ok: false, error: 'site_unavailable' }, { status: 502 });
  return new Response(res.body, {
    headers: { 'content-type': 'application/json; charset=utf-8', 'cache-control': 'public, max-age=300' },
  });
};

// GET /apk/v<version>/e-Baiboly-<version>-finday-taloha.apk: the app for old
// phones downloads its update here. Their browsers refuse GitHub's certificates
// and Android 4.1 to 4.4 share no cipher with it; the app trusts this server.
const RELEASES_URL = 'https://github.com/arotiana137-51/e-Baiboly/releases/download/';
const OLD_PHONES_APK = /^\/apk\/(v(\d+\.\d+\.\d+))\/(e-Baiboly-\2-finday-taloha\.apk)$/;

const oldPhonesApk = async (tag: string, name: string): Promise<Response> => {
  const res = await fetch(RELEASES_URL + tag + '/' + name, {
    cf: { cacheTtl: 86400, cacheEverything: true },
  } as RequestInit);
  if (res.status === 404) return json({ ok: false, error: 'not_found' }, { status: 404 });
  if (!res.ok) return json({ ok: false, error: 'site_unavailable' }, { status: 502 });
  const headers = new Headers({
    'content-type': 'application/vnd.android.package-archive',
    'cache-control': 'public, max-age=86400',
  });
  const length = res.headers.get('content-length');
  if (length) headers.set('content-length', length);
  return new Response(res.body, { headers });
};

export class RateLimiter {
  private state: DurableObjectState;

  constructor(state: DurableObjectState) {
    this.state = state;
  }

  async fetch(request: Request): Promise<Response> {
    const url = new URL(request.url);
    if (url.pathname !== '/check' || request.method !== 'POST') {
      return json({ ok: false, error: 'not_found' }, { status: 404 });
    }

    const now = Date.now();
    const windowMs = 10 * 60 * 1000; // 10 minutes
    const maxRequests = 20;

    const key = 'timestamps';
    const existing = (await this.state.storage.get<number[]>(key)) || [];
    const filtered = existing.filter((t) => now - t < windowMs);

    if (filtered.length >= maxRequests) {
      const retryAfterSec = Math.max(1, Math.ceil((windowMs - (now - filtered[0])) / 1000));
      return json(
        { ok: false, error: 'rate_limited', retryAfterSec },
        {
          status: 429,
          headers: {
            'retry-after': String(retryAfterSec),
          },
        }
      );
    }

    filtered.push(now);
    await this.state.storage.put(key, filtered);
    return json({ ok: true });
  }
}

export default {
  async fetch(request: Request, env: Env, ctx: ExecutionContext): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === 'OPTIONS') {
      return withCors(new Response(null, { status: 204 }));
    }

    const file = request.method === 'GET' ? SITE_FILE.exec(url.pathname)?.[1] : undefined;
    if (file) {
      return siteFile(file);
    }

    const apk = request.method === 'GET' ? OLD_PHONES_APK.exec(url.pathname) : null;
    if (apk) {
      return oldPhonesApk(apk[1], apk[3]);
    }

    if (url.pathname !== '/report') {
      return withCors(json({ ok: false, error: 'not_found' }, { status: 404 }));
    }

    if (request.method !== 'POST') {
      return withCors(json({ ok: false, error: 'method_not_allowed' }, { status: 405 }));
    }

    if (!isNonEmptyString(env.APPS_SCRIPT_WEBAPP_URL)) {
      return withCors(json({ ok: false, error: 'server_not_configured' }, { status: 500 }));
    }

    const clientIp = getClientIp(request);
    const limiterId = env.RATE_LIMITER.idFromName(clientIp);
    const limiter = env.RATE_LIMITER.get(limiterId);

    const limitRes = await limiter.fetch('https://limiter/check', { method: 'POST' });
    if (!limitRes.ok) {
      const body = await limitRes.text();
      return withCors(new Response(body, { status: limitRes.status, headers: limitRes.headers }));
    }

    let body: IncomingBody;
    try {
      body = (await request.json()) as IncomingBody;
    } catch {
      return badRequest('invalid_json');
    }

    const reports = (body as any)?.reports;
    if (!Array.isArray(reports)) {
      return badRequest('missing_reports');
    }

    if (reports.length === 0) {
      return badRequest('empty_reports');
    }

    if (reports.length > 200) {
      return badRequest('too_many_reports');
    }

    for (const r of reports) {
      if (!validateReport(r)) {
        return badRequest('invalid_report');
      }
      // Crash reports carry a JS stack + React component stack in `comment`,
      // which is legitimately larger than a user-typed correction. Give them a
      // higher ceiling; keep the tight cap for bible/hymn reports.
      const maxComment = r.type === 'crash' ? 8000 : 2000;
      if (r.comment.length > maxComment || r.text.length > 4000 || r.reference.length > 200) {
        return badRequest('report_too_large');
      }
    }

    const forwardUrl = (() => {
      try {
        const u = new URL(env.APPS_SCRIPT_WEBAPP_URL);
        if (env.APPS_SCRIPT_API_KEY && !u.searchParams.has('key')) {
          u.searchParams.set('key', env.APPS_SCRIPT_API_KEY);
        }
        return u.toString();
      } catch {
        // Fallback: if the URL is not parseable, just append key if present.
        if (env.APPS_SCRIPT_API_KEY) {
          const sep = env.APPS_SCRIPT_WEBAPP_URL.includes('?') ? '&' : '?';
          return `${env.APPS_SCRIPT_WEBAPP_URL}${sep}key=${encodeURIComponent(env.APPS_SCRIPT_API_KEY)}`;
        }
        return env.APPS_SCRIPT_WEBAPP_URL;
      }
    })();

    const forwardRes = await fetch(forwardUrl, {
      method: 'POST',
      headers: {
        'content-type': 'application/json',
      },
      body: JSON.stringify({
        ...(env.APPS_SCRIPT_API_KEY ? { apiKey: env.APPS_SCRIPT_API_KEY } : null),
        reports,
      }),
    });

    const contentType = forwardRes.headers.get('content-type') ?? '';
    const raw = await forwardRes.text();

    const looksLikeHtml =
      contentType.toLowerCase().includes('text/html') || /<\s*!doctype\s+html|<\s*html\b/i.test(raw);
    if (!forwardRes.ok || looksLikeHtml) {
      return withCors(
        json(
          {
            ok: false,
            error: 'forward_failed',
            status: forwardRes.status,
            bodySnippet: raw.slice(0, 300),
          },
          { status: 502 }
        )
      );
    }

    let parsed: any = null;
    try {
      parsed = raw ? JSON.parse(raw) : null;
    } catch {
      parsed = null;
    }

    const acknowledged =
      parsed &&
      (parsed.ok === true || parsed.success === true || parsed.status === 'ok' || parsed.result === 'ok');

    if (!acknowledged) {
      return withCors(json({ ok: false, error: 'no_ack', bodySnippet: raw.slice(0, 300) }, { status: 502 }));
    }

    return withCors(json({ ok: true }));
  },
};
