import { auth } from "@clerk/nextjs/server"
import type { NextRequest } from "next/server"

import { type ActionErrorCode, describeError } from "@/lib/action"
import { withRequestContext } from "@/lib/observability/request"
import { matchPath } from "@/server/api/router"
import { MUTATIONS, QUERIES } from "@/server/api/routes"

const STATUS: Record<ActionErrorCode, number> = {
  invalid: 422,
  unauthenticated: 401,
  forbidden: 403,
  rejected: 400,
  conflict: 409,
  internal: 500,
}

type Context = { params: Promise<{ path: string[] }> }

/// Balances are personal and change constantly, so nothing between here and
/// the phone may keep a copy.
const HEADERS = { "Cache-Control": "private, no-store" }

function failure(
  code: ActionErrorCode | "notFound",
  message: string,
  fieldErrors?: Record<string, string[]>
) {
  return Response.json(
    { error: { code, message, fieldErrors } },
    { status: code === "notFound" ? 404 : STATUS[code], headers: HEADERS }
  )
}

/// Bearer tokens only. Accepting the web session's cookie here would let
/// another site's form post on a signed-in visitor's behalf; server actions
/// have Next's own origin check, and this has none.
async function rejectUnlessBearer(request: NextRequest) {
  if (!request.headers.get("authorization")?.startsWith("Bearer ")) {
    return failure("unauthenticated", "Sign in to continue.")
  }
  const { userId } = await auth()
  return userId ? null : failure("unauthenticated", "Sign in to continue.")
}

export async function GET(request: NextRequest, context: Context) {
  const { path } = await context.params
  const refused = await rejectUnlessBearer(request)
  if (refused) return refused

  for (const route of QUERIES) {
    const params = matchPath(route.path, path)
    if (!params) continue
    return withRequestContext(`api:GET ${route.path}`, async () => {
      try {
        const data = await route.read(params)
        if (data === null) return failure("notFound", "That is not here.")
        return Response.json({ data }, { headers: HEADERS })
      } catch (error) {
        const { code, error: message } = describeError(error, route.path)
        return failure(code, message)
      }
    })
  }
  return failure("notFound", "No such endpoint.")
}

async function mutate(request: NextRequest, context: Context) {
  const { path } = await context.params
  const refused = await rejectUnlessBearer(request)
  if (refused) return refused

  for (const route of MUTATIONS) {
    if (route.method !== request.method) continue
    const params = matchPath(route.path, path)
    if (!params) continue

    let body: unknown = {}
    const text = await request.text()
    if (text) {
      try {
        body = JSON.parse(text)
      } catch {
        return failure("invalid", "The request body is not valid JSON.")
      }
      if (typeof body !== "object" || body === null || Array.isArray(body)) {
        return failure("invalid", "The request body must be an object.")
      }
    }

    const result = await route.run(params, body)
    if (result.ok)
      return Response.json({ data: result.data }, { headers: HEADERS })
    return failure(result.code, result.error, result.fieldErrors)
  }
  return failure("notFound", "No such endpoint.")
}

export { mutate as DELETE, mutate as PATCH, mutate as POST, mutate as PUT }
