import { createClient } from "npm:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const SECRET = Deno.env.get("PICKLE_PUSH_SECRET") ?? "";
const GOOGLE_CLIENT_ID = Deno.env.get("GOOGLE_CLIENT_ID") ?? "";
const GOOGLE_CLIENT_SECRET = Deno.env.get("GOOGLE_CLIENT_SECRET") ?? "";
const GEMINI_API_KEY = Deno.env.get("GEMINI_API_KEY") ?? "";
const GEMINI_MODEL = Deno.env.get("GEMINI_MODEL") ?? "gemini-3.5-flash-lite";
const BOT_USERNAME = Deno.env.get("GMAIL_BOT_USERNAME") ?? "mailbot";
const FUNCTION_URL = `${SUPABASE_URL}/functions/v1/gmail-bot`;

const supabase = createClient(SUPABASE_URL, SERVICE_KEY, {
  auth: { persistSession: false },
});

type GmailAccount = {
  id: string;
  user_id: string;
  gmail_email: string;
  refresh_token: string;
  last_checked_at: string;
};

// ---------------------------------------------------------------------------
// Small helpers
// ---------------------------------------------------------------------------

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

// Supabase's gateway serves Edge Function/storage HTML as text/plain, so the
// static result page is served by githack and receives state in the fragment.
const RESULT_PAGE = "https://raw.githack.com/rakeshPatel-Dev/pickle/main/docs/gmail.html";

function resultPage(params: Record<string, string>): Response {
  const hash = new URLSearchParams(params).toString();
  return new Response(null, { status: 302, headers: { Location: `${RESULT_PAGE}#${hash}` } });
}

function base64UrlBytes(input: Uint8Array): string {
  let binary = "";
  for (const byte of input) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

async function signState(data: string): Promise<string> {
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(SECRET),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(data));
  return base64UrlBytes(new Uint8Array(sig));
}

async function verifyState(state: string): Promise<string | null> {
  const parts = state.split(".");
  if (parts.length !== 3) return null;
  const [user, expRaw, sig] = parts;
  const exp = Number(expRaw);
  if (!user || !Number.isFinite(exp) || exp * 1000 < Date.now()) return null;
  const expected = await signState(`${user}.${expRaw}`);
  return sig === expected ? user : null;
}

async function authUser(req: Request): Promise<string | null> {
  const token = (req.headers.get("authorization") ?? "").replace(/^Bearer\s+/i, "").trim();
  if (!token) return null;
  const { data, error } = await supabase.auth.getUser(token);
  if (error || !data?.user) return null;
  return data.user.id;
}

function googleAuthUrl(user: string, exp: string, sig: string): string {
  const authUrl = new URL("https://accounts.google.com/o/oauth2/v2/auth");
  authUrl.searchParams.set("client_id", GOOGLE_CLIENT_ID);
  authUrl.searchParams.set("redirect_uri", `${FUNCTION_URL}/callback`);
  authUrl.searchParams.set("response_type", "code");
  authUrl.searchParams.set("scope", "https://www.googleapis.com/auth/gmail.readonly https://www.googleapis.com/auth/userinfo.email");
  authUrl.searchParams.set("access_type", "offline");
  authUrl.searchParams.set("prompt", "consent");
  authUrl.searchParams.set("state", `${user}.${exp}.${sig}`);
  return authUrl.toString();
}

function decodeBase64Url(data: string): string {
  const clean = data.replace(/-/g, "+").replace(/_/g, "/");
  const binary = atob(clean);
  const bytes = Uint8Array.from(binary, (c) => c.charCodeAt(0));
  return new TextDecoder().decode(bytes);
}

function stripHtml(input: string): string {
  return input
    .replace(/<(script|style)[^>]*>[\s\S]*?<\/\1>/gi, " ")
    .replace(/<[^>]+>/g, " ")
    .replace(/&nbsp;/gi, " ")
    .replace(/&amp;/gi, "&")
    .replace(/&lt;/gi, "<")
    .replace(/&gt;/gi, ">")
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'")
    .replace(/\s+/g, " ")
    .trim();
}

function header(headers: Array<{ name?: string; value?: string }> | undefined, name: string): string {
  return (headers ?? []).find((h) => (h.name ?? "").toLowerCase() === name.toLowerCase())?.value ?? "";
}

