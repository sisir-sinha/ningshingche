// push-notify: turns a new user_notifications row into an FCM data message
// for every device token the recipient registered (065). Called by the
// user_notifications_push trigger (066) through pg_net with a shared
// secret; the app rebuilds the localized wording from the kind, exactly as
// the in-app toast does, and posts through its own notification manager.
//
// Deliberately dependency-free (plain fetch): edge cold starts stay fast
// and nothing heavy can fail the boot. Until the
// FCM_SERVICE_ACCOUNT_JSON + FCM_PROJECT_ID secrets exist this answers 200
// and sends nothing, so the trigger can ship before Firebase is configured
// on the owner's side.
//
// type ANNOUNCEMENT (076): an app_announcements row went live, so the same
// data message — kind "announcement", the row's own title/body — goes to
// every registered device token instead of one reader's. Tapping it opens
// the app on that announcement (LaunchRoute ROUTE_ANNOUNCEMENT).

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });

function base64UrlEncode(buf: Uint8Array): string {
  let s = "";
  for (const b of buf) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function derFromPem(pem: string): Uint8Array {
  const b64 = pem
    .replace(/-----BEGIN PRIVATE KEY-----/, "")
    .replace(/-----END PRIVATE KEY-----/, "")
    .replace(/\s+/g, "");
  const bin = atob(b64);
  const bytes = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
  return bytes;
}

async function fcmAccessToken(sa: {
  client_email: string;
  private_key: string;
}): Promise<string | null> {
  try {
    const now = Math.floor(Date.now() / 1000);
    const header = base64UrlEncode(
      new TextEncoder().encode(JSON.stringify({ alg: "RS256", typ: "JWT" })),
    );
    const claim = base64UrlEncode(
      new TextEncoder().encode(
        JSON.stringify({
          iss: sa.client_email,
          scope: "https://www.googleapis.com/auth/firebase.messaging",
          aud: "https://oauth2.googleapis.com/token",
          exp: now + 3600,
          iat: now,
        }),
      ),
    );
    const unsigned = `${header}.${claim}`;
    const key = await crypto.subtle.importKey(
      "pkcs8",
      derFromPem(sa.private_key) as BufferSource,
      { name: "RS256" },
      false,
      ["sign"],
    );
    const sig = await crypto.subtle.sign(
      "RS256",
      key,
      new TextEncoder().encode(unsigned),
    );
    const jwt = `${unsigned}.${base64UrlEncode(new Uint8Array(sig))}`;
    const res = await fetch("https://oauth2.googleapis.com/token", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion: jwt,
      }),
    });
    if (!res.ok) return null;
    const data = await res.json();
    return data.access_token ?? null;
  } catch {
    return null;
  }
}

type Rec = {
  id?: string;
  user_id?: string;
  kind?: string;
  title?: string;
  body?: string;
  related_id?: string;
  target_id?: string;
  subject_id?: string;
  reaction_kind?: string;
};

// Mirrors the app's routing (InboxModels liveTargetId/liveSubjectId and
// LaunchRoute): the columns first, related_id's segments as the fallback.
function routeFor(rec: Rec): { route: string; target: string; subject: string } {
  const related = rec.related_id ?? "";
  const target = (rec.target_id ?? "") || related.split(":")[0] || "";
  const subject = (rec.subject_id ?? "") ||
    (related.includes(":") ? related.split(":")[1] ?? "" : "");
  const kind = rec.kind ?? "";
  if (
    ["forum_answer", "forum_reply_mine", "forum_edited", "forum_reaction"]
      .includes(kind)
  ) {
    return { route: "forum_discussion", target, subject };
  }
  if (["article_comment", "article_comment_edited"].includes(kind)) {
    return { route: "comment", target, subject };
  }
  if (kind === "followed_article") return { route: "article", target, subject: "" };
  if (kind === "article_published" || kind === "article_updated") {
    return { route: "article", target: related, subject: "" };
  }
  if (kind === "announcement") return { route: "announcement", target, subject: "" };
  return { route: "inbox", target: "", subject: "" };
}

async function restTokens(userId: string): Promise<string[]> {
  const base = Deno.env.get("SUPABASE_URL")!;
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const res = await fetch(
    `${base}/rest/v1/device_tokens?select=token&user_id=eq.${userId}`,
    { headers: { apikey: key, Authorization: `Bearer ${key}` } },
  );
  if (!res.ok) return [];
  const rows = await res.json().catch(() => []);
  return (Array.isArray(rows) ? rows : []).map((r: { token: string }) => r.token);
}

