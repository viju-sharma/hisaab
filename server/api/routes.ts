import "server-only"

import type { ActionResult } from "@/lib/action"
import { getOrCreateUser } from "@/lib/auth"
import { requireGroupMember } from "@/lib/authz"
import {
  addComment,
  createExpense,
  deleteExpense,
  restoreExpense,
  updateExpense,
} from "@/server/actions/expense"
import {
  archiveGroup,
  changeMemberRole,
  createGroup,
  createInvite,
  joinGroup,
  leaveGroup,
  remindMember,
  removeMember,
  transferOwnership,
  unarchiveGroup,
  updateGroup,
} from "@/server/actions/group"
import {
  markAllNotificationsRead,
  markNotificationRead,
  registerDevice,
  removeDevice,
  updatePreferences,
} from "@/server/actions/notification"
import {
  createRecurring,
  deleteRecurring,
  toggleRecurring,
} from "@/server/actions/recurring"
import { deleteSettlement, recordSettlement } from "@/server/actions/settlement"
import {
  countUnreadNotifications,
  listGroupActivity,
  listNotifications,
  listPersonalActivity,
} from "@/server/queries/activity"
import { getGroupBalances, listPeople } from "@/server/queries/balance"
import {
  getExpenseDetail,
  listCategories,
  listGroupExpenses,
} from "@/server/queries/expense"
import { getGroupDetail, listGroupsForUser } from "@/server/queries/group"
import { previewInvite } from "@/server/queries/invite"
import { listGroupRecurring } from "@/server/queries/recurring"
import { listGroupSettlements } from "@/server/queries/settlement"

import type { Params } from "./router"

type Method = "GET" | "POST" | "PUT" | "PATCH" | "DELETE"
type Query = {
  method: "GET"
  path: string
  /// `null` becomes a 404.
  read: (params: Params) => Promise<unknown>
}
type Mutation = {
  method: Exclude<Method, "GET">
  path: string
  /// The body is untyped here on purpose: every action parses its own input.
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  run: (params: Params, body: any) => Promise<ActionResult<unknown>>
}

/// Everything the phone apps can do. Each line is an existing query or action,
/// so the web and the apps share one set of rules. Ids in the path are applied
/// after the body and therefore win over anything the body says.
export const QUERIES: Query[] = [
  {
    method: "GET",
    path: "me",
    read: async () => {
      const user = await getOrCreateUser()
      return {
        id: user.id,
        name: user.name,
        email: user.email,
        imageUrl: user.imageUrl,
        defaultCurrency: user.defaultCurrency,
        remindersEnabled: user.remindersEnabled,
        pushEnabled: user.pushEnabled,
      }
    },
  },
  {
    method: "GET",
    path: "home",
    read: async () => {
      // First, so the parallel reads below never race to create a new user.
      const user = await getOrCreateUser()
      const [groups, unreadCount] = await Promise.all([
        listGroupsForUser(),
        countUnreadNotifications(),
      ])
      return {
        viewerId: user.id,
        viewerName: user.name,
        groups,
        unreadCount,
        minAndroidVersion: Number(process.env.MIN_ANDROID_VERSION) || 0,
      }
    },
  },
  { method: "GET", path: "people", read: () => listPeople() },
  { method: "GET", path: "activity", read: () => listPersonalActivity(100) },
  { method: "GET", path: "notifications", read: () => listNotifications(100) },
  { method: "GET", path: "invites/:code", read: (p) => previewInvite(p.code!) },
  {
    method: "GET",
    path: "groups/:groupId",
    read: async ({ groupId }) => {
      const [group, balances] = await Promise.all([
        getGroupDetail(groupId!),
        getGroupBalances(groupId!),
      ])
      return { group, balances }
    },
  },
  {
    method: "GET",
    path: "groups/:groupId/expenses",
    read: async ({ groupId }) => {
      const [{ expenses }, settlements] = await Promise.all([
        listGroupExpenses(groupId!),
        listGroupSettlements(groupId!),
      ])
      return { expenses, settlements }
    },
  },
  {
    method: "GET",
    path: "groups/:groupId/activity",
    read: ({ groupId }) => listGroupActivity(groupId!, 100),
  },
  {
    method: "GET",
    path: "groups/:groupId/recurring",
    read: ({ groupId }) => listGroupRecurring(groupId!),
  },
  {
    method: "GET",
    path: "groups/:groupId/categories",
    read: async ({ groupId }) => {
      await requireGroupMember(groupId!)
      return listCategories(groupId!)
    },
  },
  {
    method: "GET",
    path: "expenses/:expenseId",
    read: ({ expenseId }) => getExpenseDetail(expenseId!),
  },
]

