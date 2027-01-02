import { PageHeader } from "@/components/hisaab/page-header"
import { SectionHeading } from "@/components/hisaab/section-heading"
import { LitCard } from "@/components/motion/lit-card"

/// Skeleton handoff. Each of these is the real screen's layout — the same
/// components, the same classes — holding placeholder words under
/// `data-loading`, which turns every `.sk` into a bar exactly where its text
/// will be. When the page arrives nothing moves; the bars become words.
///
/// The placeholder strings are only there for their width. If a screen's
/// layout changes, change its skeleton with it, or the handoff starts to jump.

function Frame({ children }: { children: React.ReactNode }) {
  return (
    <div data-loading="" aria-busy="true" aria-live="polite">
      {children}
      <span className="sr-only">Loading</span>
    </div>
  )
}

function Header({
  title,
  description,
  action = true,
}: {
  title: string
  description?: string
  action?: boolean
}) {
  return (
    <PageHeader
      title={<span className="sk block">{title}</span>}
      description={
        description ? (
          <span className="sk block">{description}</span>
        ) : undefined
      }
      actions={action ? <span className="sk block h-8 w-24" /> : undefined}
    />
  )
}

function BalanceCard({ chips = false }: { chips?: boolean }) {
  return (
    <LitCard tone="settled">
      <p className="eyebrow sk">You are owed</p>
      <p className="sk mt-2 text-4xl font-bold">₹00,000.00</p>
      {chips ? (
        <div className="mt-6 grid grid-cols-2 gap-2">
          {["Owed to you", "You owe"].map((label) => (
            <div key={label} className="chip rounded-lg px-4 py-2">
              <p className="sk text-xs">{label}</p>
              <p className="sk text-sm font-semibold">₹00,000</p>
            </div>
          ))}
        </div>
      ) : null}
    </LitCard>
  )
}

function Rows({ count, meta = true }: { count: number; meta?: boolean }) {
  return (
    <ul className="layer divide-y overflow-hidden rounded-2xl">
      {Array.from({ length: count }, (_, index) => (
        <li key={index} className="flex items-center gap-4 p-4">
          <span className="size-10 shrink-0 rounded-lg bg-[var(--skeleton)]" />
          <span className="min-w-0 flex-1">
            <span className="sk block text-sm font-semibold">
              {index % 2 ? "A shared group" : "Another group name"}
            </span>
            {meta ? (
              <span className="sk block text-xs">Paid by someone</span>
            ) : null}
          </span>
          <span className="sk shrink-0 text-sm font-semibold">₹0,000</span>
        </li>
      ))}
    </ul>
  )
}

export function DashboardSkeleton() {
  return (
    <Frame>
      <Header
        title="Namaste, friend"
        description="Everything you owe and everything you are owed."
      />
      <BalanceCard chips />
      <section className="mt-8">
        <SectionHeading>
          <span className="sk">Groups</span>
        </SectionHeading>
        <Rows count={3} meta={false} />
      </section>
    </Frame>
  )
}

export function GroupsSkeleton() {
  return (
    <Frame>
      <Header title="Groups" description="Every shared ledger you are part of." />
      <div className="grid gap-4 sm:grid-cols-2">
        {Array.from({ length: 4 }, (_, index) => (
          <div key={index} className="layer flex flex-col gap-4 rounded-2xl p-4">
            <div className="flex items-start justify-between gap-2">
              <span className="size-10 rounded-lg bg-[var(--skeleton)]" />
              <span className="sk text-sm font-semibold">₹0,000</span>
            </div>
            <div>
              <p className="sk text-sm font-semibold">A shared group</p>
              <p className="sk text-xs">0 members · 00 expenses</p>
            </div>
            <span className="size-8 rounded-full bg-[var(--skeleton)]" />
          </div>
        ))}
      </div>
    </Frame>
  )
}

export function GroupSkeleton() {
  return (
    <Frame>
      <BalanceCard />
      <div className="mt-8">
        <SectionHeading>
          <span className="sk">Yesterday</span>
        </SectionHeading>
        <Rows count={4} />
      </div>
    </Frame>
  )
}

export function ListSkeleton({
  title,
  description,
}: {
  title: string
  description?: string
}) {
  return (
    <Frame>
      <Header title={title} description={description} action={false} />
      <Rows count={5} />
    </Frame>
  )
}
