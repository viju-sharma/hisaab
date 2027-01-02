"use client"

import { useEffect, useRef } from "react"

import { cn } from "@/lib/utils"

const MAX_TILT = 14

/// A sideways row of cards that lean into a flick and settle flat when it
/// stops. The lean is driven by scroll speed, so a slow drag barely moves them.
export function TiltRow({
  className,
  children,
  ...props
}: React.ComponentProps<"div">) {
  const ref = useRef<HTMLDivElement>(null)

  useEffect(() => {
    const row = ref.current
    if (!row) return
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return

    let lastLeft = row.scrollLeft
    let lastTime = performance.now()
    let velocity = 0
    let settle: ReturnType<typeof setTimeout> | undefined

    const apply = () => {
      const tilt = Math.max(-MAX_TILT, Math.min(MAX_TILT, velocity * 9))
      row.style.setProperty("--tilt", `${tilt.toFixed(2)}deg`)
    }
    const onScroll = () => {
      const now = performance.now()
      const elapsed = Math.max(1, now - lastTime)
      velocity = velocity * 0.6 + ((row.scrollLeft - lastLeft) / elapsed) * 0.4
      lastLeft = row.scrollLeft
      lastTime = now
      apply()
      clearTimeout(settle)
      settle = setTimeout(() => {
        velocity = 0
        apply()
      }, 90)
    }

    row.addEventListener("scroll", onScroll, { passive: true })
    return () => {
      row.removeEventListener("scroll", onScroll)
      clearTimeout(settle)
    }
  }, [])

  return (
    <div
      ref={ref}
      data-slot="tilt-row"
      className={cn("tilt-row flex gap-2 overflow-x-auto", className)}
      {...props}
    >
      {children}
    </div>
  )
}
