import { ActionError } from "@/lib/action"
import { isUniqueViolation } from "@/lib/db"

/// Runs a create at most once per caller-minted id. A phone that loses its
/// connection mid-request cannot know whether the row was written, so it sends
/// the same id again; the second attempt has to find the first one's row rather
/// than add another. `find` must only return a row the caller itself created.
export async function createOnce<T>(
  id: string | undefined,
  find: (id: string) => Promise<T | null>,
  create: () => Promise<T>
): Promise<{ row: T; repeated: boolean }> {
  if (!id) return { row: await create(), repeated: false }

  const existing = await find(id)
  if (existing) return { row: existing, repeated: true }

  try {
    return { row: await create(), repeated: false }
  } catch (error) {
    if (!isUniqueViolation(error)) throw error
    // Two attempts raced. The loser reads the winner's row — or, if the id
    // belongs to someone else, is refused.
    const winner = await find(id)
    if (winner) return { row: winner, repeated: true }
    throw new ActionError("That id is already in use.", "conflict")
  }
}
