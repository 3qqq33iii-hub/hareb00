import { serve } from "https://deno.land/std@0.224.0/http/server.ts"
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.49.1"

interface ServiceAccount {
  project_id: string
  client_email: string
  private_key: string
  token_uri?: string
}

interface OutboxEvent {
  id: string
  event_type: "chat" | "support"
  recipient_user_id: string
  sender_user_id: string | null
  sender_name: string | null
  ad_id: string | null
  ad_title: string | null
  support_message_id: string | null
  status: string
  attempts: number
  updated_at?: string | null
}

const UUID_REGEX =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i

const MAX_ATTEMPTS = 5
const STALE_PROCESSING_MS = 5 * 60 * 1000
const DEFAULT_TOKEN_URI = "https://oauth2.googleapis.com/token"
const FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging"

async function fetchWithTimeout(
  url: string,
  init: RequestInit,
  timeoutMs = 10_000,
): Promise<Response> {
  const controller = new AbortController()
  const timer = setTimeout(() => controller.abort(), timeoutMs)
  try {
    return await fetch(url, { ...init, signal: controller.signal })
  } finally {
    clearTimeout(timer)
  }
}

function jsonResponse(body: Record<string, unknown>, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json; charset=utf-8" },
  })
}

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder()
  const bytesA = enc.encode(a)
  const bytesB = enc.encode(b)
  if (bytesA.length !== bytesB.length || bytesA.length === 0) return false
  let diff = 0
  for (let i = 0; i < bytesA.length; i++) {
    diff |= bytesA[i] ^ bytesB[i]
  }
  return diff === 0
}

function base64UrlEncode(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input
  let binary = ""
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i])
  }
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "")
}

function pemToArrayBuffer(pem: string): ArrayBuffer {
  const cleaned = pem
    .replace(/-----BEGIN PRIVATE KEY-----/g, "")
    .replace(/-----END PRIVATE KEY-----/g, "")
    .replace(/\\n/g, "")
    .replace(/\s+/g, "")
  const binary = atob(cleaned)
  const bytes = new Uint8Array(binary.length)
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i)
  }
  return bytes.buffer
}

async function getGoogleAccessToken(sa: ServiceAccount): Promise<string> {
  const nowSec = Math.floor(Date.now() / 1000)
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }))
  const claims = base64UrlEncode(
    JSON.stringify({
      iss: sa.client_email,
      scope: FCM_SCOPE,
      aud: sa.token_uri || DEFAULT_TOKEN_URI,
      iat: nowSec,
      exp: nowSec + 3600,
    }),
  )
  const signingInput = `${header}.${claims}`

  const key = await crypto.subtle.importKey(
    "pkcs8",
    pemToArrayBuffer(sa.private_key),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  )

  const signature = await crypto.subtle.sign(
    "RSASSA-PKCS1-v1_5",
    key,
    new TextEncoder().encode(signingInput),
  )
  const jwt = `${signingInput}.${base64UrlEncode(new Uint8Array(signature))}`

  const tokenRes = await fetchWithTimeout(sa.token_uri || DEFAULT_TOKEN_URI, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  }, 10_000)
  if (!tokenRes.ok) {
    const errText = await tokenRes.text()
    throw new Error(`OAuth token exchange failed (${tokenRes.status}): ${errText.slice(0, 300)}`)
  }
  const tokenJson = await tokenRes.json()
  if (!tokenJson.access_token || typeof tokenJson.access_token !== "string") {
    throw new Error("OAuth response missing access_token")
  }
  return tokenJson.access_token
}

function buildSafeNotification(event: OutboxEvent): {
  title: string
  body: string
  channelId: string
  data: Record<string, string>
} {
  if (event.event_type === "support") {
    return {
      title: "متجر حريب - الدعم والمساعدة",
      body: "لديك رد جديد من الدعم والمساعدة",
      channelId: "support_replies_channel",
      data: {
        type: "support",
        event_id: event.id,
        recipient_uid: event.recipient_user_id,
        support_message_id: event.support_message_id ?? "",
      },
    }
  }

  const senderName = ((event.sender_name ?? "").trim() || "مستخدم").slice(0, 80)
  const adTitle = ((event.ad_title ?? "").trim() || "إعلان").slice(0, 120)
  return {
    title: "رسالة جديدة",
    body: `رسالة جديدة من ${senderName} حول إعلان: ${adTitle}`,
    channelId: "chat_messages_channel",
    data: {
      type: "chat",
      event_id: event.id,
      ad_id: event.ad_id ?? "",
      sender_uid: event.sender_user_id ?? "",
      recipient_uid: event.recipient_user_id,
      sender_name: senderName,
      ad_title: adTitle,
    },
  }
}

