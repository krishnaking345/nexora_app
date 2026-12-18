package com.example.data.local

object SeedData {
    data class SeedCategory(
        val name: String,
        val slug: String,
        val iconKey: String,
        val accentHex: Long,
        val sortOrder: Int
    )

    data class SeedWebsite(
        val name: String,
        val description: String,
        val url: String,
        val categorySlug: String,
        val accentHex: Long,
        val isFeatured: Boolean = false,
        val isTrending: Boolean = false,
        val ageOffsetMinutes: Long = 0L
    )

    val defaultCategories = listOf(
        SeedCategory("Movies", "movies", "movie", 0xFF0EA5E9L, 1),
        SeedCategory("Anime", "anime", "live_tv", 0xFF38BDF8L, 2),
        SeedCategory("Manga", "manga", "menu_book", 0xFF0284C7L, 3),
        SeedCategory("Games", "games", "sports_esports", 0xFF2563EBL, 4),
        SeedCategory("Applications", "applications", "apps", 0xFF10B981L, 5),
        SeedCategory("Websites", "websites", "language", 0xFF06B6D4L, 6),
        SeedCategory("Education", "education", "school", 0xFFF59E0BL, 7),
        SeedCategory("Technology", "technology", "memory", 0xFF0369A1L, 8)
    )