function messageText(payload: Record<string, unknown> | undefined): string {
  let plain = "";
  let markup = "";
  const walk = (part: Record<string, unknown> | undefined) => {
    if (!part) return;
    const mime = String(part.mimeType ?? "");
    const data = (part.body as { data?: string } | undefined)?.data;
    if (data) {
      try {
        if (mime === "text/plain") plain += decodeBase64Url(data) + "\n";
        else if (mime === "text/html") markup += stripHtml(decodeBase64Url(data)) + "\n";
      } catch (_) {
        // ignore malformed part
      }
    }
    const parts = part.parts as Array<Record<string, unknown>> | undefined;
    for (const child of parts ?? []) walk(child);
  };
  walk(payload);
  return (plain || markup).replace(/\s+\n/g, "\n").trim();
}

// ---------------------------------------------------------------------------
// Google OAuth: connect + callback
// ---------------------------------------------------------------------------

async function handleConnect(url: URL): Promise<Response> {
  if (!SECRET || !GOOGLE_CLIENT_ID || !GOOGLE_CLIENT_SECRET) {
    return resultPage({ status: "error", title: "Not configured", message: "Gmail bot secrets are missing on the server." });
  }
  const user = url.searchParams.get("user") ?? "";
  const exp = url.searchParams.get("exp") ?? "";
  const sig = url.searchParams.get("sig") ?? "";
  const verified = await verifyState(`${user}.${exp}.${sig}`);
  if (!verified) {
    return resultPage({ status: "error", title: "Invalid link", message: "This Gmail connect link is invalid or expired." });
  }

  const { data: profile } = await supabase
    .from("profiles")
    .select("id")
    .eq("id", verified)
    .maybeSingle();
  if (!profile) {
    return resultPage({ status: "error", title: "Unknown account", message: "The Pickle account for this link does not exist." });
  }

  return new Response(null, { status: 302, headers: { Location: googleAuthUrl(user, exp, sig) } });
}

async function handleConnectUrl(req: Request): Promise<Response> {
  const userId = await authUser(req);
  if (!userId) return json({ ok: false, error: "Unauthorized" }, 401);
  if (!SECRET || !GOOGLE_CLIENT_ID || !GOOGLE_CLIENT_SECRET) {
    return json({ ok: false, error: "Gmail bot is not configured" }, 500);
  }
  const { data: profile } = await supabase
    .from("profiles")
    .select("id")
    .eq("id", userId)
    .maybeSingle();
  if (!profile) return json({ ok: false, error: "Profile not found" }, 404);

  const exp = String(Math.floor(Date.now() / 1000) + 30 * 60);
  const sig = await signState(`${userId}.${exp}`);
  return json({ url: googleAuthUrl(userId, exp, sig) });
}

async function handleAccounts(req: Request): Promise<Response> {
  const userId = await authUser(req);
  if (!userId) return json({ ok: false, error: "Unauthorized" }, 401);
  const { data, error } = await supabase.rpc("gmail_bot_user_accounts", { p_user: userId });
  if (error) return json({ ok: false, error: error.message }, 500);
  return json({ accounts: data ?? [] });
}

async function handleDisconnect(req: Request): Promise<Response> {
  const userId = await authUser(req);
  if (!userId) return json({ ok: false, error: "Unauthorized" }, 401);

  let body: { id?: unknown };
  try {
    body = await req.json();
  } catch (_) {
    return json({ ok: false, error: "Invalid request" }, 400);
  }
  const id = typeof body?.id === "string" ? body.id.trim() : "";
  if (!id) return json({ ok: false, error: "Missing account id" }, 400);

  const { data: token, error: tokenError } = await supabase.rpc("gmail_bot_account_token", {
    p_user: userId,
    p_account: id,
  });
  if (tokenError) return json({ ok: false, error: tokenError.message }, 500);
  if (!token) return json({ ok: false, error: "Account not found" }, 404);

  try {
    const revoke = await fetch("https://oauth2.googleapis.com/revoke", {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({ token: String(token) }),
    });
    if (!revoke.ok) console.warn("Google revoke failed", revoke.status, (await revoke.text()).slice(0, 200));
  } catch (error) {
    console.warn("Google revoke request failed", error);
  }

  const { data: deleted, error: deleteError } = await supabase.rpc("gmail_bot_delete_account", {
    p_user: userId,
    p_account: id,
  });
  if (deleteError) return json({ ok: false, error: deleteError.message }, 500);
  if (!deleted) return json({ ok: false, error: "Account not found" }, 404);
  return json({ ok: true });
}

