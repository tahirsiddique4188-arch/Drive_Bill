package com.drivebill.tahir.pdf

enum class BillLayoutStyle {
    HEADER_BAR,
    GRID_BOXED,
    MINIMAL,
    LEFT_SIDEBAR,
    LUXURY_GOLD,
    THERMAL_POS,
    DIAGONAL_WAVE,
    ARTISAN,
    CASH_MEMO
}

data class BillTemplate(
    val id: String,
    val name: String,
    val category: String,
    val primaryHex: String,
    val accentHex: String,
    val surfaceHex: String = "#FFFFFF",
    val softHex: String = "#F1F5F9",
    val layout: BillLayoutStyle = BillLayoutStyle.HEADER_BAR,
    val isDarkHeader: Boolean = true,
    val isSerif: Boolean = false
)

object BillTemplates {
    val ALL: List<BillTemplate> = listOf(
        BillTemplate(
            id = "modern_navy",
            name = "Modern Navy",
            category = "Corporate / General",
            primaryHex = "#0B1938",
            accentHex = "#06B6D4",
            softHex = "#EFF6FF",
            layout = BillLayoutStyle.HEADER_BAR
        ),
        BillTemplate(
            id = "classic_retail",
            name = "Classic Retail Grid",
            category = "Retail / Wholesale",
            primaryHex = "#1E293B",
            accentHex = "#2563EB",
            softHex = "#F1F5F9",
            layout = BillLayoutStyle.GRID_BOXED
        ),
        BillTemplate(
            id = "minimal_white",
            name = "Minimal Pure White",
            category = "Simple / Clean",
            primaryHex = "#0B1220",
            accentHex = "#64748B",
            softHex = "#F8FAFC",
            layout = BillLayoutStyle.MINIMAL,
            isDarkHeader = false
        ),
        BillTemplate(
            id = "emerald_boutique",
            name = "Emerald Boutique",
            category = "Boutique / Apparel",
            primaryHex = "#064E3B",
            accentHex = "#10B981",
            softHex = "#ECFDF5",
            layout = BillLayoutStyle.HEADER_BAR
        ),
        BillTemplate(
            id = "royal_purple",
            name = "Royal Purple Brand",
            category = "Salon / Fashion",
            primaryHex = "#3B0764",
            accentHex = "#A855F7",
            softHex = "#FAF5FF",
            layout = BillLayoutStyle.HEADER_BAR
        ),
        BillTemplate(
            id = "charcoal_sidebar",
            name = "Charcoal Sidebar",
            category = "Electronics / Tech",
            primaryHex = "#1E293B",
            accentHex = "#06B6D4",
            softHex = "#F1F5F9",
            layout = BillLayoutStyle.LEFT_SIDEBAR
        ),
        BillTemplate(
            id = "luxury_gold",
            name = "Luxury Black & Gold",
            category = "Jewellery / Bridal",
            primaryHex = "#0A0A0A",
            accentHex = "#D4AF37",
            surfaceHex = "#FFFEFA",
            softHex = "#FEF9C3",
            layout = BillLayoutStyle.LUXURY_GOLD,
            isSerif = true
        ),
        BillTemplate(
            id = "thermal_pos",
            name = "Thermal POS 80mm",
            category = "Grocery / Cafe",
            primaryHex = "#111827",
            accentHex = "#374151",
            surfaceHex = "#FFFFFF",
            softHex = "#F3F4F6",
            layout = BillLayoutStyle.THERMAL_POS,
            isDarkHeader = false
        ),
        BillTemplate(
            id = "crimson_wholesale",
            name = "Crimson Wholesale GST",
            category = "Hardware / Auto Parts",
            primaryHex = "#7F1D1D",
            accentHex = "#DC2626",
            softHex = "#FEF2F2",
            layout = BillLayoutStyle.GRID_BOXED
        ),
        BillTemplate(
            id = "medical_pharmacy",
            name = "Medical Pharmacy",
            category = "Pharmacy / Clinic",
            primaryHex = "#0369A1",
            accentHex = "#0EA5E9",
            softHex = "#F0F9FF",
            layout = BillLayoutStyle.HEADER_BAR
        ),
        BillTemplate(
            id = "diagonal_wave",
            name = "Diagonal Wave",
            category = "SaaS / Agency",
            primaryHex = "#1D4ED8",
            accentHex = "#06B6D4",
            softHex = "#ECFEFF",
            layout = BillLayoutStyle.DIAGONAL_WAVE
        ),
        BillTemplate(
            id = "warm_cream",
            name = "Warm Cream Artisan",
            category = "Bakery / Handloom",
            primaryHex = "#451A03",
            accentHex = "#B45309",
            surfaceHex = "#FFFBEB",
            softHex = "#FEF3C7",
            layout = BillLayoutStyle.ARTISAN,
            isSerif = true
        ),
        BillTemplate(
            id = "royal_cash_memo",
            name = "Royal Blue Cash Memo",
            category = "General Store / Stamp",
            primaryHex = "#1E3A8A",
            accentHex = "#3B82F6",
            softHex = "#EFF6FF",
            layout = BillLayoutStyle.CASH_MEMO
        ),
        BillTemplate(
            id = "rose_cosmetics",
            name = "Rose & Berry Boutique",
            category = "Cosmetics / Gifts",
            primaryHex = "#831843",
            accentHex = "#EC4899",
            softHex = "#FDF2F8",
            layout = BillLayoutStyle.HEADER_BAR
        )
    )

    fun byId(id: String?): BillTemplate {
        return ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}
