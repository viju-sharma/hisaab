import {
  afterAll,
  beforeAll,
  beforeEach,
  describe,
  expect,
  it,
  vi,
} from "vitest"

const session = vi.hoisted(() => ({ clerkId: null as string | null }))
const pushed = vi.hoisted(() => [] as { userIds: string[]; title: string }[])

vi.mock("@clerk/nextjs/server", () => ({
  auth: async () => ({ userId: session.clerkId }),
  currentUser: async () =>
    session.clerkId && {
      primaryEmailAddress: { emailAddress: `${session.clerkId}@example.com` },
      emailAddresses: [],
      firstName: session.clerkId.split("_")[0],
      lastName: null,
      username: null,
      imageUrl: null,
    },
}))
vi.mock("next/headers", () => ({ headers: async () => new Headers() }))
vi.mock("next/cache", () => ({ revalidatePath: () => {} }))
vi.mock("next/server", () => ({ after: (fn: () => unknown) => fn() }))
vi.mock("@/lib/push", () => ({
  sendPushToUsers: async (userIds: string[], payload: { title: string }) => {
    if (userIds.length) pushed.push({ userIds, title: payload.title })
  },
}))

import { db } from "@/lib/db"
import { fromDate } from "@/lib/db-time"
import { newId } from "@/lib/id"
import * as route from "@/app/api/v1/[...path]/route"

const run = Date.now().toString(36)
const asha = `asha_${run}`
const ravi = `ravi_${run}`
const outsider = `zed_${run}`

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE"
async function call(
  who: string | null,
  method: Method,
  path: string,
  body?: unknown
) {
  session.clerkId = who
  const request = new Request(`http://test/api/v1/${path}`, {
    method,
    headers: who ? { authorization: "Bearer t" } : {},
    body: body === undefined ? undefined : JSON.stringify(body),
  })
  const response = await route[method](request as never, {
    params: Promise.resolve({ path: path.split("/") }),
  })
  const json = await response.json()
  return { status: response.status, data: json.data, error: json.error }
}

let groupId: string
let ashaId: string
let raviId: string

beforeAll(async () => {
  ashaId = (await call(asha, "GET", "me")).data.id
  raviId = (await call(ravi, "GET", "me")).data.id
  await call(outsider, "GET", "me")
})
beforeEach(async () => {
  pushed.length = 0
  groupId = (await call(asha, "POST", "groups", { name: "Goa" })).data.groupId
  const { data } = await call(asha, "GET", `groups/${groupId}`)
  await call(ravi, "POST", "groups/join", { code: data.group.invite.token })
})
afterAll(() => db.close())

const dinner = (extra: object = {}) => ({
  groupId,
  description: "Dinner",
  amountMinor: 10_001,
  date: "2026-12-01",
  payers: [{ userId: ashaId, amountMinor: 10_001 }],
  split: { method: "EQUAL", participants: [ashaId, raviId] },
  ...extra,
})
const net = async (who: string) =>
  (await call(who, "GET", "home")).data.groups.find(
    (group: { id: string }) => group.id === groupId
  ).myNetMinor as number

describe("access", () => {
  it("refuses requests without a bearer token, even with a session", async () => {
    session.clerkId = asha
    const response = await route.GET(
      new Request("http://test/api/v1/me") as never,
      {
        params: Promise.resolve({ path: ["me"] }),
      }
    )
    expect(response.status).toBe(401)
  })
  it("keeps outsiders out of every group read and write", async () => {
    for (const path of [
      "",
      "/expenses",
      "/activity",
      "/recurring",
      "/categories",
    ]) {
      expect(
        (await call(outsider, "GET", `groups/${groupId}${path}`)).status
      ).toBe(403)
    }
    expect((await call(outsider, "POST", "expenses", dinner())).status).toBe(
      403
    )
    expect(
      (await call(ravi, "PATCH", `groups/${groupId}`, { name: "x" })).status
    ).toBe(403)
  })
  it("does not let a body override the group in the path", async () => {
    const mine = (await call(ravi, "POST", "groups", { name: "Mine" })).data
      .groupId
    const result = await call(ravi, "PATCH", `groups/${groupId}`, {
      groupId: mine,
      name: "x",
    })
    expect(result.status).toBe(403)
  })
})

