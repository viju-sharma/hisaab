"use client"

import { useCallback, useEffect, useRef, useState } from "react"

import { haptic } from "@/lib/haptics"
import { holdOutcome, holdProgress } from "@/lib/hold"
import { cn } from "@/lib/utils"

/// A button that only fires if it is held. For the handful of actions that
/// cannot be taken back — recording a payment, deleting — where a second "are
/// you sure?" tap has become a reflex and stopped protecting anyone.
///
/// Letting go early, sliding off, tabbing away or switching apps all cancel.
/// A screen reader's activate gesture cannot be held, so it fires directly:
/// these buttons live inside a dialog that has already asked the question.
export function HoldButton({
  onConfirm,
  disabled = false,
  variant = "default",
  className,
  children,
}: {
  onConfirm: () => void
  disabled?: boolean
  variant?: "default" | "destructive"
  className?: string
  children: React.ReactNode
}) {
  const ref = useRef<HTMLButtonElement>(null)
  const startedAt = useRef<number | null>(null)
  const frame = useRef<number>(0)
  const [holding, setHolding] = useState(false)

  const paint = (value: number) =>
    ref.current?.style.setProperty("--hold", String(value))

  const stop = useCallback((fired: boolean) => {
    if (startedAt.current === null) return
    cancelAnimationFrame(frame.current)
    startedAt.current = null
    setHolding(false)
    paint(0)
    if (!fired) haptic("reject")
  }, [])

  const start = useCallback(() => {
    if (disabled || startedAt.current !== null) return
    const began = performance.now()
    startedAt.current = began
    setHolding(true)
    haptic("press")

    const step = () => {
      if (startedAt.current === null) return
      const now = performance.now()
      paint(holdProgress(began, now))
      if (holdOutcome(began, now) === "fire") {
        stop(true)
        haptic("confirm")
        onConfirm()
        return
      }
      frame.current = requestAnimationFrame(step)
    }
    frame.current = requestAnimationFrame(step)
  }, [disabled, onConfirm, stop])

  useEffect(() => {
    const cancel = () => stop(false)
    document.addEventListener("visibilitychange", cancel)
    return () => {
      document.removeEventListener("visibilitychange", cancel)
      cancelAnimationFrame(frame.current)
    }
  }, [stop])

  return (
    <button
      ref={ref}
      type="button"
      disabled={disabled}
      data-slot="hold-button"
      data-holding={holding}
      style={
        {
          "--hold-fill":
            variant === "destructive"
              ? "color-mix(in oklab, var(--destructive) 35%, transparent)"
              : undefined,
        } as React.CSSProperties
      }
      className={cn(
        "hold inline-flex h-12 w-full items-center justify-center gap-2 rounded-full px-6 text-sm font-semibold transition-transform outline-none focus-visible:ring-2 focus-visible:ring-ring disabled:pointer-events-none disabled:opacity-50 data-[holding=true]:scale-[0.98]",
        variant === "destructive"
          ? "bg-destructive/10 text-destructive"
          : "bg-primary text-primary-foreground",
        className
      )}
      onPointerDown={(event) => {
        if (event.button !== 0) return
        start()
      }}
      onPointerUp={() => stop(false)}
      onPointerLeave={() => stop(false)}
      onPointerCancel={() => stop(false)}
      onBlur={() => stop(false)}
      onContextMenu={(event) => event.preventDefault()}
      onKeyDown={(event) => {
        if (event.key !== " " && event.key !== "Enter") return
        // Stops the browser's own click, which would skip the hold.
        event.preventDefault()
        if (!event.repeat) start()
      }}
      onKeyUp={(event) => {
        if (event.key === " " || event.key === "Enter") stop(false)
      }}
      onClick={(event) => {
        // `detail` is 0 for a click no pointer made. The keyboard's is
        // prevented above, so what is left is assistive technology.
        if (event.detail === 0 && !disabled) {
          haptic("confirm")
          onConfirm()
        }
      }}
    >
      {children}
      <span className="sr-only"> (press and hold)</span>
    </button>
  )
}
