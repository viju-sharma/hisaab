"use client"

import Link from "next/link"
import { usePathname } from "next/navigation"
import { motion, useReducedMotion } from "motion/react"
import { UserButton } from "@clerk/nextjs"
import { Plus } from "lucide-react"

import { HisaabLogo } from "@/components/brand/logo"
import { GroupMark } from "@/components/hisaab/group-mark"
import { NewExpenseButton } from "@/components/hisaab/new-expense-button"
import { ThemeSwitcher } from "@/components/hisaab/theme-switcher"
import { Glide } from "@/components/motion/glide"
import { NAV_ITEMS } from "@/components/shell/nav"
import { haptic } from "@/lib/haptics"
import { cn } from "@/lib/utils"

export type ShellGroup = {
  id: string
  name: string
  colorKey: string
}

/// One shell, two shapes: a floating glass rail from `md` up, a top bar plus a
/// thumb-reachable floating tab bar below it. Both render the same nav definition, so a
/// new destination only has to be added once.
export function AppShell({
  groups,
  unreadCount,
  children,
}: {
  groups: ShellGroup[]
  unreadCount: number
  children: React.ReactNode
}) {
  const pathname = usePathname()
  const reducedMotion = useReducedMotion()
  const isActive = (href: string) =>
    pathname === href || pathname.startsWith(`${href}/`)

  return (
    <>
      {/* vaul scales this wrapper back when a drawer opens (stack recede). The
          tab bar and the add button are fixed, and a transform on an ancestor
          would re-anchor them to the page instead of the screen, so they live
          outside it. */}
      <div
        data-vaul-drawer-wrapper=""
        className="page-bg flex min-h-svh flex-col bg-background md:flex-row"
      >
        <aside className="sticky top-0 z-30 hidden h-svh w-64 shrink-0 p-4 md:block">
          <div className="glass flex h-full flex-col rounded-3xl p-4">
            <Link href="/dashboard" className="px-2 py-2">
              <HisaabLogo />
            </Link>

            <nav className="mt-6 flex flex-col gap-1">
              {NAV_ITEMS.map((item) => {
                const active = isActive(item.href)
                return (
                  <Link
                    key={item.href}
                    href={item.href}
                    aria-current={active ? "page" : undefined}
                    onClick={() => haptic("tick")}
                    className={cn(
                      "relative isolate flex h-10 items-center gap-2 rounded-full px-4 text-sm font-medium transition-colors duration-300",
                      active
                        ? "text-primary-foreground"
                        : "text-muted-foreground hover:text-foreground"
                    )}
                  >
                    {active ? <Glide id="side-pill" /> : null}
                    <item.icon className="size-4" />
                    {item.label}
                    {item.href === "/notifications" && unreadCount > 0 ? (
                      <span
                        className={cn(
                          "ml-auto rounded-full px-2 text-xs font-semibold",
                          active
                            ? "bg-primary-foreground text-primary"
                            : "bg-primary text-primary-foreground"
                        )}
                      >
                        {unreadCount > 9 ? "9+" : unreadCount}
                      </span>
                    ) : null}
                  </Link>
                )
              })}
            </nav>

            <div className="mt-8 min-h-0 flex-1 overflow-y-auto">
              <p className="eyebrow px-4 pb-2 text-muted-foreground">
                Your groups
              </p>
              <div className="flex flex-col gap-1">
                {groups.map((group) => (
                  <Link
                    key={group.id}
                    href={`/groups/${group.id}`}
                    className={cn(
                      "flex h-10 items-center gap-2 rounded-full px-4 text-sm transition-colors",
                      pathname.startsWith(`/groups/${group.id}`)
                        ? "bg-accent text-foreground"
                        : "text-muted-foreground hover:bg-accent hover:text-foreground"
                    )}
                  >
                    <GroupMark
                      name={group.name}
                      colorKey={group.colorKey}
                      id={group.id}
                      className="size-6 rounded-md"
                    />
                    <span className="truncate">{group.name}</span>
                  </Link>
                ))}
                {groups.length === 0 ? (
                  <p className="px-4 py-2 text-sm text-muted-foreground">
                    No groups yet.
                  </p>
                ) : null}
              </div>
            </div>

            <div className="mt-4 flex items-center justify-between border-t pt-4">
              <UserButton />
              <div className="flex items-center gap-2">
                <ThemeSwitcher />
                <NewExpenseButton groups={groups} />
              </div>
            </div>
          </div>
        </aside>

        {/* The safe-area inset sits outside the row: as padding on the row
            itself it pushed the logo off centre. */}
        <header className="pt-safe sticky top-0 z-30 border-b bg-[var(--glass-bar)] px-4 backdrop-blur-xl backdrop-saturate-150 md:hidden">
          <div className="flex h-14 items-center justify-between">
            <Link href="/dashboard">
              <HisaabLogo />
            </Link>
            <div className="flex items-center gap-2">
              <ThemeSwitcher />
              <UserButton />
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-3xl flex-1 px-4 pb-48 md:px-8 md:pt-8 md:pb-16">
          {/* Keyed on the path so each route settles in rather than replacing
              the last one mid-blink. The distance is deliberately small: this
              runs on every navigation. */}
          <motion.div
            key={pathname}
            initial={reducedMotion ? { opacity: 0 } : { opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.3, ease: [0.16, 1, 0.3, 1] }}
          >
            {children}
          </motion.div>
        </main>
      </div>

      {/* Glass, because the page scrolls underneath it. */}
      <nav className="mb-safe fixed inset-x-4 bottom-2 z-30 mx-auto max-w-md md:hidden">
        {/* A form has its own save button in this spot. */}
        <div
          className={cn(
            "absolute right-0 bottom-20",
            /\/(new|edit)$/.test(pathname) && "hidden"
          )}
        >
          <NewExpenseButton groups={groups}>
            <span className="flex size-14 items-center justify-center rounded-2xl bg-primary text-primary-foreground shadow-[0_16px_32px_var(--shadow)] transition-transform duration-300 active:scale-95">
              <Plus className="size-6" />
              <span className="sr-only">Add an expense</span>
            </span>
          </NewExpenseButton>
        </div>

        <div className="glass grid h-16 auto-cols-fr grid-flow-col rounded-full p-2">
          {NAV_ITEMS.filter((item) => item.primary).map((item) => (
            <TabLink
              key={item.href}
              item={item}
              active={isActive(item.href)}
              badge={item.href === "/notifications" ? unreadCount : 0}
            />
          ))}
        </div>
      </nav>
    </>
  )
}

function TabLink({
  item,
  active,
  badge = 0,
}: {
  item: (typeof NAV_ITEMS)[number]
  active: boolean
  badge?: number
}) {
  return (
    <Link
      href={item.href}
      aria-current={active ? "page" : undefined}
      onClick={() => haptic("tick")}
      className={cn(
        "relative isolate flex min-w-0 flex-col items-center justify-center rounded-full text-xs font-medium transition-colors duration-300",
        active ? "text-primary-foreground" : "text-muted-foreground"
      )}
    >
      {active ? <Glide id="tab-pill" /> : null}
      <item.icon className="size-5" />
      <span className="max-w-full truncate px-1">{item.label}</span>
      {badge > 0 ? (
        <span
          className={cn(
            "absolute top-2 right-1/4 size-2 rounded-full",
            active ? "bg-primary-foreground" : "bg-primary"
          )}
        />
      ) : null}
    </Link>
  )
}
