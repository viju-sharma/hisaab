import "server-only"

import { createSign } from "node:crypto"

import { log } from "@/lib/observability/logger"
import type { PushPayload } from "@/lib/push"

type ServiceAccount = {
  project_id: string
  client_email: string
  private_key: string
}

const TOKEN_URL = "https://oauth2.googleapis.com/token"
const SCOPE = "https://www.googleapis.com/auth/firebase.messaging"
const TIMEOUT_MS = 10_000

let account: ServiceAccount | null | undefined
let accessToken: { value: string; expiresAt: number } | null = null

/// The service account JSON from the Firebase console, whole, in one variable.
function serviceAccount(): ServiceAccount | null {
  if (account !== undefined) return account
  const raw = process.env.FIREBASE_SERVICE_ACCOUNT
  if (!raw) return (account = null)
  try {
    account = JSON.parse(raw) as ServiceAccount
  } catch {
    log.error("fcm.badServiceAccount", {})
    account = null
  }
  return account
}

async function getAccessToken(from: ServiceAccount): Promise<string> {
  const nowSeconds = Math.floor(Date.now() / 1000)
  if (accessToken && accessToken.expiresAt > nowSeconds + 60) {
    return accessToken.value
  }

  const encode = (value: object) =>
    Buffer.from(JSON.stringify(value)).toString("base64url")
  const unsigned = `${encode({ alg: "RS256", typ: "JWT" })}.${encode({
    iss: from.client_email,
    scope: SCOPE,
    aud: TOKEN_URL,
    iat: nowSeconds,
    exp: nowSeconds + 3600,
  })}`
  const signature = createSign("RSA-SHA256")
    .update(unsigned)
    .sign(from.private_key, "base64url")

  const response = await fetch(TOKEN_URL, {
    method: "POST",
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: `${unsigned}.${signature}`,
    }),
    signal: AbortSignal.timeout(TIMEOUT_MS),
  })
  if (!response.ok) throw new Error(`FCM auth failed: ${response.status}`)
  const body = (await response.json()) as {
    access_token: string
    expires_in: number
  }
  accessToken = {
    value: body.access_token,
    expiresAt: nowSeconds + body.expires_in,
  }
  return accessToken.value
}

/// Data-only, so the app builds the notification itself and can choose the
/// channel, group related ones and open the right screen. Returns "gone" only
/// when Google says the installation is gone; anything else is worth keeping.
export async function sendFcm(
  fid: string,
  payload: PushPayload
): Promise<"sent" | "gone" | "failed" | "skipped"> {
  const from = serviceAccount()
  if (!from) return "skipped"

  try {
    const response = await fetch(
      `https://fcm.googleapis.com/v1/projects/${from.project_id}/messages:send`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${await getAccessToken(from)}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: {
            fid,
            data: {
              title: payload.title,
              body: payload.body ?? "",
              href: payload.href ?? "",
              tag: payload.tag ?? "",
            },
            android: { priority: "HIGH", ttl: "259200s" },
          },
        }),
        signal: AbortSignal.timeout(TIMEOUT_MS),
      }
    )
    if (response.ok) return "sent"
    if (response.status === 404) return "gone"
    log.warn("fcm.failed", { status: response.status })
    return "failed"
  } catch (error) {
    log.warn("fcm.failed", { error })
    return "failed"
  }
}
