"use client"

import { useEffect, useRef, useState } from "react"
import Image from "next/image"
import Link from "next/link"
import { SignUpButton } from "@clerk/nextjs"
import { BedDouble, Bike } from "lucide-react"
import { LayoutGroup, MotionConfig, motion } from "motion/react"

import { LitCard, LitState } from "@/components/motion/lit-card"
import { RollingMoney } from "@/components/motion/rolling-money"
import { Button } from "@/components/ui/button"
import { cn } from "@/lib/utils"

/// The landing page as one continuous story. A single dinner bill sits on a
/// stage that stays put while the page scrolls; each chapter of text that
/// passes changes the scene, and the pieces that exist in both scenes — the
/// bill, its photograph, the four people — travel to their new place instead
/// of being swapped out.

const EASE = [0.16, 1, 0.3, 1] as const
const MOVE = { duration: 0.7, ease: EASE }

const PEOPLE = [
  { id: "you", initial: "Y", name: "You" },
  { id: "asha", initial: "A", name: "Asha" },
  { id: "rohan", initial: "R", name: "Rohan" },
  { id: "meera", initial: "M", name: "Meera" },
] as const

type PersonId = (typeof PEOPLE)[number]["id"]

const CHAPTERS = [
  {
    title: "Split it the way it happened.",
    body: "Evenly, by exact amounts, by percentage or by shares. More than one person can have paid, and rent can add itself every month.",
  },
  {
    title: "Every expense lands in one ledger.",
    body: "The trip, the flat and the Friday lunch each get a group. Amounts read in lakhs, and spending abroad converts at the rate on the day and locks in.",
  },
  {
    title: "Nothing quietly changes.",
    body: "Every edit is recorded with who made it and what it changed, and the whole group sees it.",
  },
  {
    title: "Debts tangle fast.",
    body: "A week in, everyone owes someone. Four people can hold six debts between them.",
  },
  {
    title: "Hisaab squares it in the fewest payments.",
    body: "Six debts become two payments. Meera owes nothing, so she pays nothing.",
  },
  {
    title: "One number tells you where you stand.",
    body: "Friends join with a short code or a link, and the total keeps itself current on every device.",
  },
]

const SCENES = CHAPTERS.length + 1

function Face({ id, className }: { id: PersonId; className?: string }) {
  const person = PEOPLE.find((entry) => entry.id === id)!
  return (
    <motion.span
      layoutId={`face-${id}`}
      transition={MOVE}
      style={{ borderRadius: 999 }}
      className={cn(
        "grid size-10 shrink-0 place-items-center border bg-background text-sm font-semibold text-foreground",
        className
      )}
    >
      {person.initial}
    </motion.span>
  )
}

/// Anything that belongs to one scene only arrives a beat after the shared
/// pieces have started moving, so the eye follows the travel first.
function Arrive({
  className,
  delay = 0.15,
  children,
}: {
  className?: string
  delay?: number
  children: React.ReactNode
}) {
  return (
    <motion.div
      initial={{ opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.5, ease: EASE, delay }}
      className={className}
    >
      {children}
    </motion.div>
  )
}

function Photo({
  className,
  landing = false,
  radius = 16,
}: {
  className?: string
  landing?: boolean
  radius?: number
}) {
  return (
    <motion.div
      layoutId="bill-photo"
      transition={MOVE}
      style={{ borderRadius: radius }}
      data-landing={landing ? "" : undefined}
      className={cn(
        "shrink-0 overflow-hidden",
        className
      )}
    >
      <Image
        src="/landing/dinner.jpg"
        alt=""
        fill
        loading="eager"
        sizes="(min-width: 768px) 500px, 100vw"
        className="object-cover"
      />
    </motion.div>
  )
}

/// The bill once it has become a row: in the split and in the ledger.
function BillRow() {
  return (
    <motion.div
      layoutId="bill"
      transition={MOVE}
      className="flex items-center gap-4"
    >
      <Photo className="relative size-12" />
      <span className="min-w-0 flex-1">
        <motion.span
          layoutId="bill-title"
          layout="position"
          transition={MOVE}
          className="block truncate text-sm font-semibold"
        >
          Dinner at Britannia
        </motion.span>
        <motion.span
          layoutId="bill-meta"
          layout="position"
          transition={MOVE}
          className="block truncate text-xs text-muted-foreground"
        >
          You paid
        </motion.span>
      </span>
      <motion.span
        layoutId="bill-amount"
        transition={MOVE}
        className="tabular shrink-0 text-sm font-semibold"
      >
        ₹6,000
      </motion.span>
    </motion.div>
  )
}

