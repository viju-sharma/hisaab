import { cn } from "@/lib/utils"

function Skeleton({ className, ...props }: React.ComponentProps<"div">) {
  return (
    <div
      data-slot="skeleton"
      className={cn(
        "animate-[sk-pulse_1.1s_ease-in-out_infinite_alternate] rounded-md bg-[var(--skeleton)]",
        className
      )}
      {...props}
    />
  )
}

export { Skeleton }