async function handleCallback(url: URL): Promise<Response> {
  if (!SECRET || !GOOGLE_CLIENT_ID || !GOOGLE_CLIENT_SECRET) {
    return resultPage({ status: "error", title: "Not configured", message: "Gmail bot secrets are missing on the server." });
  }
  const googleError = url.searchParams.get("error");
  if (googleError) {
    return resultPage({ status: "error", title: "Connection cancelled", message: `Google returned: ${googleError}` });
  }
  const code = url.searchParams.get("code") ?? "";
  const state = url.searchParams.get("state") ?? "";
  const user = await verifyState(state);
  if (!code || !user) {
    return resultPage({ status: "error", title: "Invalid request", message: "Missing code or invalid state. Open the connect link again." });
  }

  const tokenRes = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      code,
      client_id: GOOGLE_CLIENT_ID,
      client_secret: GOOGLE_CLIENT_SECRET,
      redirect_uri: `${FUNCTION_URL}/callback`,
      grant_type: "authorization_code",
    }),
  });
  const tokenData = await tokenRes.json();
  if (!tokenRes.ok) {
    console.error("Google token exchange failed", tokenData);
    return resultPage({ status: "error", title: "Could not connect", message: "Google rejected the authorization. Try the connect link again." });
  }
  if (!tokenData.refresh_token) {
    return resultPage({
      status: "error",
      title: "Reconnect needed",
      message: "Google did not return a refresh token. Remove Pickle from your Google account permissions and open the connect link again.",
    });
  }

  const infoRes = await fetch("https://www.googleapis.com/oauth2/v2/userinfo", {
    headers: { Authorization: `Bearer ${tokenData.access_token}` },
  });
  const info = await infoRes.json();
  if (!infoRes.ok || !info?.email) {
    console.error("Google userinfo failed", info);
    return resultPage({ status: "error", title: "Could not read Gmail address", message: "Try the connect link again." });
  }

  const { error } = await supabase.rpc("gmail_bot_upsert_account", {
    p_user: user,
    p_email: String(info.email).toLowerCase(),
    p_refresh_token: tokenData.refresh_token,
  });
  if (error) {
    console.error("Could not save Gmail account", error);
    return resultPage({ status: "error", title: "Could not save account", message: "Please try the connect link again." });
  }
  return resultPage({ status: "connected", email: String(info.email).toLowerCase() });
}

// ---------------------------------------------------------------------------
// Gmail polling + Gemini summary + bot DM
// ---------------------------------------------------------------------------

const IGNORED_LABELS = new Set(["CATEGORY_PROMOTIONS", "CATEGORY_SOCIAL", "CATEGORY_FORUMS", "SPAM", "TRASH"]);

function gmailDate(ms: number): string {
  const d = new Date(ms);
  const y = d.getUTCFullYear();
  const m = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  return `${y}/${m}/${day}`;
}

async function gmailGet(accessToken: string, path: string): Promise<Record<string, unknown>> {
  const res = await fetch(`https://gmail.googleapis.com/gmail/v1/users/me/${path}`, {
    headers: { Authorization: `Bearer ${accessToken}` },
  });
  if (!res.ok) throw new Error(`Gmail ${res.status}: ${(await res.text()).slice(0, 200)}`);
  return await res.json();
}

async function accessTokenFor(refreshToken: string): Promise<string> {
  const res = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      client_id: GOOGLE_CLIENT_ID,
      client_secret: GOOGLE_CLIENT_SECRET,
      refresh_token: refreshToken,
      grant_type: "refresh_token",
    }),
  });
  const data = await res.json();
  if (!res.ok || !data.access_token) throw new Error(data.error ?? `token ${res.status}`);
  return data.access_token;
}

type Verdict = { important: boolean; summary: string };