describe("retries", () => {
  it("records an expense once however often it is sent", async () => {
    const id = newId()
    const results = await Promise.all(
      Array.from({ length: 5 }, () =>
        call(asha, "POST", "expenses", dinner({ id }))
      )
    )
    results.push(await call(asha, "POST", "expenses", dinner({ id })))
    expect(results.map((entry) => entry.data?.expenseId)).toEqual(
      Array(6).fill(id)
    )
    expect(
      (await call(asha, "GET", `groups/${groupId}/expenses`)).data.expenses
    ).toHaveLength(1)
    expect((await net(asha)) + (await net(ravi))).toBe(0)
    expect(
      pushed.filter((entry) => entry.title.includes("added"))
    ).toHaveLength(1)
  })
  it("records a payment and a comment once", async () => {
    const id = newId()
    const pay = {
      id,
      groupId,
      fromUserId: raviId,
      toUserId: ashaId,
      amountMinor: 500,
      date: "2026-12-01",
    }
    await Promise.all([
      call(ravi, "POST", "settlements", pay),
      call(ravi, "POST", "settlements", pay),
    ])
    expect(await net(ravi)).toBe(500)

    const { expenseId } = (await call(asha, "POST", "expenses", dinner())).data
    const comment = { id: newId(), body: "hi" }
    await Promise.all(
      [1, 2].map(() =>
        call(ravi, "POST", `expenses/${expenseId}/comments`, comment)
      )
    )
    expect(
      (await call(asha, "GET", `expenses/${expenseId}`)).data.comments
    ).toHaveLength(1)
  })
  it("never hands one person another's row for a reused id", async () => {
    const id = newId()
    await call(asha, "POST", "expenses", dinner({ id }))
    expect((await call(ravi, "POST", "expenses", dinner({ id }))).status).toBe(
      409
    )
  })
})

describe("edits", () => {
  it("refuses an edit based on an old version", async () => {
    const { expenseId } = (await call(asha, "POST", "expenses", dinner())).data
    const seen = (await call(asha, "GET", `expenses/${expenseId}`)).data
      .updatedAt
    await new Promise((done) => setTimeout(done, 5))
    const edit = (who: string, description: string) =>
      call(
        who,
        "PUT",
        `expenses/${expenseId}`,
        dinner({ description, expectedUpdatedAt: seen })
      )
    expect((await edit(ravi, "First")).status).toBe(200)
    expect((await edit(asha, "Second")).status).toBe(409)
    expect(
      (await call(asha, "GET", `expenses/${expenseId}`)).data.description
    ).toBe("First")
  })
  it("returns the stored exchange rate", async () => {
    const { expenseId } = (
      await call(
        asha,
        "POST",
        "expenses",
        dinner({ currency: "USD", exchangeRate: 83.5 })
      )
    ).data
    const { data } = await call(asha, "GET", `expenses/${expenseId}`)
    expect(data.exchangeRate).toBe(83.5)
    expect(data.groupAmountMinor).toBe(Math.round(10_001 * 83.5))
  })
  it("restores a deleted expense to the same balances", async () => {
    const { expenseId } = (await call(asha, "POST", "expenses", dinner())).data
    const before = await net(asha)
    await call(asha, "DELETE", `expenses/${expenseId}`)
    expect(await net(asha)).toBe(0)
    await call(ravi, "POST", `expenses/${expenseId}/restore`)
    expect(await net(asha)).toBe(before)
  })
})

