import { describe, expect, it } from "vitest"

import { matchPath } from "./router"

describe("matchPath", () => {
  it("captures parameters", () => {
    expect(
      matchPath("groups/:groupId/members/:userId", [
        "groups",
        "g",
        "members",
        "u",
      ])
    ).toEqual({
      groupId: "g",
      userId: "u",
    })
  })
  it("needs the whole path", () => {
    expect(matchPath("groups/:groupId", ["groups"])).toBeNull()
    expect(matchPath("groups/:groupId", ["groups", "g", "leave"])).toBeNull()
    expect(matchPath("me", ["home"])).toBeNull()
  })
})
