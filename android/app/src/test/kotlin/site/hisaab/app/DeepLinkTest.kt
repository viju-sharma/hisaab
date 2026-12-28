package site.hisaab.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import site.hisaab.app.core.DeepLink
import site.hisaab.app.ui.Route

class DeepLinkTest {
  @Test
  fun `web, app and notification links agree`() {
    val expected = listOf(Route.Home, Route.Group("g1"), Route.Expense("e1"))
    for (link in
      listOf(
        "https://www.hisaab.site/groups/g1/expenses/e1",
        "https://hisaab.site/groups/g1/expenses/e1?utm=x",
        "hisaab://groups/g1/expenses/e1",
        "/groups/g1/expenses/e1",
      )) assertEquals(link, expected, DeepLink.parse(link))
  }

  @Test
  fun `opens invites, balances and settings`() {
    assertEquals(listOf(Route.Home, Route.Join("AbC123")), DeepLink.parse("https://www.hisaab.site/join/AbC123"))
    assertEquals(listOf(Route.Home, Route.Group("g", 1)), DeepLink.parse("/groups/g/balances"))
    assertEquals(listOf(Route.Home, Route.Group("g", 2)), DeepLink.parse("https://hisaab.site/groups/g/insights"))
    assertEquals(listOf(Route.Home, Route.Group("g"), Route.GroupSettings("g")), DeepLink.parse("/groups/g/settings"))
    assertEquals(listOf(Route.Home, Route.GroupForm(null)), DeepLink.parse("hisaab://groups/new"))
    assertEquals(listOf(Route.Home), DeepLink.parse("https://hisaab.site/dashboard"))
  }

  @Test
  fun `ignores other sites and anything malformed`() {
    for (link in listOf("https://evil.example/groups/g1", "javascript:alert(1)", "https://hisaab.site/groups/..%2Fme", "::", "hisaab://nowhere")) {
      assertNull(link, DeepLink.parse(link))
    }
  }
}