export const MUTATIONS: Mutation[] = [
  { method: "PATCH", path: "me", run: (_, b) => updatePreferences(b) },
  { method: "PUT", path: "devices", run: (_, b) => registerDevice(b) },
  { method: "DELETE", path: "devices", run: (_, b) => removeDevice(b) },

  { method: "POST", path: "groups", run: (_, b) => createGroup(b) },
  { method: "POST", path: "groups/join", run: (_, b) => joinGroup(b) },
  {
    method: "PATCH",
    path: "groups/:groupId",
    run: (p, b) => updateGroup({ ...b, groupId: p.groupId }),
  },
  {
    method: "POST",
    path: "groups/:groupId/archive",
    run: (p) => archiveGroup({ groupId: p.groupId! }),
  },
  {
    method: "POST",
    path: "groups/:groupId/unarchive",
    run: (p) => unarchiveGroup({ groupId: p.groupId! }),
  },
  {
    method: "POST",
    path: "groups/:groupId/leave",
    run: (p) => leaveGroup({ groupId: p.groupId! }),
  },
  {
    method: "POST",
    path: "groups/:groupId/invites",
    run: (p, b) => createInvite({ ...b, groupId: p.groupId }),
  },
  {
    method: "POST",
    path: "groups/:groupId/members/:userId/remind",
    run: (p) => remindMember({ groupId: p.groupId!, userId: p.userId! }),
  },
  {
    method: "POST",
    path: "groups/:groupId/members/:userId/owner",
    run: (p) => transferOwnership({ groupId: p.groupId!, userId: p.userId! }),
  },
  {
    method: "PATCH",
    path: "groups/:groupId/members/:userId",
    run: (p, b) =>
      changeMemberRole({ ...b, groupId: p.groupId, userId: p.userId }),
  },
  {
    method: "DELETE",
    path: "groups/:groupId/members/:userId",
    run: (p) => removeMember({ groupId: p.groupId!, userId: p.userId! }),
  },

  { method: "POST", path: "expenses", run: (_, b) => createExpense(b) },
  {
    method: "PUT",
    path: "expenses/:expenseId",
    run: (p, b) => updateExpense({ ...b, expenseId: p.expenseId }),
  },
  {
    method: "DELETE",
    path: "expenses/:expenseId",
    run: (p) => deleteExpense({ expenseId: p.expenseId! }),
  },
  {
    method: "POST",
    path: "expenses/:expenseId/restore",
    run: (p) => restoreExpense({ expenseId: p.expenseId! }),
  },
  {
    method: "POST",
    path: "expenses/:expenseId/comments",
    run: (p, b) => addComment({ ...b, expenseId: p.expenseId }),
  },

  { method: "POST", path: "settlements", run: (_, b) => recordSettlement(b) },
  {
    method: "DELETE",
    path: "settlements/:settlementId",
    run: (p) => deleteSettlement({ settlementId: p.settlementId! }),
  },

  { method: "POST", path: "recurring", run: (_, b) => createRecurring(b) },
  {
    method: "PATCH",
    path: "recurring/:recurringId",
    run: (p, b) => toggleRecurring({ ...b, recurringId: p.recurringId }),
  },
  {
    method: "DELETE",
    path: "recurring/:recurringId",
    run: (p) => deleteRecurring({ recurringId: p.recurringId! }),
  },

  {
    method: "POST",
    path: "notifications/read",
    run: () => markAllNotificationsRead({}),
  },
  {
    method: "POST",
    path: "notifications/:notificationId/read",
    run: (p) => markNotificationRead({ notificationId: p.notificationId! }),
  },
]