function BillScene() {
  return (
    <motion.div layoutId="bill" transition={MOVE} className="grid gap-4">
      <Photo landing className="relative h-24 w-full md:h-44" />
      <div className="flex items-end justify-between gap-4">
        <span className="min-w-0">
          <motion.span
            layoutId="bill-title"
            layout="position"
            transition={MOVE}
            className="block truncate text-sm font-semibold"
          >
            Dinner at Britannia
          </motion.span>
          <motion.span
            layoutId="bill-meta"
            layout="position"
            transition={MOVE}
            className="block truncate text-xs text-muted-foreground"
          >
            You paid
          </motion.span>
        </span>
        <motion.span
          layoutId="bill-amount"
          transition={MOVE}
          className="tabular shrink-0 text-4xl font-bold"
        >
          ₹6,000
        </motion.span>
      </div>
      <div className="flex items-center gap-2 border-t pt-4">
        {PEOPLE.map((person) => (
          <Face key={person.id} id={person.id} />
        ))}
        <Arrive className="ml-auto text-right">
          <span className="block text-xs text-muted-foreground">
            Split four ways
          </span>
          <span className="tabular block text-sm font-semibold">
            ₹1,500 each
          </span>
        </Arrive>
      </div>
    </motion.div>
  )
}

function SplitScene() {
  return (
    <div className="grid gap-4">
      <BillRow />
      <Arrive className="flex gap-2 text-xs font-semibold">
        <span className="rounded-full bg-primary px-4 py-2 text-primary-foreground">
          Equally
        </span>
        {["Exact", "Percent", "Shares"].map((way) => (
          <span
            key={way}
            className="rounded-full bg-muted px-4 py-2 text-muted-foreground max-[380px]:last:hidden"
          >
            {way}
          </span>
        ))}
      </Arrive>
      <div className="grid grid-cols-2 gap-2">
        {PEOPLE.map((person, index) => (
          <div
            key={person.id}
            className="flex items-center gap-2 rounded-2xl bg-muted/50 p-2"
          >
            <Face id={person.id} />
            <Arrive delay={0.2 + index * 0.06} className="min-w-0">
              <span className="block truncate text-xs text-muted-foreground">
                {person.name}
              </span>
              <span className="tabular block text-sm font-semibold">
                ₹1,500
              </span>
            </Arrive>
          </div>
        ))}
      </div>
    </div>
  )
}

const LEDGER = [
  { title: "Scooter rentals", meta: "Asha paid", amount: "₹2,400", icon: Bike },
  {
    title: "Villa, two nights",
    meta: "Rohan paid, from $144",
    amount: "₹12,000",
    icon: BedDouble,
  },
]

function LedgerScene() {
  return (
    <div className="grid gap-4">
      <div className="flex items-center gap-4">
        <Arrive className="relative size-10 shrink-0 overflow-hidden rounded-lg">
          <Image
            src="/landing/trip.jpg"
            alt=""
            fill
            sizes="40px"
            className="object-cover"
          />
        </Arrive>
        <Arrive className="min-w-0 flex-1">
          <span className="block truncate text-sm font-semibold">Goa trip</span>
          <span className="block truncate text-xs text-muted-foreground">
            ₹20,400 spent
          </span>
        </Arrive>
        <div className="flex shrink-0 -space-x-3">
          {PEOPLE.map((person) => (
            <Face key={person.id} id={person.id} />
          ))}
        </div>
      </div>
      <div className="grid gap-4 border-t pt-4">
        <BillRow />
        {LEDGER.map((row, index) => (
          <Arrive
            key={row.title}
            delay={0.2 + index * 0.08}
            className="flex items-center gap-4"
          >
            <span className="grid size-12 shrink-0 place-items-center rounded-2xl bg-muted text-muted-foreground">
              <row.icon className="size-4" />
            </span>
            <span className="min-w-0 flex-1">
              <span className="block truncate text-sm font-semibold">
                {row.title}
              </span>
              <span className="block truncate text-xs text-muted-foreground">
                {row.meta}
              </span>
            </span>
            <span className="tabular shrink-0 text-sm font-semibold">
              {row.amount}
            </span>
          </Arrive>
        ))}
      </div>
    </div>
  )
}