async function summarize(from: string, subject: string, body: string): Promise<Verdict> {
  const prompt = [
    "You triage a personal Gmail inbox for a busy user with many email accounts.",
    "Decide if this email is important and real (a person, bank, school, work, bill, appointment, order, government, urgent notice) versus marketing, newsletters, promotions, automated alerts, social updates or spam.",
    'Reply with JSON only: {"important": boolean, "summary": string}.',
    "Summary: 1-2 short plain-English sentences (max 220 chars) saying who it is from and what they want or need. Empty string if unimportant.",
    "",
    `From: ${from}`,
    `Subject: ${subject}`,
    "Email body:",
    body.slice(0, 4000),
  ].join("\n");

  const res = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent?key=${GEMINI_API_KEY}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        contents: [{ role: "user", parts: [{ text: prompt }] }],
        generationConfig: { temperature: 0.1, maxOutputTokens: 400, responseMimeType: "application/json" },
      }),
    },
  );
  if (!res.ok) throw new Error(`Gemini ${res.status}: ${(await res.text()).slice(0, 200)}`);
  const data = await res.json();
  const text = (data?.candidates?.[0]?.content?.parts ?? [])
    .map((p: { text?: string }) => p.text ?? "")
    .join("")
    .trim();
  const cleaned = text.replace(/^```(?:json)?/i, "").replace(/```$/, "").trim();
  let parsed: { important?: unknown; summary?: unknown };
  try {
    parsed = JSON.parse(cleaned);
  } catch (_) {
    throw new Error("Gemini returned invalid JSON");
  }
  const important = parsed.important === true;
  const summary = typeof parsed.summary === "string" ? parsed.summary.trim().slice(0, 500) : "";
  return { important, summary };
}

async function sendBotMessage(userId: string, botId: string, body: string): Promise<void> {
  const key = [userId, botId].sort().join("_");
  let { data: convo } = await supabase
    .from("conversations")
    .select("id")
    .eq("direct_key", key)
    .maybeSingle();
  if (!convo) {
    const { data: created, error } = await supabase
      .from("conversations")
      .insert({ type: "direct", direct_key: key, created_by: botId })
      .select("id")
      .single();
    if (error) {
      const { data: retry } = await supabase
        .from("conversations")
        .select("id")
        .eq("direct_key", key)
        .maybeSingle();
      if (!retry) throw new Error(`Could not create bot chat: ${error.message}`);
      convo = retry;
    } else {
      convo = created;
    }
  }
  await supabase.from("conversation_members").upsert(
    [
      { conversation_id: convo.id, user_id: botId },
      { conversation_id: convo.id, user_id: userId },
    ],
    { onConflict: "conversation_id,user_id", ignoreDuplicates: true },
  );
  const { error } = await supabase.from("messages").insert({
    conversation_id: convo.id,
    sender_id: botId,
    body: body.slice(0, 4000),
  });
  if (error) throw new Error(`Could not send bot message: ${error.message}`);
}

