package com.monolith.finance.feature.reports

import com.monolith.finance.R

fun reportCoverRes(month: Int): Int = when (((month - 1) % 5 + 5) % 5) {
    0 -> R.drawable.report_cover_1
    1 -> R.drawable.report_cover_2
    2 -> R.drawable.report_cover_3
    3 -> R.drawable.report_cover_4
    else -> R.drawable.report_cover_5
}
