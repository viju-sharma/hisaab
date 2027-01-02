"use client"

import { useOptimistic, useTransition } from "react"

import { Switch } from "@/components/ui/switch"
import { updateGroup } from "@/server/actions/group"
import { notify } from "@/lib/notify"

/// Only decides which view leads on the balances page, so it is safe to flip at
/// any time: no balance changes. The server re-checks that the actor is an admin.
export function SimplifyDebtsSwitch({
  groupId,
  enabled,
}: {
  groupId: string
  enabled: boolean
}) {
  const [pending, startTransition] = useTransition()
  // Falls back to the saved value by itself if the update fails.
  const [checked, setChecked] = useOptimistic(enabled)

  const onChange = (next: boolean) =>
    startTransition(async () => {
      setChecked(next)
      const result = await updateGroup({ groupId, simplifyDebts: next })
      if (!result.ok) notify.error(result.error)
    })

  return (
    <Switch
      aria-label="Simplify debts"
      checked={checked}
      onCheckedChange={onChange}
      disabled={pending}
    />
  )
}