describe("groups", () => {
  it("makes an archived group read-only until it is unarchived", async () => {
    await call(asha, "POST", `groups/${groupId}/archive`)
    expect((await call(asha, "POST", "expenses", dinner())).status).toBe(400)
    expect((await call(asha, "GET", `groups/${groupId}`)).status).toBe(200)
    await call(asha, "POST", `groups/${groupId}/unarchive`)
    expect((await call(asha, "POST", "expenses", dinner())).status).toBe(200)
  })
  it("lets an owner hand over and leave", async () => {
    expect((await call(asha, "POST", `groups/${groupId}/leave`)).status).toBe(
      400
    )
    expect(
      (await call(asha, "POST", `groups/${groupId}/members/${raviId}/owner`))
        .status
    ).toBe(200)
    expect((await call(asha, "POST", `groups/${groupId}/leave`)).status).toBe(
      200
    )
    expect(
      (await call(ravi, "GET", `groups/${groupId}`)).data.group.viewer.role
    ).toBe("OWNER")
  })
  it("agrees across home, people and balances", async () => {
    await call(asha, "POST", "expenses", dinner())
    const person = (await call(asha, "GET", "people")).data
      .find((entry: { userId: string }) => entry.userId === raviId)
      .groups.find((entry: { groupId: string }) => entry.groupId === groupId)
    expect(person.netMinor).toBe(await net(asha))
    expect(await net(ravi)).toBe(-person.netMinor)
  })
  it("reminds only real debtors, once a day", async () => {
    const remind = (from: string, to: string) =>
      call(from, "POST", `groups/${groupId}/members/${to}/remind`)
    expect((await remind(asha, raviId)).status).toBe(400)
    await call(asha, "POST", "expenses", dinner())
    expect((await remind(ravi, ashaId)).status).toBe(400)
    expect((await remind(asha, raviId)).status).toBe(200)
    expect((await remind(asha, raviId)).status).toBe(400)
  })
  it("previews an invite without revealing members", async () => {
    const { token } = (await call(asha, "GET", `groups/${groupId}`)).data.group
      .invite
    const { data } = await call(outsider, "GET", `invites/${token}`)
    expect(data).toEqual({
      groupId,
      groupName: "Goa",
      colorKey: "ink",
      memberCount: 2,
      alreadyMember: false,
      usable: true,
    })
    expect((await call(outsider, "GET", "invites/nope-nope")).status).toBe(404)
  })
})

describe("accounts", () => {
  it("creates one user when a first sign-in makes several requests", async () => {
    const clerkId = `new_${run}`
    const results = await Promise.all(
      Array.from({ length: 6 }, () => call(clerkId, "GET", "me"))
    )
    expect(new Set(results.map((entry) => entry.data?.id)).size).toBe(1)
    expect(results.every((entry) => entry.status === 200)).toBe(true)
  })
  it("lets someone return with a deleted account's email", async () => {
    const clerkId = `back_${run}`
    const id = (await call(clerkId, "GET", "me")).data.id
    await db.orm.public.User.where((user) => user.id.eq(id)).update({
      clerkId: `old_${run}`,
      deletedAt: fromDate(new Date()),
    })
    const again = await call(clerkId, "GET", "me")
    expect(again.status).toBe(200)
    expect(again.data.id).not.toBe(id)
  })
  it("never takes over a live account's email", async () => {
    const clerkId = `live_${run}`
    const id = (await call(clerkId, "GET", "me")).data.id
    await db.orm.public.User.where((user) => user.id.eq(id)).update({
      clerkId: `other_${run}`,
    })
    expect((await call(clerkId, "GET", "me")).status).toBe(500)
  })
  it("changes only the preferences sent, and moves a phone between people", async () => {
    await call(asha, "PATCH", "me", { remindersEnabled: false, email: "x@y.z" })
    const { data } = await call(asha, "GET", "me")
    expect(data).toMatchObject({
      remindersEnabled: false,
      pushEnabled: true,
      email: `${asha}@example.com`,
    })

    const token = `tok-${run}-${"x".repeat(20)}`
    await call(asha, "PUT", "devices", { token })
    await call(ravi, "PUT", "devices", { token })
    const rows = await db.orm.public.PushSubscription.where({
      endpoint: `fcm:${token}`,
    }).all()
    expect(rows.map((row) => row.userId)).toEqual([raviId])
  })
})
