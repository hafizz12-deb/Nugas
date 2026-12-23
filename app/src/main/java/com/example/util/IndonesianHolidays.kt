package com.example.util

enum class HolidayKind(val label: String) {
    NASIONAL("Libur nasional"),
    CUTI_BERSAMA("Cuti bersama"),
}

data class IndonesianHoliday(
    val dateKey: String,
    val title: String,
    val kind: HolidayKind,
)

/**
 * Indonesian national holidays & joint leave days (2025–2027) for the Schedule Calendar.
 */
object IndonesianHolidays {

    private val entries: List<IndonesianHoliday> = listOf(
        // 2025
        IndonesianHoliday("2025-01-01", "Tahun Baru 2025 Masehi", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-01-27", "Isra Mikraj Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-01-28", "Cuti bersama Tahun Baru Imlek", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-01-29", "Tahun Baru Imlek 2576 Kongzili", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-03-28", "Cuti bersama Hari Suci Nyepi", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-03-29", "Hari Suci Nyepi (Tahun Baru Saka 1947)", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-03-31", "Hari Raya Idulfitri 1446 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-04-01", "Hari Raya Idulfitri 1446 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-04-02", "Cuti bersama Idulfitri 1446 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-04-03", "Cuti bersama Idulfitri 1446 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-04-04", "Cuti bersama Idulfitri 1446 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-04-07", "Cuti bersama Idulfitri 1446 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-04-18", "Wafat Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-04-20", "Kebangkitan Yesus Kristus (Paskah)", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-05-01", "Hari Buruh Internasional", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-05-12", "Hari Raya Waisak 2569 BE", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-05-13", "Cuti bersama Hari Raya Waisak", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-05-29", "Kenaikan Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-05-30", "Cuti bersama Kenaikan Yesus Kristus", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-06-01", "Hari Lahir Pancasila", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-06-06", "Hari Raya Iduladha 1446 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-06-09", "Cuti bersama Iduladha 1446 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2025-06-27", "Tahun Baru Islam 1447 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-08-17", "Hari Kemerdekaan Republik Indonesia", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-09-05", "Maulid Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-12-25", "Hari Raya Natal", HolidayKind.NASIONAL),
        IndonesianHoliday("2025-12-26", "Cuti bersama Hari Raya Natal", HolidayKind.CUTI_BERSAMA),

        // 2026
        IndonesianHoliday("2026-01-01", "Tahun Baru 2026 Masehi", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-01-16", "Isra Mikraj Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-02-16", "Cuti bersama Tahun Baru Imlek", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-02-17", "Tahun Baru Imlek 2577 Kongzili", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-03-18", "Cuti bersama Hari Suci Nyepi", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-03-19", "Hari Suci Nyepi (Tahun Baru Saka 1948)", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-03-20", "Cuti bersama Idulfitri 1447 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-03-21", "Hari Raya Idulfitri 1447 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-03-22", "Hari Raya Idulfitri 1447 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-03-23", "Cuti bersama Idulfitri 1447 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-03-24", "Cuti bersama Idulfitri 1447 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-04-03", "Wafat Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-04-05", "Kebangkitan Yesus Kristus (Paskah)", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-05-01", "Hari Buruh Internasional", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-05-14", "Kenaikan Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-05-15", "Cuti bersama Kenaikan Yesus Kristus", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-05-27", "Hari Raya Iduladha 1447 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-05-28", "Cuti bersama Iduladha 1447 H", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-05-31", "Hari Raya Waisak 2570 BE", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-06-01", "Hari Lahir Pancasila", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-06-16", "Tahun Baru Islam 1448 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-08-17", "Hari Kemerdekaan Republik Indonesia", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-08-25", "Maulid Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2026-12-24", "Cuti bersama Hari Raya Natal", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2026-12-25", "Hari Raya Natal", HolidayKind.NASIONAL),

        // 2027
        IndonesianHoliday("2027-01-01", "Tahun Baru 2027 Masehi", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-01-05", "Isra Mikraj Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-02-06", "Tahun Baru Imlek 2578 Kongzili", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-03-09", "Hari Suci Nyepi (Tahun Baru Saka 1949)", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-03-10", "Hari Raya Idulfitri 1448 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-03-11", "Hari Raya Idulfitri 1448 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-03-26", "Wafat Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-03-28", "Kebangkitan Yesus Kristus (Paskah)", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-05-01", "Hari Buruh Internasional", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-05-06", "Kenaikan Yesus Kristus", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-05-17", "Hari Raya Iduladha 1448 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-05-20", "Hari Raya Waisak 2571 BE", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-06-01", "Hari Lahir Pancasila", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-06-06", "Tahun Baru Islam 1449 H", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-08-15", "Maulid Nabi Muhammad SAW", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-08-17", "Hari Kemerdekaan Republik Indonesia", HolidayKind.NASIONAL),
        IndonesianHoliday("2027-12-24", "Cuti bersama Hari Raya Natal", HolidayKind.CUTI_BERSAMA),
        IndonesianHoliday("2027-12-25", "Hari Raya Natal", HolidayKind.NASIONAL),
    )

    private val byDate: Map<String, IndonesianHoliday> = entries.associateBy { it.dateKey }

    fun forDate(dateKey: String): IndonesianHoliday? = byDate[dateKey]

    fun forMonth(yearMonthPrefix: String): List<IndonesianHoliday> =
        entries.filter { it.dateKey.startsWith(yearMonthPrefix) }.sortedBy { it.dateKey }
}
