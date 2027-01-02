"use client"

import { motion, useReducedMotion } from "motion/react"

import { cn } from "@/lib/utils"

/// The pill behind whichever item is active. Render it inside the active item
/// only: because every instance shares an `id`, it slides from the old item to
/// the new one instead of blinking between them.
export function Glide({ id, className }: { id: string; className?: string }) {
  const reduced = useReducedMotion()

  return (
    <motion.span
      layoutId={id}
      aria-hidden
      className={cn("absolute inset-0 -z-10 rounded-full bg-primary", className)}
      transition={
        reduced
          ? { duration: 0 }
          : { type: "tween", duration: 0.5, ease: [0.16, 1, 0.3, 1] }
      }
    />
  )
}
