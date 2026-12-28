import { describe, expect, it } from "vitest"

import { createGroupSchema, updateGroupSchema } from "./validation"

describe("updateGroupSchema", () => {
  it("returns only the fields that were sent", () => {
    // A default leaking in here would silently reset the group's type, colour
    // and currency whenever a single setting is changed.
    expect(
      updateGroupSchema.parse({ groupId: "g1", simplifyDebts: false })
    ).toEqual({ groupId: "g1", simplifyDebts: false })
    expect(updateGroupSchema.parse({ groupId: "g1", name: "Goa" })).toEqual({
      groupId: "g1",
      name: "Goa",
    })
  })
})

describe("createGroupSchema", () => {
  it("still fills in defaults for a new group", () => {
    expect(createGroupSchema.parse({ name: "Goa" })).toEqual({
      name: "Goa",
      type: "OTHER",
      colorKey: "ink",
      currency: "INR",
      simplifyDebts: true,
    })
  })
})
