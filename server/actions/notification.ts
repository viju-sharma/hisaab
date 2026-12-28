"use server"

import { revalidatePath } from "next/cache"
import { z } from "zod"

import { defineAction } from "@/lib/action"
import { db, uniqueIndex } from "@/lib/db"
import { now } from "@/lib/db-time"
import { newId } from "@/lib/id"
import { fcmEndpoint } from "@/lib/push-endpoint"
import {
  deviceSchema,
  preferencesSchema,
  pushSubscriptionSchema,
} from "@/lib/validation"

export const markNotificationRead = defineAction(
  "notification.read",
  z.object({ notificationId: z.string().min(1) }),
  async ({ notificationId }, user) => {
    // Scoped by userId as well as id, so a guessed id reveals nothing.
    await db.orm.public.Notification.where((notification) =>
      notification.id.eq(notificationId)
    )
      .where((notification) => notification.userId.eq(user.id))
      .where((notification) => notification.readAt.isNull())
      .updateAll({ readAt: now() })
    revalidatePath("/notifications")
    return { notificationId }
  }
)

export const markAllNotificationsRead = defineAction(
  "notification.readAll",
  z.object({}),
  async (_input, user) => {
    const count = await db.orm.public.Notification.where((notification) =>
      notification.userId.eq(user.id)
    )
      .where((notification) => notification.readAt.isNull())
      .updateAndCount({ readAt: now() })
    revalidatePath("/notifications")
    return { count }
  }
)

export const savePushSubscription = defineAction(
  "push.subscribe",
  pushSubscriptionSchema,
  async (input, user) => {
    const timestamp = now()
    await db.orm.public.PushSubscription.upsert({
      conflictOn: uniqueIndex({ endpoint: input.endpoint }),
      create: {
        id: newId(),
        userId: user.id,
        endpoint: input.endpoint,
        p256dh: input.keys.p256dh,
        auth: input.keys.auth,
        userAgent: null,
        failureCount: 0,
        createdAt: timestamp,
        lastSeenAt: timestamp,
      },
      update: {
        userId: user.id,
        p256dh: input.keys.p256dh,
        auth: input.keys.auth,
        lastSeenAt: timestamp,
        failureCount: 0,
      },
    })
    return { subscribed: true }
  }
)

export const removePushSubscription = defineAction(
  "push.unsubscribe",
  z.object({ endpoint: z.string().url() }),
  async ({ endpoint }, user) => {
    await db.orm.public.PushSubscription.where((subscription) =>
      subscription.endpoint.eq(endpoint)
    )
      .where((subscription) => subscription.userId.eq(user.id))
      .deleteAndCount()
    return { subscribed: false }
  }
)

/// A phone's registration. It shares the PushSubscription table, told apart by
/// its endpoint prefix, so delivery and pruning have one home and no migration
/// is needed. Signing in on a phone someone else used moves the token to the
/// new person, so the old one stops receiving on it.
export const registerDevice = defineAction(
  "device.register",
  deviceSchema,
  async ({ token }, user) => {
    const timestamp = now()
    await db.orm.public.PushSubscription.upsert({
      conflictOn: uniqueIndex({ endpoint: fcmEndpoint(token) }),
      create: {
        id: newId(),
        userId: user.id,
        endpoint: fcmEndpoint(token),
        p256dh: "",
        auth: "",
        userAgent: "android",
        failureCount: 0,
        createdAt: timestamp,
        lastSeenAt: timestamp,
      },
      update: { userId: user.id, lastSeenAt: timestamp, failureCount: 0 },
    })
    return { registered: true }
  }
)

export const removeDevice = defineAction(
  "device.remove",
  deviceSchema,
  async ({ token }, user) => {
    await db.orm.public.PushSubscription.where((subscription) =>
      subscription.endpoint.eq(fcmEndpoint(token))
    )
      .where((subscription) => subscription.userId.eq(user.id))
      .deleteAndCount()
    return { registered: false }
  }
)

export const updatePreferences = defineAction(
  "user.preferences",
  preferencesSchema,
  async (input, user) => {
    // Named one by one so a request can never reach any other column.
    await db.orm.public.User.where((entry) => entry.id.eq(user.id)).update({
      ...(input.name !== undefined && { name: input.name }),
      ...(input.defaultCurrency !== undefined && {
        defaultCurrency: input.defaultCurrency,
      }),
      ...(input.remindersEnabled !== undefined && {
        remindersEnabled: input.remindersEnabled,
      }),
      ...(input.pushEnabled !== undefined && {
        pushEnabled: input.pushEnabled,
      }),
      updatedAt: now(),
    })
    revalidatePath("/settings")
    return { updated: true }
  }
)