async function restDeleteTokens(tokens: string[]): Promise<void> {
  if (!tokens.length) return;
  const base = Deno.env.get("SUPABASE_URL")!;
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const list = tokens.map((t) => `"${t}"`).join(",");
    await fetch(`${base}/rest/v1/device_tokens?token=in.(${list})`, {
      method: "DELETE",
      headers: { apikey: key, Authorization: `Bearer ${key}` },
    }).catch(() => {});
}

/** Every registered device token (the announcement broadcast, 076), paged. */
async function restAllTokens(): Promise<string[]> {
  const base = Deno.env.get("SUPABASE_URL")!;
  const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const out: string[] = [];
  for (let page = 0; page < 20; page++) {
    const res = await fetch(
      `${base}/rest/v1/device_tokens?select=token&limit=1000&offset=${page * 1000}`,
      { headers: { apikey: key, Authorization: `Bearer ${key}` } },
    ).catch(() => null);
    if (!res?.ok) break;
    const rows = await res.json().catch(() => []);
    if (!Array.isArray(rows) || !rows.length) break;
    for (const row of rows as { token: string }[]) {
      if (row?.token) out.push(row.token);
    }
    if (rows.length < 1000) break;
  }
  return out;
}

/** Sends one data payload to each token; dead registrations are pruned. */
async function sendToTokens(
  tokens: string[],
  projectId: string,
  access: string,
  data: Record<string, string>,
): Promise<{ sent: number; dead: number }> {
  let sent = 0;
  const dead: string[] = [];
  for (const token of tokens) {
    const message = {
      token,
      data,
      android: { priority: "HIGH" },
    };
    const res = await fetch(
      `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
      {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${access}`,
        },
        body: JSON.stringify({ message }),
      },
    );
    if (res.ok) {
      sent++;
      continue;
    }
    const errBody = await res.text().catch(() => "");
    if (/UNREGISTERED|registration-token-not-registered/.test(errBody)) {
      dead.push(token);
    }
  }
  await restDeleteTokens(dead);
  return { sent, dead: dead.length };
}

Deno.serve(async (req) => {
  try {
    const expected = Deno.env.get("PUSH_WEBHOOK_SECRET") ?? "";
    if (!expected || req.headers.get("x-webhook-secret") !== expected) {
      return json({ error: "unauthorized" }, 401);
    }

    const saRaw = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON") ?? "";
    const projectId = Deno.env.get("FCM_PROJECT_ID") ?? "";
    if (!saRaw || !projectId) return json({ skipped: "fcm_not_configured" });

    const payload = await req.json().catch(() => null);

    if (payload?.type === "ANNOUNCEMENT") {
      const ann: Rec | null = payload?.record ?? null;
      if (!ann?.id) return json({ skipped: "no_record" });
      const tokens = await restAllTokens();
      if (!tokens.length) return json({ sent: 0, broadcast: true });
      const sa = JSON.parse(saRaw);
      const access = await fcmAccessToken(sa);
      if (!access) return json({ error: "fcm_auth_failed" }, 502);
      const result = await sendToTokens(tokens, projectId, access, {
        kind: "announcement",
        route: "announcement",
        target: String(ann.id),
        subject: "",
        title: ann.title ?? "",
        body: ann.body ?? "",
        notifId: String(ann.id),
        reaction: "",
        announcement_kind: ann.kind ?? "",
      });
      return json({ sent: result.sent, dead: result.dead, broadcast: true });
    }

    const rec: Rec | null = payload?.record ?? null;
    if (!rec?.user_id || !rec?.id) return json({ skipped: "no_record" });

    const tokens = await restTokens(rec.user_id);
    if (!tokens.length) return json({ sent: 0 });

    const sa = JSON.parse(saRaw);
    const access = await fcmAccessToken(sa);
    if (!access) return json({ error: "fcm_auth_failed" }, 502);

    const { route, target, subject } = routeFor(rec);
    const result = await sendToTokens(tokens, projectId, access, {
      kind: rec.kind ?? "",
      route,
      target,
      subject,
      title: rec.title ?? "",
      body: rec.body ?? "",
      notifId: rec.id ?? "",
      reaction: rec.reaction_kind ?? "",
    });
    return json({ sent: result.sent, dead: result.dead });
  } catch (e) {
    return json({ error: String(e) }, 500);
  }
});
