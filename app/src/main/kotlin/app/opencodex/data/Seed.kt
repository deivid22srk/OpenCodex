package app.opencodex.data

/** Demo content mirroring the reference screenshots. Replaced by live Codex data at runtime. */
object Seed {
    val agents = listOf(
        Agent("chief", "Chief", "Plans your week", 0xFF6366F1.toLong()),
        Agent("research", "Research", "Checks sources", 0xFF34D399.toLong()),
        Agent("writer", "Writer", "Drafts posts", 0xFFEC4899.toLong()),
        Agent("builder", "Builder", "Ships fixes", 0xFFF59E0B.toLong()),
        Agent("campaign", "Campaign Analyst", "Explains performance and designs the next exp…", 0xFFEC4899.toLong()),
        Agent("launch", "Launch Coordinator", "Turns release scope into clear launch work", 0xFFFBBF24.toLong(), 2),
        Agent("travel", "Travel Planner", "Builds itineraries", 0xFF2DD4BF.toLong()),
        Agent("finance", "Finance", "Tracks spend and budgets", 0xFF60A5FA.toLong()),
    )

    val threads = listOf(
        Thread("campaign", "campaign", "Campaign Analyst", "So far, it has spent \$4,800 for 1,620 clicks a…", "2:15 PM"),
        Thread("launch", "launch", "Launch Coordinator", "Thursday is on track. One item is still open.", "1:29 PM"),
        Thread("travel", "travel", "Travel Planner", "The itinerary is ready — three days in Lisbon.", "10:46 AM"),
        Thread("finance", "finance", "Finance", "November spend is 8% under budget.", "Nov 21"),
    )

    val project = Project("local", "OpenBot", "/root/workspace/openbot", "Local · 3 members")

    fun messages(threadId: String): List<ChatMessage> = when (threadId) {
        "launch" -> listOf(
            ChatMessage(
                id = "l1", threadId = threadId, author = "You", authorColor = 0xFF818CF8.toLong(),
                body = "We launch on Thursday. What is still open?", fromUser = true, time = "9:30",
            ),
            ChatMessage(
                id = "l2", threadId = threadId, author = "Chief", authorColor = 0xFF6366F1.toLong(),
                body = "Two items: the pricing page fix and the numbers in the press note. Builder takes the fix, Research checks the numbers.",
                fromUser = false, time = "9:30",
            ),
            ChatMessage(
                id = "l3", threadId = threadId, author = "Research", authorColor = 0xFF34D399.toLong(),
                body = "The press note says 40%, but the source says 38%. I am fixing the note now.",
                fromUser = false, time = "9:30",
            ),
            ChatMessage(
                id = "l4", threadId = threadId, author = "You", authorColor = 0xFF818CF8.toLong(),
                body = "Great. Ping me when both items are done.", fromUser = true, time = "9:30",
            ),
        )
        else -> listOf(
            ChatMessage(
                id = "c1", threadId = threadId, author = "Campaign Analyst",
                authorColor = 0xFFEC4899.toLong(), fromUser = false, time = "9:30",
                body = "Clicks are up 18% week over week, but the conversion rate fell from 3.2% to 2.7%. I compared ad sets and landing pages to find the cause.",
            ),
            ChatMessage(
                id = "c2", threadId = threadId, author = "You", authorColor = 0xFFEC4899.toLong(),
                body = "Okay, do we have more data about the ongoing campaign?", fromUser = true, time = "9:30",
            ),
            ChatMessage(
                id = "c3", threadId = threadId, author = "Campaign Analyst",
                authorColor = 0xFFEC4899.toLong(), fromUser = false, time = "9:30",
                body = "So far, it has spent \$4,800 for 1,620 clicks and 44 conversions, with a \$109 cost per conversion. Mobile social brings the most clicks; search converts best.",
            ),
            ChatMessage(
                id = "c4", threadId = threadId, author = "Campaign Analyst",
                authorColor = 0xFFEC4899.toLong(), fromUser = false, time = "9:30",
                body = "I can export the raw report if you want to dig in.", fromUser = false,
                kind = MessageKind.COMMAND,
                command = CommandInfo(
                    command = "python export_ads.py --since 2026-11-01",
                    output = "Wrote report.csv (1,620 rows)",
                    status = CommandStatus.DONE,
                    durationMs = 1340,
                ),
            ),
        )
    }

    val sampleDiff = DiffInfo(
        path = "src/pricing.tsx",
        patch = "@@ -12,7 +12,7 @@ export function Pricing() {\n-  const DISCOUNT = 0.40\n+  const DISCOUNT = 0.38\n   return <Price value={DISCOUNT} />\n }",
        added = 1,
        removed = 1,
    )
}