    val defaultWebsites = listOf(
        // Movies & Entertainment
        SeedWebsite(
            name = "JioCinema",
            description = "Official streaming hub for Indian cinema, live cricket, HBO originals, and regional shows.",
            url = "https://www.jiocinema.com",
            categorySlug = "movies",
            accentHex = 0xFFD946EFL,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 10
        ),
        SeedWebsite(
            name = "Disney+ Hotstar",
            description = "Premier Indian streaming platform for Star dramas, Marvel, Pixar, and live sports.",
            url = "https://www.hotstar.com/in",
            categorySlug = "movies",
            accentHex = 0xFF2563EBL,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 25
        ),
        SeedWebsite(
            name = "SonyLIV",
            description = "Acclaimed Indian web series, UEFA Champions League, and Sony Entertainment originals.",
            url = "https://www.sonyliv.com",
            categorySlug = "movies",
            accentHex = 0xFFF59E0BL,
            isTrending = true,
            ageOffsetMinutes = 60
        ),
        SeedWebsite(
            name = "ZEE5",
            description = "Multilingual Indian movies, regional cinema, live TV channels, and original series.",
            url = "https://www.zee5.com",
            categorySlug = "movies",
            accentHex = 0xFF8B5CF6L,
            ageOffsetMinutes = 180
        ),
        SeedWebsite(
            name = "Prime Video India",
            description = "Official Amazon Prime Video catalog featuring Indian blockbusters and global originals.",
            url = "https://www.primevideo.com",
            categorySlug = "movies",
            accentHex = 0xFF0EA5E9L,
            ageOffsetMinutes = 240
        ),

        // Anime
        SeedWebsite(
            name = "Crunchyroll",
            description = "Official licensed anime library with simulcasts, Hindi/English dubs, and classics.",
            url = "https://www.crunchyroll.com",
            categorySlug = "anime",
            accentHex = 0xFFF97316L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 15
        ),
        SeedWebsite(
            name = "Muse India",
            description = "Official YouTube channel streaming licensed seasonal anime legally for free in India.",
            url = "https://www.youtube.com/@MuseIndia",
            categorySlug = "anime",
            accentHex = 0xFFEC4899L,
            isTrending = true,
            ageOffsetMinutes = 40
        ),
        SeedWebsite(
            name = "Ani-One Asia",
            description = "Licensed Asian anime streaming hub offering popular series with multi-language subtitles.",
            url = "https://www.youtube.com/@AniOneAsia",
            categorySlug = "anime",
            accentHex = 0xFFEF4444L,
            ageOffsetMinutes = 120
        ),
        SeedWebsite(
            name = "Anime Times India",
            description = "Official Japanese anime channel hub curated for Indian viewers on Prime Video.",
            url = "https://www.primevideo.com/storefront/anime",
            categorySlug = "anime",
            accentHex = 0xFF6366F1L,
            ageOffsetMinutes = 300
        ),

        // Manga
        SeedWebsite(
            name = "MANGA Plus",
            description = "Official Shueisha reader for One Piece, Jujutsu Kaisen, and Weekly Shonen Jump.",
            url = "https://mangaplus.shueisha.co.jp",
            categorySlug = "manga",
            accentHex = 0xFFDC2626L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 20
        ),
        SeedWebsite(
            name = "WEBTOON",
            description = "Official digital comics platform featuring daily vertical-scroll series and originals.",
            url = "https://www.webtoons.com",
            categorySlug = "manga",
            accentHex = 0xFF10B981L,
            isTrending = true,
            ageOffsetMinutes = 55
        ),
        SeedWebsite(
            name = "VIZ Media",
            description = "Authorized English manga catalog, digital chapters, and creator news.",
            url = "https://www.viz.com",
            categorySlug = "manga",
            accentHex = 0xFFF43F5EL,
            ageOffsetMinutes = 200
        ),
        SeedWebsite(
            name = "K MANGA",
            description = "Kodansha's official digital manga service featuring Attack on Titan and Blue Lock.",
            url = "https://kmanga.kodansha.com",
            categorySlug = "manga",
            accentHex = 0xFF3B82F6L,
            ageOffsetMinutes = 320
        ),

        // Games
        SeedWebsite(
            name = "Steam",
            description = "Leading official PC gaming storefront with Indian Rupee pricing and indie showcases.",
            url = "https://store.steampowered.com",
            categorySlug = "games",
            accentHex = 0xFF1D4ED8L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 30
        ),
        SeedWebsite(
            name = "Epic Games Store",
            description = "Official PC game launcher known for weekly free licensed games and Unreal titles.",
            url = "https://store.epicgames.com",
            categorySlug = "games",
            accentHex = 0xFF64748BL,
            isTrending = true,
            ageOffsetMinutes = 75
        ),
        SeedWebsite(
            name = "Lichess",
            description = "Free, open-source, ad-free chess arena loved by India's booming grandmaster community.",
            url = "https://lichess.org",
            categorySlug = "games",
            accentHex = 0xFF14B8A6L,
            ageOffsetMinutes = 140
        ),
        SeedWebsite(
            name = "itch.io",
            description = "Independent game marketplace supporting Indian and global indie game developers.",
            url = "https://itch.io",
            categorySlug = "games",
            accentHex = 0xFFFA5C5CL,
            ageOffsetMinutes = 260
        ),

        // Applications
        SeedWebsite(
            name = "F-Droid",
            description = "Trusted catalog of free and open-source Android applications verified from source.",
            url = "https://f-droid.org",
            categorySlug = "applications",
            accentHex = 0xFF0D9488L,
            isTrending = true,
            ageOffsetMinutes = 45
        ),
        SeedWebsite(
            name = "VLC Media Player",
            description = "Official VideoLAN portal for the lightweight, ad-free open-source media player.",
            url = "https://www.videolan.org/vlc/",
            categorySlug = "applications",
            accentHex = 0xFFF97316L,
            ageOffsetMinutes = 150
        ),
        SeedWebsite(
            name = "Bitwarden",
            description = "Open-source password manager with end-to-end encryption across mobile and desktop.",
            url = "https://bitwarden.com",
            categorySlug = "applications",
            accentHex = 0xFF2563EBL,
            ageOffsetMinutes = 220
        ),
        SeedWebsite(
            name = "Notion",
            description = "All-in-one connected workspace for notes, project wikis, and study organization.",
            url = "https://www.notion.so",
            categorySlug = "applications",
            accentHex = 0xFF475569L,
            ageOffsetMinutes = 340
        ),

        // Websites
        SeedWebsite(
            name = "DigiLocker",
            description = "Government of India's official cloud vault for Aadhaar, PAN, and verified documents.",
            url = "https://www.digilocker.gov.in",
            categorySlug = "websites",
            accentHex = 0xFF4F46E5L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 18
        ),
        SeedWebsite(
            name = "ISRO Portal",
            description = "Official website of the Indian Space Research Organisation with mission updates.",
            url = "https://www.isro.gov.in",
            categorySlug = "websites",
            accentHex = 0xFFF59E0BL,
            isTrending = true,
            ageOffsetMinutes = 70
        ),
        SeedWebsite(
            name = "Wikipedia",
            description = "Free multilingual encyclopedia maintained by open community contributors worldwide.",
            url = "https://www.wikipedia.org",
            categorySlug = "websites",
            accentHex = 0xFF334155L,
            ageOffsetMinutes = 190
        ),
        SeedWebsite(
            name = "Internet Archive",
            description = "Non-profit digital library offering free public domain books, audio, and web history.",
            url = "https://archive.org",
            categorySlug = "websites",
            accentHex = 0xFF0284C7L,
            ageOffsetMinutes = 290
        ),

        // Education
        SeedWebsite(
            name = "NPTEL",
            description = "Official IIT & IISc online engineering and science courses free for all learners.",
            url = "https://nptel.ac.in",
            categorySlug = "education",
            accentHex = 0xFFEAB308L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 12
        ),
        SeedWebsite(
            name = "SWAYAM",
            description = "Ministry of Education's national learning portal for school to postgraduate courses.",
            url = "https://swayam.gov.in",
            categorySlug = "education",
            accentHex = 0xFF0EA5E9L,
            ageOffsetMinutes = 95
        ),
        SeedWebsite(
            name = "Khan Academy India",
            description = "Free mastery-based math, science, and foundational lessons aligned to NCERT.",
            url = "https://www.khanacademy.org",
            categorySlug = "education",
            accentHex = 0xFF10B981L,
            ageOffsetMinutes = 165
        ),
        SeedWebsite(
            name = "NCERT ePathshala",
            description = "Official portal for free NCERT textbooks, audio lessons, and digital study resources.",
            url = "https://epathshala.nic.in",
            categorySlug = "education",
            accentHex = 0xFF8B5CF6L,
            ageOffsetMinutes = 280
        ),

        // Technology
        SeedWebsite(
            name = "GitHub",
            description = "Global developer platform for hosting open-source software, code review, and docs.",
            url = "https://github.com",
            categorySlug = "technology",
            accentHex = 0xFF6366F1L,
            isFeatured = true,
            isTrending = true,
            ageOffsetMinutes = 8
        ),
        SeedWebsite(
            name = "MDN Web Docs",
            description = "Authoritative reference and tutorials for HTML, CSS, JavaScript, and Web APIs.",
            url = "https://developer.mozilla.org",
            categorySlug = "technology",
            accentHex = 0xFF06B6D4L,
            isTrending = true,
            ageOffsetMinutes = 50
        ),
        SeedWebsite(
            name = "Android Developers",
            description = "Official documentation, Jetpack Compose guides, and SDK releases for Android.",
            url = "https://developer.android.com",
            categorySlug = "technology",
            accentHex = 0xFF22C55EL,
            ageOffsetMinutes = 135
        ),
        SeedWebsite(
            name = "Hugging Face",
            description = "Open-source hub for machine learning models, datasets, and research demos.",
            url = "https://huggingface.co",
            categorySlug = "technology",
            accentHex = 0xFFF59E0BL,
            ageOffsetMinutes = 210
        )
    )
}
