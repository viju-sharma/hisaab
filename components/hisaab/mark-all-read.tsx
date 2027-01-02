"use client"

import { useTransition } from "react"
import { useRouter } from "next/navigation"

import { Button } from "@/components/ui/button"
import { markAllNotificationsRead } from "@/server/actions/notification"
import { notify } from "@/lib/notify"

export function MarkAllReadButton() {
  const router = useRouter()
  const [pending, startTransition] = useTransition()

  return (
    <Button
      variant="outline"
      size="sm"
      disabled={pending}
      onClick={() =>
        startTransition(async () => {
          const result = await markAllNotificationsRead({})
          if (!result.ok) {
            notify.error(result.error)
            return
          }
          router.refresh()
        })
      }
    >
      Mark all read
    </Button>
  )
}