serve(async (req) => {
  if (req.method !== "POST") {
    return jsonResponse({ error: "Method not allowed" }, 405)
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? ""
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? ""
  const dispatchSecret = Deno.env.get("FCM_DISPATCH_SECRET") ?? ""
  const serviceAccountRaw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT") ?? ""

  if (!supabaseUrl || !serviceRoleKey || !dispatchSecret || !serviceAccountRaw) {
    return jsonResponse({ error: "Server configuration incomplete" }, 500)
  }

  // Authorize only trusted database trigger / webhook callers
  const providedSecret = req.headers.get("x-dispatch-secret") ?? ""
  const authHeader = req.headers.get("authorization") ?? ""
  const bearerToken = authHeader.toLowerCase().startsWith("bearer ")
    ? authHeader.slice(7).trim()
    : ""

  const authorized =
    timingSafeEqual(providedSecret, dispatchSecret) ||
    timingSafeEqual(bearerToken, dispatchSecret)
  if (!authorized) {
    return jsonResponse({ error: "Unauthorized" }, 401)
  }

  let body: { event_id?: unknown }
  try {
    body = await req.json()
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400)
  }

  const eventId = typeof body?.event_id === "string" ? body.event_id.trim() : ""
  if (!UUID_REGEX.test(eventId)) {
    return jsonResponse({ error: "Invalid event_id" }, 400)
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  })

  // Fetch event and prevent replay / duplicate dispatch
  const { data: eventRow, error: fetchError } = await admin
    .from("push_notification_outbox")
    .select(
      "id, event_type, recipient_user_id, sender_user_id, sender_name, ad_id, ad_title, support_message_id, status, attempts, updated_at",
    )
    .eq("id", eventId)
    .maybeSingle()

  if (fetchError || !eventRow) {
    return jsonResponse({ error: "Event not found" }, 404)
  }
  const event = eventRow as OutboxEvent

  if (event.status === "sent" || event.status === "skipped") {
    return jsonResponse({ success: true, skipped: true, reason: "already_processed" }, 200)
  }
  if (event.attempts >= MAX_ATTEMPTS) {
    if (event.status !== "failed") {
      const { error: failErr } = await admin
        .from("push_notification_outbox")
        .update({
          status: "failed",
          last_error: "max_attempts_exceeded",
          updated_at: new Date().toISOString(),
        })
        .eq("id", event.id)
      if (failErr) {
        console.error("Failed to mark stale event as failed:", failErr.message)
      }
    }
    return jsonResponse({ error: "Max attempts exceeded" }, 409)
  }

  // Atomically claim event to prevent concurrent duplicate sends (also reclaim stale processing rows)
  const staleCutoffIso = new Date(Date.now() - STALE_PROCESSING_MS).toISOString()
  let claimQuery = admin
    .from("push_notification_outbox")
    .update({
      status: "processing",
      attempts: event.attempts + 1,
      updated_at: new Date().toISOString(),
    })
    .eq("id", event.id)
  if (event.status === "processing") {
    claimQuery = claimQuery.eq("status", "processing").lt("updated_at", staleCutoffIso)
  } else {
    claimQuery = claimQuery.in("status", ["pending", "failed"])
  }
  const { data: claimed, error: claimErr } = await claimQuery.select("id").maybeSingle()

  if (claimErr) {
    console.error("Failed to claim outbox event:", claimErr.message)
    return jsonResponse({ error: "Failed to claim outbox event" }, 500)
  }

  if (!claimed) {
    return jsonResponse({ success: true, skipped: true, reason: "already_claimed" }, 200)
  }

  // Block self-notifications strictly on the server
  if (
    !event.recipient_user_id ||
    (event.sender_user_id && event.sender_user_id === event.recipient_user_id)
  ) {
    const { error: skipErr } = await admin
      .from("push_notification_outbox")
      .update({
        status: "skipped",
        last_error: "self_or_missing_recipient",
        updated_at: new Date().toISOString(),
      })
      .eq("id", event.id)
    if (skipErr) console.error("Failed to mark skipped event:", skipErr.message)
    return jsonResponse({ success: true, skipped: true, reason: "self_or_missing_recipient" }, 200)
  }

  // Load recipient device FCM tokens
  const { data: tokenRows, error: tokenErr } = await admin
    .from("user_fcm_tokens")
    .select("fcm_token")
    .eq("user_id", event.recipient_user_id)

  if (tokenErr) {
    const { error: updateErr } = await admin
      .from("push_notification_outbox")
      .update({
        status: "failed",
        last_error: tokenErr.message.slice(0, 300),
        updated_at: new Date().toISOString(),
      })
      .eq("id", event.id)
    if (updateErr) console.error("Failed to update outbox on token load error:", updateErr.message)
    return jsonResponse({ error: "Failed to load device tokens" }, 500)
  }

  const tokens = (tokenRows ?? [])
    .map((r: { fcm_token: string }) => (r.fcm_token ?? "").trim())
    .filter((t: string) => t.length > 0)

  if (tokens.length === 0) {
    const { error: noTokErr } = await admin
      .from("push_notification_outbox")
      .update({
        status: "skipped",
        last_error: "no_registered_tokens",
        updated_at: new Date().toISOString(),
      })
      .eq("id", event.id)
    if (noTokErr) console.error("Failed to mark no_registered_tokens:", noTokErr.message)
    return jsonResponse({ success: true, sent_count: 0, reason: "no_registered_tokens" }, 200)
  }

  let sa: ServiceAccount
  try {
    sa = JSON.parse(serviceAccountRaw) as ServiceAccount
    if (!sa.project_id || !sa.client_email || !sa.private_key) {
      throw new Error("Incomplete service account JSON")
    }
  } catch {
    const { error: saErr } = await admin
      .from("push_notification_outbox")
      .update({
        status: "failed",
        last_error: "invalid_service_account_secret",
        updated_at: new Date().toISOString(),
      })
      .eq("id", event.id)
    if (saErr) console.error("Failed to update outbox on invalid SA:", saErr.message)
    return jsonResponse({ error: "Invalid FIREBASE_SERVICE_ACCOUNT secret" }, 500)
  }

  let accessToken: string
  try {
    accessToken = await getGoogleAccessToken(sa)
  } catch (err) {
    const msg = err instanceof Error ? err.message : String(err)
    const { error: oauthErr } = await admin
      .from("push_notification_outbox")
      .update({
        status: "failed",
        last_error: msg.slice(0, 300),
        updated_at: new Date().toISOString(),
      })
      .eq("id", event.id)
    if (oauthErr) console.error("Failed to update outbox on OAuth error:", oauthErr.message)
    return jsonResponse({ error: "OAuth authentication failed" }, 502)
  }

  const notif = buildSafeNotification(event)
  const fcmUrl = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(sa.project_id)}/messages:send`

  let sentCount = 0
  const staleTokens: string[] = []
  const errors: string[] = []

  for (const deviceToken of tokens) {
    // True data-only high-priority payload on Android guarantees MatjarFirebaseMessagingService
    // runs so bell mute, silent/custom notification tone channels, deduplication, and recipient
    // privacy checks are always enforced without duplicate OS+app banners.
    const fcmPayload = {
      message: {
        token: deviceToken,
        data: {
          ...notif.data,
          channel_id: notif.channelId,
        },
        android: {
          priority: "high",
          ttl: "86400s",
        },
      },
    }

    try {
      const res = await fetchWithTimeout(fcmUrl, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json; charset=utf-8",
        },
        body: JSON.stringify(fcmPayload),
      }, 10_000)

      if (res.ok) {
        sentCount += 1
      } else {
        const errText = await res.text()
        let isUnregistered = errText.includes("registration-token-not-registered")
        try {
          const parsed = JSON.parse(errText) as {
            error?: {
              status?: string
              details?: Array<{ errorCode?: string }>
            }
          }
          const details = parsed?.error?.details ?? []
          const hasUnregisteredDetail = details.some((d) => d?.errorCode === "UNREGISTERED")
          if (hasUnregisteredDetail) {
            isUnregistered = true
          }
        } catch {
          if (errText.includes('"UNREGISTERED"')) {
            isUnregistered = true
          }
        }
        if (isUnregistered) {
          staleTokens.push(deviceToken)
        } else {
          errors.push(`HTTP ${res.status}: ${errText.slice(0, 120)}`)
        }
      }
    } catch (err) {
      const msg = err instanceof Error ? err.message : String(err)
      errors.push(`FETCH_ERR: ${msg.slice(0, 120)}`)
    }
  }

  // Clean up expired/unregistered device tokens
  if (staleTokens.length > 0) {
    const { error: deleteTokensErr } = await admin
      .from("user_fcm_tokens")
      .delete()
      .in("fcm_token", staleTokens)
    if (deleteTokensErr) {
      console.error("Failed to remove stale FCM tokens:", deleteTokensErr.message)
    }
  }

  const finalStatus = sentCount > 0
    ? "sent"
    : errors.length > 0
      ? "failed"
      : "skipped"
  const lastError = finalStatus === "skipped"
    ? "all_tokens_unregistered"
    : errors.length > 0
      ? errors.join(" | ").slice(0, 300)
      : null
  const { error: finalUpdateErr } = await admin
    .from("push_notification_outbox")
    .update({
      status: finalStatus,
      sent_at: finalStatus === "sent" ? new Date().toISOString() : null,
      last_error: lastError,
      updated_at: new Date().toISOString(),
    })
    .eq("id", event.id)

  if (finalUpdateErr) {
    console.error("Failed to persist final outbox status:", finalUpdateErr.message)
    return jsonResponse({ error: "Failed to persist final outbox status" }, 500)
  }

  const ok = finalStatus === "sent" || finalStatus === "skipped"
  return jsonResponse({
    success: ok,
    status: finalStatus,
    sent_count: sentCount,
    removed_stale_tokens: staleTokens.length,
    error_count: errors.length,
  }, ok ? 200 : 502)
})
