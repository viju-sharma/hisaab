import { ViewTransition } from "react"

/// Marks something as the same object on two pages. When a navigation takes
/// you from one to the other, it travels and resizes instead of vanishing and
/// reappearing — a group's mark moving from its row into its header.
///
/// Names have to be unique among what is on screen, so only wrap the copy in
/// the page content, never the one in the sidebar.
export function Shared({
  name,
  children,
}: {
  name: string
  children: React.ReactNode
}) {
  return <ViewTransition name={name}>{children}</ViewTransition>
}

export const sharedName = {
  groupMark: (id: string) => `group-mark-${id}`,
  groupName: (id: string) => `group-name-${id}`,
}
