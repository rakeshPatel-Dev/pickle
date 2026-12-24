import { createClient } from "npm:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const PUSH_SECRET = Deno.env.get("PICKLE_PUSH_SECRET") ?? "";
const SERVICE_ACCOUNT_RAW = Deno.env.get("FCM_SERVICE_ACCOUNT") ?? "";

const supabase = createClient(SUPABASE_URL, SERVICE_KEY, {
  auth: { persistSession: false },
});

const responseLabels: Record<string, string> = {
  going: "going",
  maybe: "a maybe",
  not_going: "not going",
  wait_for_me: "coming soon",
};

function base64Url(input: string | Uint8Array): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemBytes(pem: string): Uint8Array {
  const clean = pem.replace(/-----[^-]+-----/g, "").replace(/\s/g, "");
  return Uint8Array.from(atob(clean), (c) => c.charCodeAt(0));
}

type ServiceAccount = {
  project_id: string;
  client_email: string;
  private_key: string;
};

let accessToken = { value: "", expiresAt: 0 };

async function fcmAccessToken(account: ServiceAccount): Promise<string> {
  if (accessToken.value && Date.now() < accessToken.expiresAt) return accessToken.value;

  const now = Math.floor(Date.now() / 1000);
  const header = base64Url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = base64Url(JSON.stringify({
    iss: account.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    iat: now,
    exp: now + 3600,
  }));
  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemBytes(account.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(`${header}.${claims}`),
  );
  const assertion = `${header}.${claims}.${base64Url(new Uint8Array(signature))}`;

  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!response.ok) throw new Error(`FCM auth failed: ${await response.text()}`);

  const data = await response.json();
  accessToken = {
    value: data.access_token,
    expiresAt: Date.now() + Math.max(60, (data.expires_in ?? 3600) - 60) * 1000,
  };
  return accessToken.value;
}

async function sendToTokens(
  account: ServiceAccount,
  tokens: string[],
  data: Record<string, string>,
): Promise<{ sent: number; failed: number }> {
  if (tokens.length === 0) return { sent: 0, failed: 0 };
  const bearer = await fcmAccessToken(account);
  let sent = 0;
  let failed = 0;
  await Promise.all(tokens.map(async (token) => {
    const response = await fetch(
      `https://fcm.googleapis.com/v1/projects/${account.project_id}/messages:send`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${bearer}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: {
            token,
            data,
            android: { priority: "HIGH" },
          },
        }),
      },
    );
    if (response.ok) {
      sent += 1;
    } else {
      failed += 1;
      console.error("FCM send failed", response.status, await response.text());
    }
  }));
  return { sent, failed };
}

async function displayName(userId: string): Promise<string> {
  const { data } = await supabase
    .from("profiles")
    .select("display_name")
    .eq("id", userId)
    .maybeSingle();
  return data?.display_name ?? "Someone";
}

async function memberTokens(conversationId: string, excludeUserId: string): Promise<string[]> {
  const { data: members } = await supabase
    .from("conversation_members")
    .select("user_id")
    .eq("conversation_id", conversationId)
    .neq("user_id", excludeUserId)
    .eq("muted", false);
  const ids = (members ?? []).map((m) => m.user_id);
  if (ids.length === 0) return [];
  const { data: tokens } = await supabase
    .from("device_tokens")
    .select("token")
    .in("user_id", ids);
  return (tokens ?? []).map((t) => t.token).filter(Boolean);
}

async function userTokens(userId: string, conversationId: string): Promise<string[]> {
  const { data: membership } = await supabase
    .from("conversation_members")
    .select("muted")
    .eq("conversation_id", conversationId)
    .eq("user_id", userId)
    .maybeSingle();
  if (membership?.muted) return [];
  const { data } = await supabase
    .from("device_tokens")
    .select("token")
    .eq("user_id", userId);
  return (data ?? []).map((t) => t.token).filter(Boolean);
}

async function handleRecord(
  table: string,
  record: Record<string, unknown>,
): Promise<{ sent: number; failed: number }> {
  const account = JSON.parse(SERVICE_ACCOUNT_RAW) as ServiceAccount;

  if (table === "messages") {
    const tokens = await memberTokens(record.conversation_id as string, record.sender_id as string);
    return await sendToTokens(account, tokens, {
      title: await displayName(record.sender_id as string),
      body: (record.body as string) ?? "",
      conversation_id: record.conversation_id as string,
      id: record.id as string,
      type: "message",
    });
  }

  if (table === "meal_invitations") {
    const tokens = await memberTokens(record.conversation_id as string, record.sender_id as string);
    return await sendToTokens(account, tokens, {
      title: await displayName(record.sender_id as string),
      body: `is up for ${record.meal_type}. Tap to join.`,
      conversation_id: record.conversation_id as string,
      id: record.id as string,
      type: "invitation",
    });
  }

  if (table === "invitation_responses") {
    const { data: invitation } = await supabase
      .from("meal_invitations")
      .select("id, conversation_id, sender_id, meal_type")
      .eq("id", record.invitation_id)
      .maybeSingle();
    if (!invitation || invitation.sender_id === record.user_id) return { sent: 0, failed: 0 };

    const tokens = await userTokens(invitation.sender_id, invitation.conversation_id);
    const label = responseLabels[record.response as string] ?? (record.response as string);
    return await sendToTokens(account, tokens, {
      title: `Your ${invitation.meal_type} plan`,
      body: `${await displayName(record.user_id as string)} is ${label}`,
      conversation_id: invitation.conversation_id,
      id: `${record.invitation_id}-${record.user_id}`,
      type: "response",
    });
  }

  return { sent: 0, failed: 0 };
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405 });
  if (!PUSH_SECRET || req.headers.get("x-pickle-secret") !== PUSH_SECRET) {
    return new Response("Unauthorized", { status: 401 });
  }
  if (!SERVICE_ACCOUNT_RAW || !SERVICE_KEY) {
    return new Response("Push is not configured", { status: 500 });
  }

  try {
    const payload = await req.json();
    const result = payload?.record && payload?.table
      ? await handleRecord(payload.table, payload.record)
      : { sent: 0, failed: 0 };
    return new Response(JSON.stringify({ ok: true, ...result }), {
      headers: { "Content-Type": "application/json" },
    });
  } catch (error) {
    console.error("Push failed", error);
    return new Response(JSON.stringify({ ok: false }), {
      status: 500,
      headers: { "Content-Type": "application/json" },
    });
  }
});