"use client"

import { useTransition } from "react"
import { useRouter } from "next/navigation"
import { Trash2 } from "lucide-react"

import {
  AlertDialog,
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
  AlertDialogTrigger,
} from "@/components/ui/alert-dialog"
import { HoldButton } from "@/components/motion/hold-button"
import { Button } from "@/components/ui/button"
import { deleteExpense } from "@/server/actions/expense"
import { notify } from "@/lib/notify"

export function DeleteExpenseButton({
  expenseId,
  groupId,
}: {
  expenseId: string
  groupId: string
}) {
  const router = useRouter()
  const [pending, startTransition] = useTransition()

  return (
    <AlertDialog>
      <AlertDialogTrigger asChild>
        <Button variant="ghost" size="icon-sm" aria-label="Delete this expense">
          <Trash2 />
        </Button>
      </AlertDialogTrigger>
      <AlertDialogContent>
        <AlertDialogHeader>
          <AlertDialogTitle>Delete this expense?</AlertDialogTitle>
          <AlertDialogDescription>
            Everyone&apos;s balance will be recalculated. The record stays in the
            group&apos;s history.
          </AlertDialogDescription>
        </AlertDialogHeader>
        <AlertDialogFooter>
          <AlertDialogCancel>Keep it</AlertDialogCancel>
          {/* Held, not tapped: it changes what everyone in the group owes. */}
          <HoldButton
            variant="destructive"
            className="h-10 sm:w-auto"
            disabled={pending}
            onConfirm={() =>
              startTransition(async () => {
                const result = await deleteExpense({ expenseId })
                if (!result.ok) {
                  notify.error(result.error)
                  return
                }
                notify.success("Expense deleted.")
                router.push(`/groups/${groupId}`)
                router.refresh()
              })
            }
          >
            {pending ? "Deleting…" : "Hold to delete"}
          </HoldButton>
        </AlertDialogFooter>
      </AlertDialogContent>
    </AlertDialog>
  )
}
