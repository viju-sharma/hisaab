/// Web Push endpoints are https URLs, so a prefix is enough to tell a phone's
/// FCM token apart in the same column.
const FCM_PREFIX = "fcm:"

export function fcmEndpoint(token: string) {
  return `${FCM_PREFIX}${token}`
}

export function fcmToken(endpoint: string): string | null {
  return endpoint.startsWith(FCM_PREFIX)
    ? endpoint.slice(FCM_PREFIX.length)
    : null
}
