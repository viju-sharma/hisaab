/// Tells Android that Hisaab's app may open hisaab.site links directly. The
/// fingerprints are public by design; listing none simply leaves links opening
/// in the browser.
export function GET() {
  const fingerprints = (process.env.ANDROID_CERT_SHA256 ?? "")
    .split(",")
    .map((value) => value.trim())
    .filter(Boolean)

  return Response.json(
    fingerprints.length === 0
      ? []
      : [
          {
            relation: ["delegate_permission/common.handle_all_urls"],
            target: {
              namespace: "android_app",
              package_name: "site.hisaab.app",
              sha256_cert_fingerprints: fingerprints,
            },
          },
        ]
  )
}
