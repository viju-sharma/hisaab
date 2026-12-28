package site.hisaab.app.data

import java.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json

/** Unknown fields are ignored so a newer server never breaks an older app. */
val HisaabJson = Json {
  ignoreUnknownKeys = true
  explicitNulls = false
  coerceInputValues = true
  encodeDefaults = true
  classDiscriminator = "method"
}

object InstantSerializer : KSerializer<Instant> {
  override val descriptor = PrimitiveSerialDescriptor("Instant", PrimitiveKind.STRING)

  override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())

  override fun deserialize(decoder: Decoder): Instant = Instant.parse(decoder.decodeString())
}

typealias Time = @Serializable(InstantSerializer::class) Instant

@Serializable
data class Me(
  val id: String,
  val name: String? = null,
  val email: String = "",
  val imageUrl: String? = null,
  val defaultCurrency: String = "INR",
  val remindersEnabled: Boolean = true,
  val pushEnabled: Boolean = true,
)

@Serializable
data class Person(val userId: String, val name: String = "Someone", val imageUrl: String? = null)

@Serializable
data class HomeData(
  val viewerId: String,
  val viewerName: String? = null,
  val groups: List<GroupSummary> = emptyList(),
  val unreadCount: Int = 0,
  val minAndroidVersion: Int = 0,
)

@Serializable
data class GroupSummary(
  val id: String,
  val name: String,
  val colorKey: String = "ink",
  val currency: String = "INR",
  val archivedAt: Time? = null,
  val expenseCount: Int = 0,
  val members: List<Person> = emptyList(),
  val myNetMinor: Long = 0,
)

@Serializable
data class PersonBalance(
  val userId: String,
  val name: String,
  val imageUrl: String? = null,
  val groups: List<SharedGroup> = emptyList(),
) {
  @Serializable
  data class SharedGroup(
    val groupId: String,
    val name: String,
    val colorKey: String = "ink",
    val currency: String,
    val netMinor: Long,
  )

  val totals: Map<String, Long>
    get() =
      groups.groupBy { it.currency }.mapValues { (_, all) -> all.sumOf { it.netMinor } }.filterValues { it != 0L }
}

@Serializable data class GroupPage(val group: GroupDetail, val balances: Balances)

@Serializable
data class GroupDetail(
  val id: String,
  val name: String,
  val description: String? = null,
  val colorKey: String = "ink",
  val type: String = "OTHER",
  val currency: String = "INR",
  val simplifyDebts: Boolean = true,
  val archivedAt: Time? = null,
  val members: List<Member> = emptyList(),
  val invite: Invite? = null,
  val viewer: Viewer,
) {
  @Serializable data class Viewer(val userId: String, val role: String)

  @Serializable data class Invite(val code: String, val token: String)

  val canManage: Boolean
    get() = viewer.role != "MEMBER"

  val isOwner: Boolean
    get() = viewer.role == "OWNER"
}

@Serializable
data class Member(
  val userId: String,
  val name: String,
  val email: String = "",
  val imageUrl: String? = null,
  val role: String = "MEMBER",
)

@Serializable
data class Balances(
  val balances: List<Net> = emptyList(),
  val simplified: List<Transfer> = emptyList(),
  val pairwise: List<Transfer> = emptyList(),
) {
  @Serializable
  data class Net(val userId: String, val netMinor: Long, val name: String, val imageUrl: String? = null)

  @Serializable
  data class Transfer(
    val fromUserId: String,
    val toUserId: String,
    val amountMinor: Long,
    val fromName: String,
    val toName: String,
    val fromImageUrl: String? = null,
    val toImageUrl: String? = null,
  )
}

@Serializable
data class Category(val id: String, val key: String, val label: String)

@Serializable
data class Ledger(
  val expenses: List<ExpenseRow> = emptyList(),
  val settlements: List<Payment> = emptyList(),
)

@Serializable
data class ExpenseRow(
  val id: String,
  val description: String,
  val currency: String,
  val amountMinor: Long,
  val groupAmountMinor: Long,
  val date: Time,
  val category: Category? = null,
  val createdBy: Author,
  val payers: List<Payer> = emptyList(),
  val splits: List<Share> = emptyList(),
  val commentCount: Int = 0,
  val myImpactMinor: Long = 0,
  val involvesMe: Boolean = false,
) {
  @Serializable
  data class Payer(val userId: String, val name: String = "Someone", val imageUrl: String? = null, val amountMinor: Long)

  @Serializable data class Share(val userId: String, val amountMinor: Long)
}

