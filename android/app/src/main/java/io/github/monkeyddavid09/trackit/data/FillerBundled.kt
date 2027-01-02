package io.github.monkeyddavid09.trackit.data

/**
 * Bundled AnimeFillerList snapshot (2027-01-02) for the big anime
 * Rohit actually watches — filler badges work instantly and offline,
 * no dependence on animefillerlist.com/Jikan being reachable from
 * the phone (alpha13 showed no Naruto filler on device). Live fetch
 * still covers every other show. Ranges are absolute episodes.
 */
val BUNDLED_FILLER: Map<String, Map<FillerType, String>> = mapOf(
    "naruto" to mapOf(
        FillerType.CANON to "1-6,8,10-13,17,22,25,31-36,42,48,50-51,61-62,64-65,67-68,73,75-82,84-96,107-111,115-125,128-129,132-135",
        FillerType.MIXED to "7,9,14-16,18-21,23-24,27-30,37-41,43-47,49,52-60,63,66,69-72,74,83,98-100,112-114,126-127,130-131,141-142,220",
        FillerType.FILLER to "26,97,101-106,136-140,143-219",
    ),
    "naruto-shippuden" to mapOf(
        FillerType.CANON to "20-23,26-44,46-48,51-53,55,72-88,114,116-126,129-143,152-169,172-175,197-212,214-222,243-253,255-256,261-270,272-278,282-283,297-302,321-323,325-326,329,332-337,339-345,363-375,378-384,387,391-393,414,418,420-421,424-425,459,463,470,473-477,484-500",
        FillerType.MIXED to "1-19,24-25,45,49-50,54,56,89-90,113,115,127-128,213,254,296,324,327-328,330-331,338,346,362,385-386,415,419,426,451-458,460-462,469,471-472,478-479",
        FillerType.FILLER to "57-71,91-112,144-151,170-171,176-196,223-242,257-260,271,279-281,284-295,303-320,347-361,376-377,388-390,394-413,416-417,422-423,427-450,464-468,480-483",
    ),
    "one-piece" to mapOf(
        FillerType.CANON to "1-44,48-53,62-67,70-97,100,103-130,144-195,207-219,227-278,284-290,293-302,304-316,320-325,337-353,355-381,385-405,408-420,422-425,430-456,459-488,490-491,493-519,521-541,543-573,579-589,591-624,629-632,634-652,654-656,658-678,680-689,691-730,732-737,739-746,752-776,779,783-788,790-802,804-806,808-877,880,886,891-894,897-906,908-923,925-987,990,992-1028,1031-1168",
        FillerType.MIXED to "45-47,61,68-69,101,226,354,421,489,520,574,625,628,633,653,657,679,690,731,738,751,777-778,789,803,807,878-879,881-885,887-890,924,988-989,991",
        FillerType.FILLER to "54-60,98-99,102,131-143,196-206,220-225,279-283,291-292,303,317-319,326-336,382-384,406-407,426-429,457-458,492,542,575-578,590,626-627,747-750,780-782,895-896,907,1029-1030",
    ),
    "black-clover" to mapOf(
        FillerType.CANON to "1,3-7,10-11,13-28,31-65,67,70-81,83-101,103-122,126-130,132-133,136-141,150-176",
        FillerType.MIXED to "2,8-9,12,30,69,102",
        FillerType.FILLER to "29,66,68,82,123-125,131,134-135,142-149",
    ),
    "bleach" to mapOf(
        FillerType.CANON to "1-7,9-26,28-31,34-45,47-49,51-63,110,112-115,117-118,121-123,125-127,138-140,142,144-145,150-155,157-159,162-167,191-192,194-203,208,210-212,215-221,224-227,269-273,275,277-283,286,289,292-294,297,300-302,306-309,344,346,348-350,352-354,356,358-366",
        FillerType.MIXED to "8,27,32,46,109,111,116,119-120,124,141,143,146,156,160-161,190,193,206-207,209,222-223,267-268,274,276,284-285,288,290-291,295-296,310,342-343,345,347,351,357",
        FillerType.FILLER to "33,50,64-108,128-137,147-149,168-189,204-205,213-214,228-266,287,298-299,303-305,311-341,355",
    ),
    "boruto" to mapOf(
        FillerType.CANON to "2-15,19-23,25-39,42-47,51-58,60-66,70-92,98-111,120-126,128-137,141-151,155,158-191,193-209,212-255,257-293",
        FillerType.MIXED to "1,18,24,59,93-95,127,157,192,210-211",
        FillerType.FILLER to "16-17,40-41,48-50,67-69,96-97,112-119,138-140,152-154,156,256",
    ),
)

fun bundledFiller(slug: String): FillerInfo? {
    val entry = BUNDLED_FILLER[slug] ?: return null
    val out = mutableMapOf<Int, FillerType>()
    // Canon first, then mixed/filler/recap override overlaps.
    for (type in listOf(
        FillerType.CANON, FillerType.MIXED, FillerType.FILLER, FillerType.RECAP,
    )) {
        entry[type]?.let { ranges ->
            parseEpisodeRanges(ranges).forEach { out[it] = type }
        }
    }
    if (out.isEmpty()) return null
    return FillerInfo(
        out, source = "AnimeFillerList",
        url = "https://www.animefillerlist.com/shows/" +
            if (slug == "boruto") "boruto-naruto-next-generations" else slug,
    )
}
