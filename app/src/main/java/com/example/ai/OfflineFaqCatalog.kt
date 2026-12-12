package com.example.ai

data class OfflineFaqEntry(
    val id: String,
    val category: String,
    val question: String,
    val answer: String,
    val keywords: List<String>
)

object OfflineFaqCatalog {
    val entries: List<OfflineFaqEntry> = listOf(
        OfflineFaqEntry(
            id = "meter_reading",
            category = "Electric Meters",
            question = "How do I read analog dials vs. digital electric meters?",
            answer = "Digital meters display your cumulative kWh directly (ignore numbers after the decimal point). On 4- or 5-dial analog meters, read left to right and always record the lower number when a pointer sits between two digits. Enter last month's reading and today's reading in Meter Check → Cumulative Dial. If your dial passed 9999 back to 0000, KuryenTipid will prompt you to confirm dial rollover.",
            keywords = listOf("meter", "analog", "digital", "dial", "rollover", "kwh")
        ),
        OfflineFaqEntry(
            id = "rated_vs_real_watts",
            category = "Appliance Physics",
            question = "Why doesn't my inverter aircon or refrigerator use 100% of its rated watts?",
            answer = "The wattage printed on the back sticker is the maximum rated power draw, not the average draw over 24 hours. Inverter aircons draw near-peak power only during the first ~45 minutes of cooling, then throttle down to ~35% maintenance load. Refrigerators and non-inverter ACs cycle their compressors on and off. KuryenTipid's Power Behavior models these real-world cycles automatically.",
            keywords = listOf("watts", "inverter", "aircon", "compressor", "cycling", "refrigerator", "power behavior")
        ),
        OfflineFaqEntry(
            id = "true_rate_helper",
            category = "Philippine Billing",
            question = "Why is my effective ₱/kWh higher than the announced generation charge?",
            answer = "Electric co-ops and MERALCO headline the monthly Generation Charge, but your final peso bill also includes Transmission, System Loss, Distribution, Universal Charges, FiT-All, and 12% VAT. Open Rates & Split → True Rate Helper and divide your Last Total Bill (₱) by your Last Total kWh to capture every single fee accurately.",
            keywords = listOf("true rate", "meralco", "casureco", "generation", "vat", "system loss", "rate")
        ),
        OfflineFaqEntry(
            id = "lifeline_senior",
            category = "Discounts",
            question = "How do Lifeline 4Ps and Senior Citizen 5% discounts work?",
            answer = "Under Philippine residential billing rules, households using 100 kWh or less per month can qualify for discounts. Registered Senior Citizens (meter in their name) receive a 5% discount when usage is ≤ 100 kWh. Qualified Lifeline / 4Ps households receive tiered discounts ranging from 20% to 100% depending on total monthly kWh (≤ 100 kWh). Enable either option in Rates & Split → Bill Adjustments & Discounts.",
            keywords = listOf("lifeline", "4ps", "senior", "discount", "100 kwh", "subsidy")
        ),
        OfflineFaqEntry(
            id = "standby_load",
            category = "Accuracy",
            question = "What is Standby Phantom Load and how do I calibrate it?",
            answer = "Chargers left plugged in, smart TVs on standby, set-top boxes, and microwave clocks silently pull ~15–25W around the clock (~15 kWh/month). You can toggle Standby Phantom Load in Rates & Split, or run a Meter Check: if your actual meter is at least 10 kWh higher than your appliance list, tap Calibrate Standby Load to align them automatically.",
            keywords = listOf("standby", "phantom", "vampire", "variance", "calibrate", "meter check")
        ),
        OfflineFaqEntry(
            id = "minutes_mode",
            category = "Short-Burst Devices",
            question = "How should I enter shower heaters, microwaves, or electric kettles?",
            answer = "High-wattage appliances used for short bursts (like a 3,500W shower water heater or 1,500W kettle) are much easier to estimate in minutes. In the Add/Edit Appliance sheet, switch the usage toggle from Hours to Minutes and tap quick chips (10m, 15m, 30m, 45m). KuryenTipid automatically converts minutes into exact daily hours.",
            keywords = listOf("minutes", "shower", "heater", "kettle", "microwave", "iron", "plantsa")
        ),
        OfflineFaqEntry(
            id = "bill_splitting",
            category = "Shared Homes",
            question = "How does Shared + Personal bill splitting work for roommates?",
            answer = "In Rates & Split, switch to Shared + Personal mode and add each roommate or family member. Appliances marked Shared (like the ref, Wi-Fi router, or living room lights) are divided evenly among all members, while Personal appliances (like a bedroom aircon or gaming PC) are added strictly to the assigned member's total.",
            keywords = listOf("split", "roommate", "boarding", "shared", "personal", "members")
        )
    )

    fun search(query: String): List<OfflineFaqEntry> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return entries
        return entries.filter { entry ->
            entry.question.lowercase().contains(trimmed) ||
                entry.answer.lowercase().contains(trimmed) ||
                entry.category.lowercase().contains(trimmed) ||
                entry.keywords.any { it.contains(trimmed) }
        }
    }
}