async function processAccount(account: GmailAccount, botId: string): Promise<number> {
  const checkedAt = new Date().toISOString();
  const lastCheckedMs = new Date(account.last_checked_at).getTime() || Date.now();

  try {
    const accessToken = await accessTokenFor(account.refresh_token);
    const sinceDate = gmailDate(lastCheckedMs - 24 * 60 * 60 * 1000);
    const query = encodeURIComponent(`in:inbox after:${sinceDate}`);

    const ids: string[] = [];
    let pageToken = "";
    for (let page = 0; page < 3; page++) {
      const list = await gmailGet(
        accessToken,
        `messages?q=${query}&maxResults=100${pageToken ? `&pageToken=${encodeURIComponent(pageToken)}` : ""}`,
      );
      const messages = (list.messages as Array<{ id: string }> | undefined) ?? [];
      for (const m of messages) ids.push(m.id);
      pageToken = String(list.nextPageToken ?? "");
      if (!pageToken) break;
    }

    let sent = 0;
    const cutoff = lastCheckedMs - 120_000;

    for (const id of ids) {
      // Stop at the first message older than the previous poll (newest first).
      const meta = await gmailGet(
        accessToken,
        `messages/${encodeURIComponent(id)}?format=metadata` +
          "&metadataHeaders=From&metadataHeaders=Subject" +
          "&metadataHeaders=List-Unsubscribe&metadataHeaders=Precedence" +
          "&metadataHeaders=Auto-Submitted",
      );
      const internalDate = Number(meta.internalDate ?? 0);
      if (internalDate && internalDate < cutoff) break;

      const { data: claimed, error: claimError } = await supabase.rpc("gmail_bot_claim_message", {
        p_account: account.id,
        p_message_id: id,
      });
      if (claimError) throw claimError;
      if (!claimed) continue;

      try {
        const labelIds = ((meta.labelIds as string[] | undefined) ?? []);
        if (labelIds.some((l) => IGNORED_LABELS.has(l))) continue;

        const metaHeaders = (meta.payload as { headers?: Array<{ name?: string; value?: string }> } | undefined)?.headers;
        const precedence = header(metaHeaders, "Precedence").toLowerCase();
        const autoSubmitted = header(metaHeaders, "Auto-Submitted").toLowerCase();
        if (["bulk", "list", "junk"].includes(precedence)) continue;
        if (autoSubmitted && autoSubmitted !== "no") continue;

        const from = header(metaHeaders, "From") || "Unknown sender";
        const subject = header(metaHeaders, "Subject") || "(no subject)";
        const snippet = String(meta.snippet ?? "");

        let bodyText = snippet;
        try {
          const full = await gmailGet(accessToken, `messages/${encodeURIComponent(id)}?format=full`);
          const extracted = messageText(full.payload as Record<string, unknown> | undefined);
          if (extracted) bodyText = extracted;
        } catch (error) {
          console.error("Gmail body fetch failed, using snippet", account.gmail_email, id, error);
        }

        const verdict = await summarize(from, subject, bodyText);
        if (!verdict.important || !verdict.summary) continue;

        const text = [
          `📧 ${account.gmail_email}`,
          `From: ${from}`,
          `Subject: ${subject}`,
          `Summary: ${verdict.summary}`,
        ].join("\n");
        await sendBotMessage(account.user_id, botId, text);
        sent++;
      } catch (error) {
        await supabase.rpc("gmail_bot_release_message", { p_account: account.id, p_message_id: id });
        console.error("Message processing failed", account.gmail_email, id, error);
      }
    }

    const { error: resultError } = await supabase.rpc("gmail_bot_account_result", {
      p_account: account.id,
      p_checked_at: checkedAt,
      p_error: null,
    });
    if (resultError) throw resultError;
    return sent;
  } catch (error) {
    const message = error instanceof Error ? error.message : String(error);
    console.error("Account check failed", account.gmail_email, message);
    await supabase.rpc("gmail_bot_account_result", {
      p_account: account.id,
      p_checked_at: null,
      p_error: message.slice(0, 500),
    });
    return 0;
  }
}

async function handleCheck(req: Request): Promise<Response> {
  if (!SECRET || req.headers.get("x-pickle-secret") !== SECRET) {
    return json({ ok: false, error: "Unauthorized" }, 401);
  }
  if (!GOOGLE_CLIENT_ID || !GOOGLE_CLIENT_SECRET || !GEMINI_API_KEY) {
    return json({ ok: false, error: "Gmail bot secrets are not configured" }, 500);
  }

  const { data: bot, error: botError } = await supabase
    .from("profiles")
    .select("id")
    .eq("username", BOT_USERNAME)
    .maybeSingle();
  if (botError || !bot) return json({ ok: false, error: `Bot account @${BOT_USERNAME} not found` }, 500);

  const { data: accounts, error: listError } = await supabase.rpc("gmail_bot_account_list");
  if (listError) return json({ ok: false, error: listError.message }, 500);

  let sent = 0;
  for (const account of (accounts ?? []) as GmailAccount[]) {
    sent += await processAccount(account, bot.id as string);
  }
  return json({ ok: true, accounts: (accounts ?? []).length, sent });
}

Deno.serve(async (req) => {
  const url = new URL(req.url);
  const path = url.pathname.replace(/\/+$/, "");
  try {
    if (req.method === "GET" && path.endsWith("/callback")) return await handleCallback(url);
    if (req.method === "POST" && path.endsWith("/connect-url")) return await handleConnectUrl(req);
    if (req.method === "GET" && path.endsWith("/accounts")) return await handleAccounts(req);
    if (req.method === "POST" && path.endsWith("/disconnect")) return await handleDisconnect(req);
    if (req.method === "GET" && (path.endsWith("/connect") || path.endsWith("/gmail-bot"))) {
      return await handleConnect(url);
    }
    if (req.method === "POST" && path.endsWith("/check")) return await handleCheck(req);
    return new Response("Not found", { status: 404 });
  } catch (error) {
    console.error("gmail-bot failed", error);
    return json({ ok: false, error: error instanceof Error ? error.message : String(error) }, 500);
  }
});