const EDITS: { by: PersonId; text: string; when: string }[] = [
  { by: "asha", text: "Asha changed Villa to ₹12,000", when: "Today, 9:14 am" },
  { by: "rohan", text: "Rohan deleted Parking", when: "Yesterday" },
  { by: "you", text: "You added Dinner at Britannia", when: "18 December" },
  { by: "meera", text: "Meera joined with the code", when: "16 December" },
]

function HistoryScene() {
  return (
    <div className="grid gap-4">
      {EDITS.map((edit, index) => (
        <div key={edit.by} className="flex items-center gap-4">
          <Face id={edit.by} />
          <Arrive delay={0.2 + index * 0.06} className="min-w-0">
            <span className="block truncate text-sm font-semibold">
              {edit.text}
            </span>
            <span className="block truncate text-xs text-muted-foreground">
              {edit.when}
            </span>
          </Arrive>
        </div>
      ))}
    </div>
  )
}

const SPOT: Record<PersonId, [number, number]> = {
  you: [128, 28],
  asha: [28, 150],
  rohan: [228, 150],
  meera: [128, 228],
}

const TANGLE: [PersonId, PersonId][] = [
  ["asha", "you"],
  ["rohan", "you"],
  ["meera", "you"],
  ["asha", "meera"],
  ["meera", "rohan"],
  ["rohan", "asha"],
]

const SQUARED: [PersonId, PersonId][] = [
  ["asha", "you"],
  ["rohan", "you"],
]

/// A line from one face to another, stopped short of both so the arrowhead
/// lands on the rim and not under the circle.
function span(from: PersonId, to: PersonId) {
  const [x1, y1] = SPOT[from]
  const [x2, y2] = SPOT[to]
  const length = Math.hypot(x2 - x1, y2 - y1)
  const ux = (x2 - x1) / length
  const uy = (y2 - y1) / length
  return {
    x1: x1 + ux * 26,
    y1: y1 + uy * 26,
    x2: x2 - ux * 32,
    y2: y2 - uy * 32,
  }
}

function GraphScene({ squared }: { squared: boolean }) {
  const edges = squared ? SQUARED : TANGLE
  return (
    <div className="relative mx-auto size-64">
      <svg
        viewBox="0 0 256 256"
        className={cn(
          "absolute inset-0 size-full",
          squared ? "text-foreground" : "text-muted-foreground"
        )}
      >
        <defs>
          <marker
            id="story-arrow"
            viewBox="0 0 10 10"
            refX="5"
            refY="5"
            markerWidth="6"
            markerHeight="6"
            orient="auto-start-reverse"
          >
            <path d="M0 0 10 5 0 10z" fill="currentColor" />
          </marker>
        </defs>
        {edges.map(([from, to], index) => (
          <motion.line
            key={`${squared}-${from}-${to}`}
            {...span(from, to)}
            stroke="currentColor"
            strokeWidth={squared ? 2.5 : 1.5}
            strokeLinecap="round"
            markerEnd="url(#story-arrow)"
            initial={{ opacity: 0 }}
            animate={{ opacity: squared ? 1 : 0.6 }}
            transition={{ duration: 0.5, delay: 0.25 + index * 0.06 }}
          />
        ))}
      </svg>
      {PEOPLE.map((person) => (
        <span
          key={person.id}
          className="absolute"
          style={{
            left: SPOT[person.id][0] - 20,
            top: SPOT[person.id][1] - 20,
          }}
        >
          <Face id={person.id} />
        </span>
      ))}
      <Arrive
        key={String(squared)}
        className="absolute top-0 left-0 text-xs font-semibold text-muted-foreground"
      >
        {squared ? "2 payments" : "6 debts"}
      </Arrive>
      {squared ? (
        <>
          <Arrive
            delay={0.4}
            className="tabular absolute top-16 left-2 text-xs font-semibold"
          >
            ₹3,000
          </Arrive>
          <Arrive
            delay={0.46}
            className="tabular absolute top-16 right-2 text-xs font-semibold"
          >
            ₹1,500
          </Arrive>
        </>
      ) : null}
    </div>
  )
}

const OWED: { by: PersonId; text: string; amount: string }[] = [
  { by: "asha", text: "Asha pays you", amount: "₹3,000" },
  { by: "rohan", text: "Rohan pays you", amount: "₹1,500" },
  { by: "meera", text: "Meera is settled", amount: "" },
]