@Serializable
data class Payment(
  val id: String,
  val fromUserId: String,
  val toUserId: String,
  val currency: String,
  val amountMinor: Long,
  /** In the group's currency, which is what balances are kept in. */
  val groupAmountMinor: Long = amountMinor,
  val method: String = "OTHER",
  val date: Time,
  val note: String? = null,
  val fromName: String = "Someone",
  val toName: String = "Someone",
)

@Serializable data class Author(val id: String, val name: String? = null, val imageUrl: String? = null)

@Serializable
data class ExpenseDetail(
  val id: String,
  val groupId: String,
  val description: String,
  val notes: String? = null,
  val currency: String,
  val amountMinor: Long,
  val groupAmountMinor: Long,
  val exchangeRate: Double = 1.0,
  val date: Time,
  val splitMethod: String,
  val createdAt: Time,
  val updatedAt: Time,
  val category: Category? = null,
  val createdBy: Author,
  val group: GroupRef,
  val payers: List<Line> = emptyList(),
  val splits: List<Line> = emptyList(),
  val comments: List<Comment> = emptyList(),
  val viewerId: String,
) {
  @Serializable data class GroupRef(val id: String, val name: String, val currency: String)

  @Serializable data class Profile(val name: String? = null, val imageUrl: String? = null)

  @Serializable
  data class Line(
    val userId: String,
    val amountMinor: Long,
    val weight: Int? = null,
    val percentBp: Int? = null,
    val user: Profile = Profile(),
  )

  @Serializable
  data class Comment(val id: String, val body: String, val createdAt: Time, val user: Author)
}

@Serializable
data class ActivityItem(
  val id: String,
  val type: String,
  val summary: String,
  val entityType: String? = null,
  val entityId: String? = null,
  val createdAt: Time,
  val groupId: String? = null,
  val group: GroupName? = null,
  val actor: Author,
) {
  @Serializable data class GroupName(val name: String)
}

@Serializable
data class Inbox(val notifications: List<Alert> = emptyList(), val unreadCount: Int = 0)

@Serializable
data class Alert(
  val id: String,
  val type: String,
  val title: String,
  val body: String? = null,
  val href: String? = null,
  val readAt: Time? = null,
  val createdAt: Time,
)

@Serializable
data class RecurringItem(
  val id: String,
  val description: String,
  val currency: String,
  val amountMinor: Long,
  val schedule: String,
  val nextRunAt: Time,
  val isPaused: Boolean = false,
)

@Serializable
data class InvitePreview(
  val groupId: String,
  val groupName: String,
  val colorKey: String = "ink",
  val memberCount: Int = 0,
  val alreadyMember: Boolean = false,
  val usable: Boolean = true,
)

@Serializable data class PayerInput(val userId: String, val amountMinor: Long)

@Serializable
data class ExpenseInput(
  val id: String? = null,
  val groupId: String,
  val description: String,
  val notes: String = "",
  val categoryId: String? = null,
  val currency: String,
  val amountMinor: Long,
  val exchangeRate: Double = 1.0,
  /** A calendar day, not a moment: the same day for everyone in the group. */
  val date: String,
  val payers: List<PayerInput>,
  val split: site.hisaab.app.core.SplitInput,
  val expectedUpdatedAt: Time? = null,
)

@Serializable
data class PaymentInput(
  val id: String,
  val groupId: String,
  val fromUserId: String,
  val toUserId: String,
  val amountMinor: Long,
  val currency: String,
  val date: String,
  val method: String,
  val note: String = "",
)

@Serializable data class CommentInput(val id: String, val body: String)

@Serializable
data class GroupInput(
  val id: String? = null,
  val name: String,
  val description: String = "",
  val type: String,
  val colorKey: String,
  val currency: String? = null,
  val simplifyDebts: Boolean,
)

@Serializable
data class RecurringInput(
  val id: String,
  val groupId: String,
  val description: String,
  val currency: String,
  val amountMinor: Long,
  val payers: List<PayerInput>,
  val split: site.hisaab.app.core.SplitInput,
  val frequency: String,
  val anchorDay: Int? = null,
  val weekday: Int? = null,
  val startDate: String,
)
