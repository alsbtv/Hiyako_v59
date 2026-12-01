package com.hiyako.app.data

/**
 * Local Arabic layer for AniList genres and tags.
 * Keys are the ORIGINAL AniList names: those are always what is sent to the source and stored in filters.
 * A name with no entry here is shown in its original form.
 */
object ArabicTerms {
    private val genres: Map<String, String> = mapOf(
        "Action" to "أكشن",
        "Adventure" to "مغامرة",
        "Comedy" to "كوميديا",
        "Drama" to "دراما",
        "Ecchi" to "إيتشي",
        "Fantasy" to "فانتازيا",
        "Hentai" to "هنتاي",
        "Horror" to "رعب",
        "Mahou Shoujo" to "الفتاة السحرية",
        "Mecha" to "ميكا",
        "Music" to "موسيقى",
        "Mystery" to "غموض",
        "Psychological" to "نفسي",
        "Romance" to "رومانسية",
        "Sci-Fi" to "خيال علمي",
        "Slice of Life" to "شريحة من الحياة",
        "Sports" to "رياضة",
        "Supernatural" to "خارق للطبيعة",
        "Thriller" to "إثارة"
    )

    private val tags: Map<String, String> = mapOf(
        "School" to "مدرسي",
        "Historical" to "تاريخي",
        "Isekai" to "إيسيكاي",
        "Reincarnation" to "تناسخ",
        "Time Travel" to "السفر عبر الزمن",
        "Magic" to "سحر",
        "Martial Arts" to "فنون قتالية",
        "Military" to "عسكري",
        "Super Power" to "قوى خارقة",
        "Vampire" to "مصاص دماء",
        "Demons" to "شياطين",
        "Ghost" to "أشباح",
        "Samurai" to "ساموراي",
        "Ninja" to "نينجا",
        "Pirates" to "قراصنة",
        "Post-Apocalyptic" to "ما بعد نهاية العالم",
        "Survival" to "بقاء",
        "Gore" to "دموي",
        "Tragedy" to "مأساة",
        "Coming of Age" to "النضوج",
        "Found Family" to "عائلة مختارة",
        "Revenge" to "انتقام",
        "Urban Fantasy" to "فانتازيا حضرية",
        "Space" to "فضاء",
        "Robots" to "روبوتات",
        "Cyberpunk" to "سايبربانك",
        "Dystopian" to "ديستوبيا",
        "War" to "حرب",
        "Male Protagonist" to "بطل ذكر",
        "Female Protagonist" to "بطلة أنثى",
        "Ensemble Cast" to "طاقم متعدد الأبطال",
        "Anti-Hero" to "بطل مضاد",
        "Idol" to "آيدول",
        "Band" to "فرقة موسيقية",
        "Cute Girls Doing Cute Things" to "فتيات لطيفات",
        "Workplace" to "بيئة العمل",
        "Cooking" to "طبخ",
        "Iyashikei" to "إياشيكي",
        "Love Triangle" to "مثلث حب",
        "Harem" to "حريم",
        "Reverse Harem" to "حريم عكسي",
        "Yuri" to "يوري",
        "Boys' Love" to "حب الفتيان",
        "Video Games" to "ألعاب فيديو",
        "Virtual World" to "عالم افتراضي",
        "Detective" to "تحري",
        "Crime" to "جريمة",
        "Politics" to "سياسة",
        "Parody" to "محاكاة ساخرة",
        "Satire" to "سخرية",
        "Gambling" to "مقامرة",
        "Rural" to "ريفي",
        "Royal Affairs" to "شؤون ملكية",
        "Kingdom Management" to "إدارة مملكة",
        "Monster Girl" to "فتاة وحش",
        "Dragons" to "تنانين",
        "Elf" to "جن الإلف",
        "Witch" to "ساحرة",
        "Swordplay" to "مبارزة بالسيف",
        "Tokusatsu" to "توكوساتسو",
        "Football" to "كرة قدم",
        "Basketball" to "كرة سلة",
        "Baseball" to "بيسبول",
        "Tennis" to "تنس",
        "Volleyball" to "كرة طائرة",
        "Swimming" to "سباحة",
        "Racing" to "سباقات",
        "Photography" to "تصوير",
        "Artificial Intelligence" to "ذكاء اصطناعي",
        "Alchemy" to "خيمياء",
        "Travel" to "سفر",
        "Terrorism" to "إرهاب",
        "Philosophy" to "فلسفة",
        "Religion" to "دين",
        "Mythology" to "أساطير",
        "Memory Manipulation" to "التلاعب بالذاكرة",
        "Amnesia" to "فقدان الذاكرة",
        "Death Game" to "لعبة موت",
        "Battle Royale" to "باتل رويال",
        "Superhero" to "أبطال خارقون",
        "Shounen" to "شونين",
        "Shoujo" to "شوجو",
        "Seinen" to "سينين",
        "Josei" to "جوسي"
    )

    fun genre(name: String, ar: Boolean): String = if (ar) (genres[name] ?: tags[name] ?: name) else name

    fun tag(name: String, ar: Boolean): String = if (ar) (tags[name] ?: genres[name] ?: name) else name

    /** Display name for any genre or tag in the chosen app language. */
    fun label(name: String, ar: Boolean): String = if (ar) (genres[name] ?: tags[name] ?: name) else name

    fun hasArabic(name: String): Boolean = genres.containsKey(name) || tags.containsKey(name)
}