function BalanceScene() {
  return (
    <div className="grid gap-4">
      <LitCard tone="owed" className="flex items-end justify-between p-4">
        <Arrive delay={0.1}>
          <LitState>You are owed</LitState>
          <RollingMoney
            minor={450_000}
            className="mt-2 block text-4xl font-bold"
          />
        </Arrive>
        <Face id="you" />
      </LitCard>
      <div className="grid gap-2">
        {OWED.map((row, index) => (
          <div key={row.by} className="flex items-center gap-4">
            <Face id={row.by} />
            <Arrive
              delay={0.2 + index * 0.06}
              className="flex min-w-0 flex-1 items-center justify-between gap-4 text-sm"
            >
              <span className="truncate font-semibold">{row.text}</span>
              <span className="tabular shrink-0 text-positive">
                {row.amount}
              </span>
            </Arrive>
          </div>
        ))}
      </div>
    </div>
  )
}

function Scene({ scene }: { scene: number }) {
  if (scene === 0) return <BillScene />
  if (scene === 1) return <SplitScene />
  if (scene === 2) return <LedgerScene />
  if (scene === 3) return <HistoryScene />
  if (scene === 4 || scene === 5) return <GraphScene squared={scene === 5} />
  return <BalanceScene />
}

export function Story() {
  const [scene, setScene] = useState(0)
  const marks = useRef<(HTMLElement | null)[]>([])
  const root = useRef<HTMLDivElement>(null)
  const opening = useRef<HTMLDivElement>(null)

  useEffect(() => {
    let frame = 0
    const wide = window.matchMedia("(min-width: 768px)")
    const still = window.matchMedia("(prefers-reduced-motion: reduce)")

    /// The opening: the dinner photograph fills the window, and the first
    /// stretch of scrolling shrinks it into its slot on the bill. It is tied
    /// to the scroll position itself, so it can be dragged back and forth.
    const open = () => {
      const stage = root.current
      const photo = opening.current
      if (!stage || !photo) return
      const slot = stage.querySelector<HTMLElement>("[data-landing]")
      const hero = marks.current[0]
      const distance = wide.matches
        ? window.innerHeight * 0.5
        : Math.max(240, hero?.offsetHeight ?? 0)
      const p =
        still.matches || !slot
          ? 1
          : Math.min(1, Math.max(0, window.scrollY / distance))
      stage.style.setProperty("--p", String(p))
      // The darkening behind the headline lifts only at the end, once the
      // photograph has drawn back from behind the words.
      stage.style.setProperty(
        "--shade",
        String(p < 0.7 ? 1 : 1 - (p - 0.7) / 0.3)
      )
      // At rest the headline is plain white on the photograph. Once the
      // photograph starts to draw back, the words are blended by difference,
      // so they read light over the picture and dark over the page.
      stage.style.setProperty("--blend", p <= 0 ? "normal" : "difference")
      stage.style.setProperty("--landed", p >= 1 ? "1" : "0")
      if (p >= 1 || !slot) {
        photo.style.opacity = "0"
        return
      }
      const to = slot.getBoundingClientRect()
      const mix = (from: number, end: number) => from + (end - from) * p
      photo.style.opacity = "1"
      photo.style.top = `${mix(0, to.top)}px`
      photo.style.left = `${mix(0, to.left)}px`
      photo.style.width = `${mix(window.innerWidth, to.width)}px`
      photo.style.height = `${mix(window.innerHeight, to.height)}px`
      photo.style.borderRadius = `${mix(0, 16)}px`
    }

    const read = () => {
      frame = 0
      open()
      // A chapter takes the stage once its heading has risen past this line:
      // a little below the middle on a wide screen, and near the bottom on a
      // phone, where the stage itself covers the top half.
      const line = window.innerHeight * (wide.matches ? 0.6 : 0.85)
      let next = 0
      marks.current.forEach((mark, index) => {
        if (mark && mark.getBoundingClientRect().top < line) next = index
      })
      setScene(next)
    }
    const queue = () => {
      if (!frame) frame = requestAnimationFrame(read)
    }

    queue()
    window.addEventListener("scroll", queue, { passive: true })
    window.addEventListener("resize", queue)
    return () => {
      cancelAnimationFrame(frame)
      window.removeEventListener("scroll", queue)
      window.removeEventListener("resize", queue)
    }
  }, [])

  return (
    <MotionConfig reducedMotion="user">
      <div
        ref={root}
        data-story
        style={
          {
            "--p": 0,
            "--shade": 1,
            "--landed": 0,
            "--blend": "normal",
          } as React.CSSProperties
        }
        className="md:grid md:grid-cols-2 md:gap-x-16"
      >
        <section
          ref={(node) => {
            marks.current[0] = node
          }}
          className="pt-12 md:col-start-1 md:row-start-1 md:flex md:min-h-[calc(100svh-6rem)] md:flex-col md:justify-center md:py-16"
        >
          <p className="rise-in relative z-20 text-white [mix-blend-mode:var(--blend)] text-sm font-semibold opacity-70">
            हिसाब, the account between friends
          </p>
          <h1
            className="rise-in relative z-20 text-white [mix-blend-mode:var(--blend)] mt-4 text-4xl font-bold text-balance"
            style={{ animationDelay: "0.07s" }}
          >
            Who paid, who owes, and what it takes to be square.
          </h1>
          <p
            className="rise-in relative z-20 text-white [mix-blend-mode:var(--blend)] mt-6 max-w-md text-sm text-pretty opacity-80"
            style={{ animationDelay: "0.14s" }}
          >
            Hisaab keeps the ledger for your flat, your trip, and the dinner
            nobody wants to work out. In rupees, on every device, without the
            spreadsheet.
          </p>
          <div
            className="rise-in relative z-20 mt-8 flex flex-wrap items-center gap-2"
            style={{ animationDelay: "0.21s" }}
          >
            <SignUpButton>
              <Button size="lg">Start a group</Button>
            </SignUpButton>
            <Button asChild size="lg" variant="outline">
              <Link href="/join">I have an invite code</Link>
            </Button>
          </div>
          <p
            className="rise-in relative z-20 text-white [mix-blend-mode:var(--blend)] mt-6 text-xs opacity-70"
            style={{ animationDelay: "0.28s" }}
          >
            Free. Scroll to follow one dinner bill to the end.
          </p>
        </section>

        {/* On a phone this wrapper dissolves, so the stage sticks against the
            whole story and not just its own height. */}
        <div className="max-md:contents md:col-start-2 md:row-span-2 md:row-start-1">
          <div
            aria-hidden
            className="sticky top-0 z-10 max-md:-mx-4 max-md:bg-[color-mix(in_srgb,var(--background)_calc(var(--p)*100%),transparent)] max-md:px-4 max-md:pt-24 md:top-24 md:flex md:h-[calc(100svh-8rem)] md:flex-col md:justify-center"
          >
            {/* The card is solid from the first frame. The opening
                photograph lies behind it and, on scroll, draws in until it
                sits exactly under the card's own picture of the same table. */}
            <div className="relative h-80 md:h-[26rem]">
              <div
                ref={opening}
                data-opening
                aria-hidden
                className="fixed top-0 left-0 h-svh w-screen overflow-hidden"
              >
                <Image
                  src="/landing/dinner.jpg"
                  alt=""
                  fill
                  preload
                  sizes="100vw"
                  className="object-cover"
                />
                {/* Dark only where the headline sits: down the left on a
                    wide screen, across the top on a phone. */}
                <div className="absolute inset-0 bg-linear-to-r from-black/90 via-black/85 via-48% to-black/0 to-80% opacity-(--shade) max-md:hidden" />
                <div className="absolute inset-0 bg-linear-to-b from-black/75 via-black/60 via-55% to-black/10 opacity-(--shade) md:hidden" />
              </div>
              <div className="layer absolute inset-0 rounded-4xl" />
              <div className="relative flex h-full flex-col justify-center overflow-hidden rounded-4xl p-4 md:p-8">
                <LayoutGroup>
                  <Scene scene={scene} />
                </LayoutGroup>
              </div>
            </div>
            <div className="flex justify-center gap-2 py-4 opacity-(--p)">
              {Array.from({ length: SCENES }, (_, index) => (
                <span
                  key={index}
                  className={cn(
                    "h-1 rounded-full transition-all duration-500",
                    index === scene ? "w-6 bg-foreground" : "w-1 bg-border"
                  )}
                />
              ))}
            </div>
          </div>
        </div>

        <div className="max-md:pb-[20svh] md:relative md:z-10 md:col-start-1 md:pb-[10svh] md:row-start-2">
          {CHAPTERS.map((chapter, index) => (
            <section
              key={chapter.title}
              className="max-md:pt-[36svh] md:flex md:min-h-[80svh] md:flex-col md:justify-center"
            >
              <div
                ref={(node) => {
                  marks.current[index + 1] = node
                }}
              >
                <h2 className="max-w-sm text-xl font-semibold text-balance">
                  {chapter.title}
                </h2>
                <p className="mt-4 max-w-sm text-sm text-pretty text-muted-foreground">
                  {chapter.body}
                </p>
              </div>
            </section>
          ))}
        </div>
      </div>
    </MotionConfig>
  )
}
