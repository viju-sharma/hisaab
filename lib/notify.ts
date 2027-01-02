import { toast } from "sonner"

import { haptic } from "@/lib/haptics"

/// A toast with its feeling attached, so the phone and the screen always agree
/// about whether something worked. Use this instead of `toast` for the outcome
/// of an action.
export const notify = {
  success(message: string) {
    haptic("confirm")
    toast.success(message)
  },
  error(message: string) {
    haptic("reject")
    toast.error(message)
  },
}
