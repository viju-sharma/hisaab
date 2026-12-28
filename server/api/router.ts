/// A small path matcher. `:name` captures one segment. First match wins, so
/// fixed paths are listed before the patterns that would swallow them.
export type Params = Record<string, string>

export function matchPath(pattern: string, path: string[]): Params | null {
  const parts = pattern.split("/").filter(Boolean)
  if (parts.length !== path.length) return null

  const params: Params = {}
  for (const [index, part] of parts.entries()) {
    const segment = path[index]!
    if (part.startsWith(":")) params[part.slice(1)] = segment
    else if (part !== segment) return null
  }
  return params
}
