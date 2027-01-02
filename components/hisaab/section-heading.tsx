import { cn } from "@/lib/utils"

/// One heading style for every section in the app. Before this the same idea
/// was written three ways on three screens, which read as three different
/// hierarchies rather than one.
export function SectionHeading({
  children,
  actions,
  className,
}: {
  children: React.ReactNode
  actions?: React.ReactNode
  className?: string
}) {
  return (
    <div className={cn("flex items-center justify-between gap-4 px-2 pb-2", className)}>
      <h2 className="eyebrow text-muted-foreground">
        {children}
      </h2>
      {actions}
    </div>
  )
}
